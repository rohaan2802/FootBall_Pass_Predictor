package sports;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Dependency-free behavioural checks. Run with: java -ea -cp build sports.PredictorTests */
public final class PredictorTests {
    public static void main(String[] args) throws Exception {
        testDistanceAndAngle();
        testMalformedRowIsRejected();
        testSameTeamFiltering();
        testPartitionIsCompleteAndDeterministic();
        testRankingHasNoOpponents();
        testUnrankableReceiverIsBaselineMiss();
        testPartitionRejectsDuplicate();
        testNonFiniteCoordinateIsRejected();
        testIncorrectMiddleHeaderIsRejected();
        System.out.println("PASS: 9 focused predictor checks completed.");
    }

    private static void testDistanceAndAngle() {
        require(Math.abs(MainPassPredictor.calculateDistance(0, 0, 3, 4) - 5.0) < 0.00001, "3-4-5 distance");
        require(Math.abs(MainPassPredictor.calculateAngleThreePoints(0, 0, 1, 0, 0, 1) - Math.PI / 2) < 0.00001, "right angle");
    }

    private static void testMalformedRowIsRejected() {
        try { MainPassPredictor.parseCsvRow("1,2,3", 9); throw new AssertionError("short row accepted"); }
        catch (IOException expected) { require(expected.getMessage().contains("Line 9"), "useful parser error"); }
    }

    private static void testSameTeamFiltering() {
        Pass pass = pass(1, 2, new Player(1, 0, 0), new Player(2, 100, 0), new Player(15, 80, 0));
        require(pass.sameTeamCandidates().size() == 1 && pass.sameTeamCandidates().get(0).id == 2, "same-team candidate filter");
    }

    private static void testPartitionIsCompleteAndDeterministic() {
        List<Pass> first = syntheticPasses(); List<Pass> second = syntheticPasses();
        MainPassPredictor.assignMatchIds(first); MainPassPredictor.assignMatchIds(second);
        for (int index = 0; index < first.size(); index++) require(first.get(index).matchId == second.get(index).matchId, "deterministic cluster id");
        Map<Integer, List<Pass>> groups = MainPassPredictor.partitionByMatch(first);
        MainPassPredictor.verifyPartition(first, groups);
    }

    private static void testRankingHasNoOpponents() {
        Pass pass = pass(1, 2, new Player(1, 0, 0), new Player(2, 300, 0), new Player(3, 80, 0), new Player(15, 150, 20));
        List<Player> ranked = MainPassPredictor.rankCandidates(pass, MainPassPredictor.Strategy.CROWDING_LANE, -1);
        require(ranked.size() == 2 && ranked.get(0).id <= 14 && ranked.get(1).id <= 14, "ranking excludes opposing team");
    }

    private static void testUnrankableReceiverIsBaselineMiss() {
        Player sender = new Player(1, 0, 0), first = new Player(2, 100, 0), second = new Player(3, 200, 0);
        Pass miss = pass(1, 15, sender, first, second, new Player(15, 150, 0));
        Pass hit = pass(1, 2, sender, first, second);
        miss.matchId = 1; hit.matchId = 1;
        List<Pass> passes = Arrays.asList(miss, hit);
        MainPassPredictor.Evaluation baseline = MainPassPredictor.evaluateAll(passes,
                MainPassPredictor.partitionByMatch(passes)).get(0);
        require(baseline.denominator == 2, "baseline retains unrankable receiver in denominator");
        require(Math.abs(baseline.top1Percent() - 25.0) < 0.00001, "uniform Top-1 accounts for impossible target");
        require(Math.abs(baseline.top2Percent() - 50.0) < 0.00001, "uniform Top-2 accounts for impossible target");
    }

    private static void testPartitionRejectsDuplicate() {
        List<Pass> passes = syntheticPasses();
        MainPassPredictor.assignMatchIds(passes);
        Map<Integer, List<Pass>> groups = MainPassPredictor.partitionByMatch(passes);
        groups.get(passes.get(0).matchId).add(passes.get(0));
        try { MainPassPredictor.verifyPartition(passes, groups); throw new AssertionError("duplicate pass accepted"); }
        catch (IllegalStateException expected) { require(expected.getMessage().contains("duplicate"), "duplicate partition error"); }
    }

    private static void testNonFiniteCoordinateIsRejected() {
        String[] fields = new String[MainPassPredictor.CSV_COLUMNS];
        Arrays.fill(fields, "");
        fields[0] = "1"; fields[1] = "2"; fields[2] = "1"; fields[3] = "2";
        fields[4] = "NaN"; fields[32] = "0";
        try { MainPassPredictor.parseCsvRow(String.join(",", fields), 5); throw new AssertionError("NaN accepted"); }
        catch (IOException expected) { require(expected.getMessage().contains("x_1"), "coordinate error identifies field"); }
    }

    private static void testIncorrectMiddleHeaderIsRejected() throws IOException {
        String[] fields = new String[MainPassPredictor.CSV_COLUMNS];
        fields[0] = "time_start"; fields[1] = "time_end"; fields[2] = "sender_id"; fields[3] = "receiver_id";
        for (int index = 1; index <= MainPassPredictor.PLAYER_COUNT; index++) {
            fields[3 + index] = "x_" + index;
            fields[31 + index] = "y_" + index;
        }
        fields[10] = "wrong_column";
        Path csv = Files.createTempFile("bad-pass-header", ".csv");
        try {
            Files.write(csv, Arrays.asList(String.join(",", fields)), StandardCharsets.UTF_8);
            try { MainPassPredictor.loadCsv(csv); throw new AssertionError("middle header change accepted"); }
            catch (IOException expected) { require(expected.getMessage().contains("column"), "header error identifies column"); }
        } finally { Files.deleteIfExists(csv); }
    }

    private static List<Pass> syntheticPasses() {
        List<Pass> passes = new ArrayList<Pass>();
        for (int index = 0; index < 14; index++) {
            double[] formation = new double[MainPassPredictor.FORMATION_DIMENSION]; formation[0] = index * 100; formation[1] = index * 50;
            passes.add(new Pass(index, index + 1, 1, 2, Arrays.asList(new Player(1, index * 100, 0), new Player(2, index * 100 + 50, 0)), formation));
        }
        return passes;
    }

    private static Pass pass(int sender, int receiver, Player... players) {
        return new Pass(0, 1, sender, receiver, Arrays.asList(players), new double[MainPassPredictor.FORMATION_DIMENSION]);
    }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
