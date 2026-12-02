package sports;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Reproducible, dependency-free pass-receiver ranking experiment for MLSA18-style
 * tracking snapshots. It predicts an eligible teammate, never a match winner.
 */
public final class MainPassPredictor {
    public static final int EXPECTED_MATCH_COUNT = 14;
    public static final int PLAYER_COUNT = 28;
    public static final int FORMATION_DIMENSION = PLAYER_COUNT * 2;
    public static final int CSV_COLUMNS = 60;
    public static final int KMEANS_ITERATIONS = 12;
    public static final double PRESSURE_RADIUS_CM = 700.0;
    public static final double CROWD_RADIUS_CM = 682.0;

    private MainPassPredictor() { }

    public static void main(String[] args) throws Exception {
        Configuration configuration = Configuration.parse(args);
        if (configuration.help) {
            System.out.println(Configuration.USAGE);
            return;
        }
        long started = System.nanoTime();
        List<Pass> passes = loadCsv(configuration.csvPath);
        if (configuration.validateOnly) {
            System.out.println("Valid MLSA18-style CSV: " + reportDatasetLabel(configuration.csvPath));
            System.out.println("Rows: " + passes.size() + " | columns: " + CSV_COLUMNS + ". No reports written.");
            return;
        }
        assignMatchIds(passes);
        Map<Integer, List<Pass>> groups = partitionByMatch(passes);
        verifyPartition(passes, groups);

        DatasetStats stats = collectStats(passes, groups);
        List<Evaluation> evaluations = evaluateAll(passes, groups);
        Demo demo = selectDemo(passes, Strategy.CROWDING_LANE);
        long elapsedMillis = (System.nanoTime() - started) / 1_000_000L;

        printSummary(configuration.csvPath, stats, evaluations, demo, elapsedMillis);
        if (!configuration.noReports) {
            writeReports(configuration.reportDirectory, configuration.csvPath, stats, evaluations, demo, elapsedMillis);
            System.out.println("Saved reproducible reports to " + configuration.reportDirectory.toAbsolutePath());
        }
    }

    /** Strictly loads a 60-column CSV. Empty x/y pairs mean that player is off pitch. */
    public static List<Pass> loadCsv(Path path) throws IOException {
        if (!Files.isRegularFile(path)) {
            throw new IOException("Dataset not found: " + path.toAbsolutePath());
        }
        List<Pass> passes = new ArrayList<Pass>();
        try (java.io.BufferedReader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                throw new IOException("Dataset is empty: " + path);
            }
            String[] headings = header.replace("\uFEFF", "").split(",", -1);
            validateHeader(headings);
            String line;
            int lineNumber = 1;
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.trim().isEmpty()) {
                    continue;
                }
                passes.add(parseCsvRow(line, lineNumber));
            }
        }
        if (passes.isEmpty()) {
            throw new IOException("Dataset contains no data rows: " + path);
        }
        return passes;
    }

    static Pass parseCsvRow(String line, int lineNumber) throws IOException {
        String[] values = line.split(",", -1);
        if (values.length != CSV_COLUMNS) {
            throw new IOException("Line " + lineNumber + " has " + values.length + " columns; expected " + CSV_COLUMNS + ".");
        }
        long start = parseLong(values[0], "time_start", lineNumber);
        long end = parseLong(values[1], "time_end", lineNumber);
        int sender = parsePlayerId(values[2], "sender_id", lineNumber);
        int receiver = parsePlayerId(values[3], "receiver_id", lineNumber);
        List<Player> players = new ArrayList<Player>();
        double[] formation = new double[FORMATION_DIMENSION];
        for (int slot = 0; slot < PLAYER_COUNT; slot++) {
            String xText = values[4 + slot].trim();
            String yText = values[4 + PLAYER_COUNT + slot].trim();
            if (xText.isEmpty() && yText.isEmpty()) {
                continue;
            }
            if (xText.isEmpty() || yText.isEmpty()) {
                throw new IOException("Line " + lineNumber + " has an incomplete coordinate pair for player " + (slot + 1) + ".");
            }
            double x = parseDouble(xText, "x_" + (slot + 1), lineNumber);
            double y = parseDouble(yText, "y_" + (slot + 1), lineNumber);
            players.add(new Player(slot + 1, x, y));
            formation[slot * 2] = x;
            formation[slot * 2 + 1] = y;
        }
        return new Pass(start, end, sender, receiver, players, formation);
    }

    private static void validateHeader(String[] headings) throws IOException {
        if (headings.length != CSV_COLUMNS || !"time_start".equals(headings[0])
                || !"time_end".equals(headings[1]) || !"sender_id".equals(headings[2])
                || !"receiver_id".equals(headings[3])) {
            throw new IOException("Unexpected CSV schema. Expected the MLSA18-style 60-column pass layout.");
        }
        for (int slot = 0; slot < PLAYER_COUNT; slot++) {
            if (!("x_" + (slot + 1)).equals(headings[4 + slot])
                    || !("y_" + (slot + 1)).equals(headings[4 + PLAYER_COUNT + slot])) {
                throw new IOException("Unexpected CSV coordinate column at player " + (slot + 1) + ".");
            }
        }
    }

    private static long parseLong(String value, String field, int line) throws IOException {
        try { return Long.parseLong(value.trim()); }
        catch (NumberFormatException error) { throw new IOException("Invalid " + field + " on line " + line + ".", error); }
    }

    private static int parsePlayerId(String value, String field, int line) throws IOException {
        int id;
        try { id = Integer.parseInt(value.trim()); }
        catch (NumberFormatException error) { throw new IOException("Invalid " + field + " on line " + line + ".", error); }
        if (id < 1 || id > PLAYER_COUNT) {
            throw new IOException("Out-of-range " + field + " on line " + line + ": " + id + ".");
        }
        return id;
    }

    private static double parseDouble(String value, String field, int line) throws IOException {
        try {
            double coordinate = Double.parseDouble(value);
            if (!Double.isFinite(coordinate)) throw new NumberFormatException("non-finite coordinate");
            return coordinate;
        }
        catch (NumberFormatException error) { throw new IOException("Invalid " + field + " on line " + line + ".", error); }
    }

    /** Deterministic K-means: evenly spaced initial centroids and fixed iteration count. */
    public static void assignMatchIds(List<Pass> passes) {
        if (passes.isEmpty()) return;
        int k = Math.min(EXPECTED_MATCH_COUNT, passes.size());
        double[][] centroids = new double[k][FORMATION_DIMENSION];
        for (int cluster = 0; cluster < k; cluster++) {
            System.arraycopy(passes.get((passes.size() * cluster) / k).formationSnapshot, 0,
                    centroids[cluster], 0, FORMATION_DIMENSION);
        }
        int[] assignment = new int[passes.size()];
        for (int iteration = 0; iteration < KMEANS_ITERATIONS; iteration++) {
            for (int index = 0; index < passes.size(); index++) {
                assignment[index] = nearestCentroid(passes.get(index).formationSnapshot, centroids);
            }
            double[][] sums = new double[k][FORMATION_DIMENSION];
            int[] sizes = new int[k];
            for (int index = 0; index < passes.size(); index++) {
                int cluster = assignment[index];
                sizes[cluster]++;
                for (int dimension = 0; dimension < FORMATION_DIMENSION; dimension++) {
                    sums[cluster][dimension] += passes.get(index).formationSnapshot[dimension];
                }
            }
            for (int cluster = 0; cluster < k; cluster++) {
                if (sizes[cluster] == 0) continue;
                for (int dimension = 0; dimension < FORMATION_DIMENSION; dimension++) {
                    centroids[cluster][dimension] = sums[cluster][dimension] / sizes[cluster];
                }
            }
        }
        for (int index = 0; index < passes.size(); index++) {
            passes.get(index).matchId = assignment[index] + 1;
        }
    }

    private static int nearestCentroid(double[] point, double[][] centroids) {
        int nearest = 0;
        double best = squaredDistance(point, centroids[0]);
        for (int index = 1; index < centroids.length; index++) {
            double distance = squaredDistance(point, centroids[index]);
            if (distance < best) { best = distance; nearest = index; }
        }
        return nearest;
    }

    private static double squaredDistance(double[] first, double[] second) {
        double sum = 0;
        for (int index = 0; index < FORMATION_DIMENSION; index++) {
            double difference = first[index] - second[index];
            sum += difference * difference;
        }
        return sum;
    }

    public static Map<Integer, List<Pass>> partitionByMatch(List<Pass> passes) {
        Map<Integer, List<Pass>> groups = new LinkedHashMap<Integer, List<Pass>>();
        for (int id = 1; id <= EXPECTED_MATCH_COUNT; id++) groups.put(id, new ArrayList<Pass>());
        for (Pass pass : passes) {
            List<Pass> group = groups.get(pass.matchId);
            if (group == null) throw new IllegalStateException("Invalid inferred match id: " + pass.matchId);
            group.add(pass);
        }
        return groups;
    }

    public static void verifyPartition(List<Pass> passes, Map<Integer, List<Pass>> groups) {
        int total = 0;
        IdentityHashMap<Pass, Boolean> seen = new IdentityHashMap<Pass, Boolean>();
        for (Map.Entry<Integer, List<Pass>> entry : groups.entrySet()) {
            if (entry.getKey() < 1 || entry.getKey() > EXPECTED_MATCH_COUNT) {
                throw new IllegalStateException("Unexpected group key: " + entry.getKey());
            }
            for (Pass pass : entry.getValue()) {
                if (pass.matchId != entry.getKey() || seen.put(pass, Boolean.TRUE) != null) {
                    throw new IllegalStateException("Partition contains a duplicate or misplaced pass.");
                }
                total++;
            }
        }
        if (groups.size() != EXPECTED_MATCH_COUNT || total != passes.size() || seen.size() != passes.size()) {
            throw new IllegalStateException("Partition invariant failed: " + total + " grouped passes for " + passes.size() + " rows.");
        }
        for (Pass pass : passes) if (!seen.containsKey(pass)) throw new IllegalStateException("Partition omits a parsed pass.");
    }

    public static boolean sameTeam(int firstId, int secondId) {
        return (firstId <= 14) == (secondId <= 14);
    }

    public static double calculateDistance(double x1, double y1, double x2, double y2) {
        return Math.hypot(x1 - x2, y1 - y2);
    }

    /** Angle at the origin point in radians, normalized to [0, pi]. */
    public static double calculateAngleThreePoints(double originX, double originY, double firstX, double firstY,
                                                    double secondX, double secondY) {
        double first = Math.atan2(firstY - originY, firstX - originX);
        double second = Math.atan2(secondY - originY, secondX - originX);
        double angle = Math.abs(second - first);
        return angle > Math.PI ? (2 * Math.PI) - angle : angle;
    }

    public static List<Evaluation> evaluateAll(List<Pass> passes, Map<Integer, List<Pass>> groups) {
        List<Evaluation> evaluations = new ArrayList<Evaluation>();
        evaluations.add(evaluateBaseline(passes));
        for (Strategy strategy : Strategy.values()) {
            if (strategy != Strategy.BASELINE) evaluations.add(evaluate(strategy, passes, groups));
        }
        return evaluations;
    }

    private static Evaluation evaluateBaseline(List<Pass> passes) {
        double top1 = 0, top2 = 0, top3 = 0;
        int denominator = 0;
        for (Pass pass : passes) {
            List<Player> eligible = pass.sameTeamCandidates();
            int candidates = eligible.size();
            if (pass.sender() == null || candidates == 0) continue;
            denominator++;
            if (indexOf(eligible, pass.receiverId) < 0) continue;
            top1 += 1.0 / candidates;
            top2 += Math.min(2, candidates) / (double) candidates;
            top3 += Math.min(3, candidates) / (double) candidates;
        }
        return Evaluation.expectedBaseline(denominator, top1, top2, top3);
    }

    private static Evaluation evaluate(Strategy strategy, List<Pass> passes, Map<Integer, List<Pass>> groups) {
        Evaluation result = new Evaluation(strategy.label, strategy.experimental);
        if (strategy == Strategy.SEQUENCE_PROXY) {
            for (List<Pass> group : groups.values()) {
                List<Pass> chronological = new ArrayList<Pass>(group);
                Collections.sort(chronological, new Comparator<Pass>() {
                    public int compare(Pass a, Pass b) { return Long.compare(a.timeStart, b.timeStart); }
                });
                int priorSender = -1;
                for (Pass pass : chronological) {
                    scorePass(result, strategy, pass, priorSender);
                    priorSender = pass.senderId;
                }
            }
        } else {
            for (Pass pass : passes) scorePass(result, strategy, pass, -1);
        }
        return result;
    }

    private static void scorePass(Evaluation evaluation, Strategy strategy, Pass pass, int priorSender) {
        if (pass.sender() == null || pass.sameTeamCandidates().isEmpty()) return;
        List<Player> ranking = rankCandidates(pass, strategy, priorSender);
        evaluation.denominator++;
        evaluation.perGroup.put(pass.matchId, evaluation.perGroup.containsKey(pass.matchId) ? evaluation.perGroup.get(pass.matchId) + 1 : 1);
        int position = indexOf(ranking, pass.receiverId);
        if (position == 0) evaluation.top1++;
        if (position >= 0 && position < 2) evaluation.top2++;
        if (position >= 0 && position < 3) evaluation.top3++;
        if (position != 0 && evaluation.errorSamples.size() < 5) {
            evaluation.errorSamples.add("group " + pass.matchId + ", sender " + pass.senderId + ", actual " + pass.receiverId
                    + ", predicted " + ranking.get(0).id);
        }
    }

    private static int indexOf(List<Player> players, int id) {
        for (int index = 0; index < players.size(); index++) if (players.get(index).id == id) return index;
        return -1;
    }

    public static List<Player> rankCandidates(final Pass pass, final Strategy strategy, final int priorSender) {
        final Player sender = pass.sender();
        final List<Player> opponents = pass.opponents();
        List<ScoredPlayer> scored = new ArrayList<ScoredPlayer>();
        for (Player candidate : pass.sameTeamCandidates()) {
            double distance = candidate.distanceTo(sender);
            double nearestOpponent = nearestOpponentDistance(candidate, opponents);
            int nearbyOpponents = countNearbyOpponents(candidate, opponents, CROWD_RADIUS_CM);
            int lineBlockers = countLineBlockers(sender, candidate, opponents);
            double score = distance;
            if (strategy == Strategy.PRESSURE || strategy == Strategy.LANE || strategy == Strategy.PROGRESSION) {
                score += nearestOpponent < PRESSURE_RADIUS_CM ? 900 : 0;
            } else if (strategy == Strategy.CROWDING || strategy == Strategy.CROWDING_LANE || strategy == Strategy.SEQUENCE_PROXY) {
                score += nearbyOpponents >= 1 ? 900 : 0;
                score += Math.max(0, nearbyOpponents - 1) * 55;
            }
            if (strategy == Strategy.LANE || strategy == Strategy.CROWDING_LANE) score += lineBlockers * 400;
            if (strategy == Strategy.PROGRESSION) score -= forwardProgressionProxy(pass, candidate) * 0.12;
            if (strategy == Strategy.SEQUENCE_PROXY && candidate.id == priorSender) score += 120;
            scored.add(new ScoredPlayer(candidate, score));
        }
        Collections.sort(scored, new Comparator<ScoredPlayer>() {
            public int compare(ScoredPlayer first, ScoredPlayer second) {
                int byScore = Double.compare(first.score, second.score);
                return byScore != 0 ? byScore : Integer.compare(first.player.id, second.player.id);
            }
        });
        List<Player> ranked = new ArrayList<Player>();
        for (ScoredPlayer score : scored) ranked.add(score.player);
        return ranked;
    }

    private static double nearestOpponentDistance(Player candidate, List<Player> opponents) {
        double nearest = Double.POSITIVE_INFINITY;
        for (Player opponent : opponents) nearest = Math.min(nearest, candidate.distanceTo(opponent));
        return nearest;
    }

    private static int countNearbyOpponents(Player candidate, List<Player> opponents, double radius) {
        int count = 0;
        for (Player opponent : opponents) if (candidate.distanceTo(opponent) <= radius) count++;
        return count;
    }

    /** Counts opponents close to the open segment from sender to candidate. */
    private static int countLineBlockers(Player sender, Player candidate, List<Player> opponents) {
        double dx = candidate.x - sender.x, dy = candidate.y - sender.y;
        double lengthSquared = dx * dx + dy * dy;
        if (lengthSquared == 0) return 0;
        int blockers = 0;
        for (Player opponent : opponents) {
            double projection = ((opponent.x - sender.x) * dx + (opponent.y - sender.y) * dy) / lengthSquared;
            if (projection <= 0.1 || projection >= 0.95) continue;
            double projectedX = sender.x + projection * dx;
            double projectedY = sender.y + projection * dy;
            if (calculateDistance(opponent.x, opponent.y, projectedX, projectedY) <= 250.0) blockers++;
        }
        return blockers;
    }

    /** A documented direction proxy, not a verified attacking-direction label. */
    private static double forwardProgressionProxy(Pass pass, Player candidate) {
        Player leftMost = null;
        for (Player player : pass.players) if (leftMost == null || player.x < leftMost.x) leftMost = player;
        if (leftMost == null) return 0;
        boolean senderOwnsLeftEdge = sameTeam(pass.senderId, leftMost.id);
        double deltaX = candidate.x - pass.sender().x;
        return senderOwnsLeftEdge ? deltaX : -deltaX;
    }

    private static DatasetStats collectStats(List<Pass> passes, Map<Integer, List<Pass>> groups) {
        DatasetStats stats = new DatasetStats();
        stats.rows = passes.size();
        for (Pass pass : passes) {
            if (pass.sender() == null) stats.missingSender++;
            if (pass.receiver() == null) stats.missingReceiver++;
            if (pass.sender() != null && pass.receiver() != null && !sameTeam(pass.senderId, pass.receiverId)) stats.crossTeamReceivers++;
            if (pass.sender() != null && !pass.sameTeamCandidates().isEmpty()) stats.evaluableRows++;
        }
        for (Map.Entry<Integer, List<Pass>> entry : groups.entrySet()) stats.groupSizes.put(entry.getKey(), entry.getValue().size());
        return stats;
    }

    private static Demo selectDemo(List<Pass> passes, Strategy strategy) {
        for (Pass pass : passes) {
            if (pass.sender() != null && pass.receiver() != null && pass.sameTeamCandidates().size() >= 3) {
                return new Demo(pass, rankCandidates(pass, strategy, -1), strategy);
            }
        }
        throw new IllegalStateException("No complete pass was available for the demo.");
    }

    private static void printSummary(Path csv, DatasetStats stats, List<Evaluation> evaluations, Demo demo, long elapsedMillis) {
        System.out.println("Football Pass-Receiver Predictor");
        System.out.println("Dataset: " + reportDatasetLabel(csv));
        System.out.println("Rows: " + stats.rows + " | inferred groups: " + stats.groupSizes.size() + " | partition total: " + stats.partitionTotal());
        System.out.println("Known sender missing: " + stats.missingSender + " | receiver missing: " + stats.missingReceiver
                + " | cross-team recorded receivers: " + stats.crossTeamReceivers);
        System.out.println("Evaluation denominator: " + stats.evaluableRows + " rows with a known sender and at least one on-field teammate.");
        System.out.println();
        System.out.printf(Locale.ROOT, "%-24s %9s %9s %9s %10s%n", "Strategy", "Top-1", "Top-2", "Top-3", "Rows");
        for (Evaluation evaluation : evaluations) {
            System.out.printf(Locale.ROOT, "%-24s %8.2f%% %8.2f%% %8.2f%% %10d%s%n", evaluation.name,
                    evaluation.top1Percent(), evaluation.top2Percent(), evaluation.top3Percent(), evaluation.denominator,
                    evaluation.experimental ? "  exploratory" : "");
        }
        System.out.println();
        System.out.println("Demo: inferred group " + demo.pass.matchId + ", sender " + demo.pass.senderId + ", recorded receiver " + demo.pass.receiverId);
        System.out.println("Top 3 using " + demo.strategy.label + ": " + demo.topThree());
        System.out.println("Completed in " + elapsedMillis + " ms. Groups are inferred formation clusters, not verified official match IDs.");
    }

    private static void writeReports(Path directory, Path csv, DatasetStats stats, List<Evaluation> evaluations, Demo demo,
                                     long elapsedMillis) throws IOException {
        Files.createDirectories(directory);
        writeMetrics(directory.resolve("verified_metrics.csv"), evaluations);
        writeSummary(directory.resolve("verified_run.txt"), csv, stats, evaluations, demo, elapsedMillis);
        writeGroups(directory.resolve("inferred_group_counts.csv"), stats);
        writeDemo(directory.resolve("demo_receiver_ranking.txt"), demo);
        writeErrorSamples(directory.resolve("error_samples.csv"), evaluations);
    }

    private static void writeMetrics(Path file, List<Evaluation> evaluations) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("strategy,experimental,denominator,top1_correct_or_expected,top1_percent,top2_correct_or_expected,top2_percent,top3_correct_or_expected,top3_percent\n");
            for (Evaluation value : evaluations) writer.write(value.csvRow() + "\n");
        }
    }

    private static void writeSummary(Path file, Path csv, DatasetStats stats, List<Evaluation> evaluations, Demo demo,
                                     long elapsedMillis) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("FOOTBALL PASS-RECEIVER PREDICTOR — VERIFIED LOCAL RUN\n");
            writer.write("Dataset: " + reportDatasetLabel(csv) + "\n");
            writer.write("Rows: " + stats.rows + "\nInferred groups: " + stats.groupSizes.size() + "\nPartition total: " + stats.partitionTotal() + "\n");
            writer.write("Missing sender coordinates: " + stats.missingSender + "\nMissing receiver coordinates: " + stats.missingReceiver + "\n");
            writer.write("Cross-team recorded receivers: " + stats.crossTeamReceivers + "\nEvaluation denominator: " + stats.evaluableRows + "\n\n");
            for (Evaluation value : evaluations) writer.write(value.humanRow() + "\n");
            writer.write("\nDemo: " + demo.describe() + "\nElapsed milliseconds: " + elapsedMillis + "\n");
            writer.write("Note: inferred formation clusters are deterministic under this implementation but are not verified official match IDs.\n");
        }
    }

    private static String reportDatasetLabel(Path csv) {
        Path project = Paths.get("").toAbsolutePath().normalize();
        Path absolute = csv.toAbsolutePath().normalize();
        return absolute.startsWith(project) ? project.relativize(absolute).toString().replace('\\', '/')
                : csv.getFileName() + " (external input)";
    }

    private static void writeGroups(Path file, DatasetStats stats) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("inferred_group,pass_rows\n");
            for (Map.Entry<Integer, Integer> entry : stats.groupSizes.entrySet()) writer.write(entry.getKey() + "," + entry.getValue() + "\n");
        }
    }

    private static void writeDemo(Path file, Demo demo) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write(demo.describe() + "\n");
            for (int i = 0; i < Math.min(5, demo.ranking.size()); i++) writer.write((i + 1) + ". " + demo.ranking.get(i) + "\n");
        }
    }

    private static void writeErrorSamples(Path file, List<Evaluation> evaluations) throws IOException {
        try (BufferedWriter writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            writer.write("strategy,experimental,example\n");
            for (Evaluation evaluation : evaluations) {
                for (String example : evaluation.errorSamples) {
                    writer.write(csvCell(evaluation.name) + "," + evaluation.experimental + "," + csvCell(example) + "\n");
                }
            }
        }
    }

    private static String csvCell(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    public enum Strategy {
        BASELINE("Uniform baseline", false),
        NEAREST("Nearest teammate", false),
        PRESSURE("Nearest + pressure", false),
        LANE("Pressure + passing lane", false),
        PROGRESSION("Progression proxy", true),
        CROWDING("Crowding-aware", false),
        CROWDING_LANE("Crowding + lane", false),
        SEQUENCE_PROXY("Sequence proxy", true);

        final String label;
        final boolean experimental;
        Strategy(String label, boolean experimental) { this.label = label; this.experimental = experimental; }
    }

    public static final class Evaluation {
        final String name;
        final boolean experimental;
        int denominator, top1, top2, top3;
        double expectedTop1, expectedTop2, expectedTop3;
        final Map<Integer, Integer> perGroup = new LinkedHashMap<Integer, Integer>();
        final List<String> errorSamples = new ArrayList<String>();
        Evaluation(String name, boolean experimental) { this.name = name; this.experimental = experimental; }
        static Evaluation expectedBaseline(int denominator, double one, double two, double three) {
            Evaluation result = new Evaluation(Strategy.BASELINE.label, false);
            result.denominator = denominator; result.expectedTop1 = one; result.expectedTop2 = two; result.expectedTop3 = three;
            return result;
        }
        boolean expected() { return Strategy.BASELINE.label.equals(name); }
        double top1Percent() { return denominator == 0 ? 0 : (expected() ? expectedTop1 : top1) * 100.0 / denominator; }
        double top2Percent() { return denominator == 0 ? 0 : (expected() ? expectedTop2 : top2) * 100.0 / denominator; }
        double top3Percent() { return denominator == 0 ? 0 : (expected() ? expectedTop3 : top3) * 100.0 / denominator; }
        String csvRow() { return String.format(Locale.ROOT, "%s,%s,%d,%.4f,%.4f,%.4f,%.4f,%.4f,%.4f", name, experimental, denominator,
                expected() ? expectedTop1 : (double) top1, top1Percent(), expected() ? expectedTop2 : (double) top2, top2Percent(),
                expected() ? expectedTop3 : (double) top3, top3Percent()); }
        String humanRow() { return String.format(Locale.ROOT, "%s%s — Top-1 %.2f%% | Top-2 %.2f%% | Top-3 %.2f%% | %d rows",
                name, experimental ? " (exploratory)" : "", top1Percent(), top2Percent(), top3Percent(), denominator); }
    }

    private static final class ScoredPlayer { final Player player; final double score; ScoredPlayer(Player player, double score) { this.player = player; this.score = score; } }
    private static final class DatasetStats {
        int rows, missingSender, missingReceiver, crossTeamReceivers, evaluableRows;
        final Map<Integer, Integer> groupSizes = new LinkedHashMap<Integer, Integer>();
        int partitionTotal() { int total = 0; for (int value : groupSizes.values()) total += value; return total; }
    }
    private static final class Demo {
        final Pass pass; final List<Player> ranking; final Strategy strategy;
        Demo(Pass pass, List<Player> ranking, Strategy strategy) { this.pass = pass; this.ranking = ranking; this.strategy = strategy; }
        String topThree() { return ranking.subList(0, Math.min(3, ranking.size())).toString(); }
        String describe() { return "Inferred group " + pass.matchId + "; sender " + pass.senderId + "; recorded receiver " + pass.receiverId
                + "; strategy " + strategy.label + "; top three " + topThree(); }
    }
    private static final class Configuration {
        static final String USAGE = "Usage: MainPassPredictor [--data path] [--reports directory] [--no-reports] [--validate-only] [--help]";
        final Path csvPath; final Path reportDirectory; final boolean noReports, validateOnly, help;
        Configuration(Path csvPath, Path reportDirectory, boolean noReports, boolean validateOnly, boolean help) {
            this.csvPath = csvPath; this.reportDirectory = reportDirectory; this.noReports = noReports;
            this.validateOnly = validateOnly; this.help = help;
        }
        static Configuration parse(String[] args) {
            Path csv = Paths.get("data", "passes.csv"); Path reports = Paths.get("reports");
            boolean noReports = false, validateOnly = false, help = false;
            for (int index = 0; index < args.length; index++) {
                if ("--data".equals(args[index]) && index + 1 < args.length) csv = Paths.get(args[++index]);
                else if ("--reports".equals(args[index]) && index + 1 < args.length) reports = Paths.get(args[++index]);
                else if ("--no-reports".equals(args[index])) noReports = true;
                else if ("--validate-only".equals(args[index])) validateOnly = true;
                else if ("--help".equals(args[index])) help = true;
                else throw new IllegalArgumentException(USAGE);
            }
            return new Configuration(csv, reports, noReports, validateOnly, help);
        }
    }
}
