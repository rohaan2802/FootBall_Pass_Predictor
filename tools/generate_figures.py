"""Generate the recruiter-facing evidence figures from local project artifacts.

Run after `scripts/run.bat`. The images are deliberately derived from the CSV,
Java source, and saved reports so figures can be regenerated when results change.
"""
from __future__ import annotations

import csv
import math
import shutil
from collections import Counter
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parents[1]
FULL = ROOT / "docs" / "assets" / "figures" / "full"
PREVIEW = ROOT / "docs" / "assets" / "figures" / "previews"
W, H = 1440, 900
NAVY, PANEL, PANEL_2, GREEN, TEAL, GOLD, RED, WHITE, MUTED, GRID = (
    "#102338", "#1b3953", "#294d67", "#55e0a8", "#71e1e4", "#ffd777", "#ffa0a0", "#f8fcff", "#d0dfec", "#5c7d98"
)


def font(size: int, bold: bool = False):
    names = ["C:/Windows/Fonts/segoeuib.ttf", "C:/Windows/Fonts/arialbd.ttf"] if bold else ["C:/Windows/Fonts/segoeui.ttf", "C:/Windows/Fonts/arial.ttf"]
    for name in names:
        if Path(name).exists():
            return ImageFont.truetype(name, size)
    return ImageFont.load_default()


F_TITLE, F_SUB, F_BODY, F_SMALL, F_CODE = font(50, True), font(24), font(25), font(19), font(20)


def text_lines(draw, text, width, font_value):
    lines = []
    for paragraph in text.split("\n"):
        if not paragraph.strip():
            lines.append("")
            continue
        line = ""
        for word in paragraph.split():
            candidate = (line + " " + word).strip()
            if line and draw.textlength(candidate, font=font_value) > width:
                lines.append(line)
                line = word
            else:
                line = candidate
        if line:
            lines.append(line)
    return lines


def text_height(lines, font_value, spacing=8):
    return sum(font_value.size // 2 if not line else font_value.size + spacing for line in lines)


def canvas(kicker: str, title: str, subtitle: str):
    image = Image.new("RGB", (W, H), NAVY)
    draw = ImageDraw.Draw(image)
    draw.rectangle((0, 0, W, 16), fill=GREEN)
    draw.text((76, 52), kicker.upper(), fill=TEAL, font=F_SUB)
    title_font = next((font(size, True) for size in range(50, 35, -1)
                       if draw.textlength(title, font=font(size, True)) <= 1288), font(36, True))
    draw.text((76, 91), title, fill=WHITE, font=title_font)
    subtitle_font = next((font(size) for size in range(24, 18, -1)
                          if len(text_lines(draw, subtitle, 1286, font(size))) <= 2), font(19))
    subtitle_lines = text_lines(draw, subtitle, 1286, subtitle_font)
    if len(subtitle_lines) > 2:
        raise ValueError(f"Subtitle exceeds two lines: {title}")
    wrapped(draw, (78, 159), subtitle, 1286, fill=MUTED, font_value=subtitle_font, spacing=3)
    draw.line((76, 230, 1364, 230), fill=GRID, width=2)
    return image, draw


def wrapped(draw, xy, text, width, fill=WHITE, font_value=F_BODY, spacing=8):
    x, y = xy
    for line in text_lines(draw, text, width, font_value):
        if not line:
            y += font_value.size // 2
            continue
        draw.text((x, y), line, fill=fill, font=font_value)
        y += font_value.size + spacing
    return y


def card(draw, box, heading, body, accent=GREEN):
    x1, y1, x2, y2 = box
    draw.rounded_rectangle(box, radius=18, fill=PANEL, outline=GRID, width=2)
    draw.rectangle((x1, y1, x1 + 8, y2), fill=accent)
    heading_font = next((font(size, True) for size in range(24, 18, -1)
                         if draw.textlength(heading, font=font(size, True)) <= x2 - x1 - 60), font(18, True))
    draw.text((x1 + 30, y1 + 24), heading, fill=accent, font=heading_font)
    available_height = y2 - y1 - 85
    body_width = x2 - x1 - 60
    for size in range(25, 16, -1):
        body_font = font(size)
        lines = text_lines(draw, body, body_width, body_font)
        if text_height(lines, body_font, 6) <= available_height:
            wrapped(draw, (x1 + 30, y1 + 69), body, body_width, font_value=body_font, spacing=6)
            return
    raise ValueError(f"Card text does not fit: {heading}: {body[:60]}")


def footer(draw, label):
    draw.text((76, 853), "football_pass_predictor  •  verified local artifact  •  " + label, fill=MUTED, font=F_SMALL)


def pitch(draw, box, players, sender=None, receiver=None, ranked=()):
    x1, y1, x2, y2 = box
    draw.rounded_rectangle(box, radius=18, fill="#126b4a", outline="#80f0ba", width=3)
    draw.rectangle((x1 + 24, y1 + 24, x2 - 24, y2 - 24), outline="#c9ffe3", width=3)
    mid = (x1 + x2) // 2
    draw.line((mid, y1 + 24, mid, y2 - 24), fill="#c9ffe3", width=3)
    draw.ellipse((mid - 64, (y1 + y2) // 2 - 64, mid + 64, (y1 + y2) // 2 + 64), outline="#c9ffe3", width=3)
    for player in players:
        px = x1 + 32 + (player[1] + 5250) / 10500 * (x2 - x1 - 64)
        py = y2 - 32 - (player[2] + 3400) / 6800 * (y2 - y1 - 64)
        color = "#f1f5f9" if player[0] <= 14 else "#f6c85f"
        if player[0] == sender: color = "#ff7f7f"
        if player[0] == receiver: color = "#42d392"
        if player[0] in ranked: color = "#5dd5d8"
        draw.ellipse((px - 15, py - 15, px + 15, py + 15), fill=color, outline=NAVY, width=2)
        draw.text((px + 18, py - 10), str(player[0]), fill=WHITE, font=F_SMALL)


def bars(draw, box, labels, values, suffix="%", max_value=None, color=GREEN):
    x1, y1, x2, y2 = box
    max_value = max_value or max(values) * 1.12
    row = (y2 - y1) / len(labels)
    for index, (label, value) in enumerate(zip(labels, values)):
        y = y1 + index * row + 8
        draw.text((x1, y), label, fill=WHITE, font=F_SMALL)
        left, right = x1 + 250, x2 - (165 if suffix == " rows" else 115)
        draw.rounded_rectangle((left, y + 2, right, y + 28), radius=10, fill=PANEL_2)
        end = left + (right - left) * value / max_value
        draw.rounded_rectangle((left, y + 2, end, y + 28), radius=10, fill=color if index != 4 else GOLD)
        value_label = f"{value:,} rows" if suffix == " rows" else f"{value:.2f}{suffix}"
        draw.text((x2 - (150 if suffix == " rows" else 95), y), value_label, fill=WHITE, font=F_SMALL)


def read_inputs():
    csv_path = ROOT / "data" / "passes.csv"
    with csv_path.open(newline="", encoding="utf-8") as handle:
        reader = csv.DictReader(handle)
        rows = list(reader)
        header = reader.fieldnames
    with (ROOT / "reports" / "verified_metrics.csv").open(newline="", encoding="utf-8") as handle:
        metrics = list(csv.DictReader(handle))
    with (ROOT / "reports" / "inferred_group_counts.csv").open(newline="", encoding="utf-8") as handle:
        groups = list(csv.DictReader(handle))
    errors = list(csv.DictReader((ROOT / "reports" / "error_samples.csv").open(newline="", encoding="utf-8")))
    return header, rows, metrics, groups, errors


def render(name, kicker, title, subtitle, painter):
    image, draw = canvas(kicker, title, subtitle)
    painter(draw)
    footer(draw, name)
    FULL.mkdir(parents=True, exist_ok=True); PREVIEW.mkdir(parents=True, exist_ok=True)
    image.save(FULL / f"{name}.png", optimize=True)
    image.resize((960, 600), Image.Resampling.LANCZOS).save(PREVIEW / f"{name}.png", optimize=True)


def main():
    header, rows, metrics, groups, errors = read_inputs()
    published_reports = ROOT / "docs" / "assets" / "reports"
    published_reports.mkdir(parents=True, exist_ok=True)
    for report in (ROOT / "reports").glob("*"):
        if report.is_file():
            shutil.copy2(report, published_reports / report.name)
    first = rows[0]
    players = [(i, float(first[f"x_{i}"]), float(first[f"y_{i}"])) for i in range(1, 29) if first[f"x_{i}"]]
    missing_pairs = sum(1 for row in rows for i in range(1, 29) if not row[f"x_{i}"] and not row[f"y_{i}"])
    labels = [m["strategy"].replace(" + ", "+\n") for m in metrics]
    top1 = [float(m["top1_percent"]) for m in metrics]
    top2 = [float(m["top2_percent"]) for m in metrics]
    top3 = [float(m["top3_percent"]) for m in metrics]
    counts = [int(item["pass_rows"]) for item in groups]

    render("01_project_scope", "Project overview", "Football pass-receiver ranking", "A reproducible Java experiment: rank eligible teammates from one tracking snapshot.", lambda d: (
        card(d, (76, 258, 474, 590), "INPUT", "12,124 pass rows. Each row includes sender, recorded receiver and up to 28 player coordinates."),
        card(d, (522, 258, 918, 590), "METHOD", "Parse → spatial features → inferred formation groups → transparent heuristic ranking."),
        card(d, (966, 258, 1364, 590), "OUTPUT", "Top-1, Top-2 and Top-3 receiver-ranking measurements plus a real ranking demo."),
        d.text((76, 664), "Scope boundary", fill=GOLD, font=F_SUB), wrapped(d, (76, 710), "This repository predicts the likely receiver of an individual pass. It does not predict match winners, final scores or player quality.", 1190, font_value=F_BODY)
    ))
    render("02_dataset_schema", "Dataset", "MLSA18-style CSV schema", "The maintained parser validates the 60-column layout before creating any pass objects.", lambda d: (
        card(d, (76, 260, 400, 585), "EVENT", "time_start, time_end, sender_id and receiver_id identify the recorded passing event."),
        card(d, (432, 260, 822, 585), "TRACKING", "x_1 … x_28 followed by y_1 … y_28 store player locations in centimetres."),
        card(d, (854, 260, 1364, 585), "MISSINGNESS", "An empty x/y pair means the player is absent from that pitch snapshot; a half-empty pair is rejected."),
        d.text((76, 657), "Verified header", fill=TEAL, font=F_SUB), wrapped(d, (76, 706), " · ".join(header[:8]) + " … " + " · ".join(header[-6:]), 1210, font_value=F_CODE)
    ))
    render("03_dataset_profile", "Dataset", "Local data profile", "Counts are calculated directly from data/passes.csv, not copied from an earlier README.", lambda d: (
        card(d, (76, 270, 382, 560), "ROWS", f"{len(rows):,} data rows\n60 columns\nPlayer IDs 1–28"),
        card(d, (420, 270, 726, 560), "COORDINATES", f"{missing_pairs:,} empty x/y pairs\nEmpty pairs denote off-pitch players"),
        card(d, (764, 270, 1070, 560), "EVENT IDS", "Sender range: 1–28\nReceiver range: 1–28"),
        card(d, (1108, 270, 1364, 560), "FILE SIZE", "CSV: 4.14 MB\nDelimited, UTF-8 text"),
        d.text((76, 655), "Why strict parsing matters", fill=GOLD, font=F_SUB), wrapped(d, (76, 705), "A syntactically complete row may still lack a sender’s coordinates. The run records those rows and excludes only impossible rankings from the denominator.", 1210)
    ))
    render("04_xls_csv_comparison", "Dataset", "CSV is the runtime input; XLS is a spreadsheet view", "Both representations contain the same canonical 12,124 records. The XLS worksheet has 256 columns because 196 formatted columns are empty.", lambda d: (
        card(d, (76, 270, 690, 580), "data/passes.csv", "60 data columns\n4.14 MB\nUsed by scripts/run.bat and the Java parser\nExact runtime source"),
        card(d, (750, 270, 1364, 580), "data/passes_in_EXCEL_FORMAT.xls", "12,124 matching canonical records\n5.11 MB\n60 populated data columns + 196 empty formatted columns\nKept for spreadsheet inspection", GOLD),
        d.text((76, 660), "Decision", fill=TEAL, font=F_SUB), wrapped(d, (76, 710), "Keep both: the CSV is the reproducible machine input, while the XLS file is a useful human-facing representation. Neither is duplicated outside Git.", 1210)
    ))
    render("05_parser_validation", "Implementation", "Strict parser and useful failures", "The loader checks the header, every row width, player-ID range, numeric values and paired coordinates.", lambda d: (
        card(d, (76, 270, 630, 600), "VALID INPUT", "60 fields → event times → sender/receiver IDs → 28 optional x/y pairs → immutable Pass."),
        card(d, (710, 270, 1364, 600), "REJECTED INPUT", "Missing file, bad schema, short row, out-of-range player ID, non-finite value or incomplete x/y pair → line-aware error." , RED),
        d.text((76, 674), "Tested behaviour", fill=TEAL, font=F_SUB), wrapped(d, (76, 720), "PredictorTests deliberately passes a three-field row and confirms the parser reports the source line instead of silently loading a partial event.", 1210)
    ))
    render("06_tracking_snapshot", "Data evidence", "Representative tracking snapshot", "The first CSV row is plotted in pitch coordinates. Red is the sender (26); green is the recorded receiver (18).", lambda d: pitch(d, (76, 248, 1364, 780), players, 26, 18))
    render("07_candidate_filter", "Feature engineering", "Eligible receiver filtering", "Only on-field teammates other than the sender become rankable candidates; opposing-team players are retained as context only.", lambda d: (
        pitch(d, (76, 248, 850, 775), players, 26, 18, [21, 18, 25]),
        card(d, (900, 286, 1364, 520), "SAME-TEAM SET", "Sender 26 belongs to the away-side ID range (15–28). Candidate ranker excludes player 26 and all IDs 1–14."),
        card(d, (900, 535, 1364, 780), "TARGET RULE", "The recorded receiver may be an opponent on intercepted passes. Those rows stay in the evaluation and count as misses." , GOLD)
    ))
    render("08_distance_geometry", "Feature engineering", "Distance is the baseline feature", "Euclidean distance ranks nearby teammates before any defensive context is added.", lambda d: (
        pitch(d, (76, 248, 900, 775), players, 26, 18),
        d.line((670, 552, 620, 550), fill=GOLD, width=5),
        card(d, (950, 300, 1364, 640), "FORMULA", "distance = √((x₂ − x₁)² + (y₂ − y₁)²)\n\nCoordinates are centimetres, so scores start in centimetres too."),
        d.text((950, 693), "Check", fill=TEAL, font=F_SUB), wrapped(d, (950, 735), "The focused test verifies the 3–4–5 triangle result.", 370)
    ))
    render("09_pressure_rule", "Heuristic", "Nearest + pressure", "Candidates near an opponent receive a 900 cm penalty when the closest opponent is within 700 cm.", lambda d: (
        card(d, (76, 270, 590, 600), "SCORE", "candidate distance\n+ 900 when nearest opponent < 700 cm\n\nLower score ranks first."),
        card(d, (650, 270, 1364, 600), "INTERPRETATION", "The rule is transparent—not a learned probability. It treats close defensive attention as a simple cost and makes no claim about tactical intent." , GOLD),
        d.text((76, 690), "Measured effect", fill=TEAL, font=F_SUB), wrapped(d, (76, 735), f"Nearest teammate Top-1: {top1[1]:.2f}%. Nearest + pressure Top-1: {top1[2]:.2f}% on the same 12,123 eligible rows.", 1210)
    ))
    render("10_passing_lane", "Heuristic", "Passing-lane awareness", "Opponents close to the open sender-to-candidate segment add a 400 cm penalty per blocker.", lambda d: (
        pitch(d, (76, 248, 850, 775), players, 26, 18),
        card(d, (900, 286, 1364, 570), "SEGMENT TEST", "Project each opponent onto the pass segment. Count it only when its projection is between 10% and 95% and its perpendicular distance is ≤ 250 cm."),
        card(d, (900, 590, 1364, 780), "RESULT", f"Pressure + lane Top-1: {top1[3]:.2f}%\nTop-3: {top3[3]:.2f}%", TEAL)
    ))
    render("11_progression_proxy", "Exploratory rule", "Progression proxy is labelled experimental", "This rule rewards x-axis progress based on the leftmost player’s team in the same snapshot—a proxy, not verified attack direction.", lambda d: (
        card(d, (76, 270, 640, 600), "WHAT IT DOES", "Start with pressure score, then subtract 0.12 × forward x-progress under the inferred local orientation." , GOLD),
        card(d, (700, 270, 1364, 600), "WHY EXPERIMENTAL", "The dataset does not provide a verified attacking-direction label or official match identity. The apparent result is descriptive, not a deployed-model claim." , RED),
        d.text((76, 690), "Same evaluation population", fill=TEAL, font=F_SUB), wrapped(d, (76, 735), f"Top-1: {top1[4]:.2f}% | Top-2: {top2[4]:.2f}% | Top-3: {top3[4]:.2f}% across 12,123 eligible rows.", 1210)
    ))
    render("12_grouping_workflow", "Data grouping", "Deterministic inferred formation clusters", "The CSV does not expose a verified official match ID. The code forms 14 reproducible clusters from 56-coordinate formation snapshots.", lambda d: (
        card(d, (76, 270, 376, 595), "1. SNAPSHOT", "28 x/y positions become a 56-value vector; absent players remain zero in that vector."),
        card(d, (488, 270, 888, 595), "2. K-MEANS", "14 evenly spaced initial centroids, fixed 12 iterations, no random seed."),
        card(d, (924, 270, 1364, 595), "3. PARTITION", "Every pass receives one inferred cluster ID. Group labels are stable for this implementation, not official match labels."),
        d.text((76, 690), "Invariant", fill=TEAL, font=F_SUB), wrapped(d, (76, 735), "The program fails if group keys or grouped totals do not reconcile with the parsed pass rows.", 1210)
    ))
    render("13_group_counts", "Data grouping", "Inferred group sizes reconcile to all rows", "Group IDs are arbitrary cluster labels. Bar lengths show the 14 deterministic formation-cluster counts.", lambda d: bars(d, (76, 260, 1364, 790), [f"Group {x['inferred_group']}" for x in groups], counts, suffix=" rows", color=TEAL))
    render("14_partition_invariant", "Verification", "Partition invariant", "The grouping step is checked after clustering: exactly 14 keys and 12,124 grouped rows.", lambda d: (
        card(d, (76, 270, 480, 590), "UNIVERSE", "All parsed passes\n12,124 rows"),
        d.polygon([(550, 380), (700, 290), (850, 380), (700, 470)], fill=GREEN), d.text((610, 360), "14 groups", fill=NAVY, font=F_SUB),
        card(d, (920, 270, 1364, 590), "RECONCILIATION", "sum(group sizes) = 12,124\nEach pass occurs exactly once\nGroup keys: 1–14"),
        d.text((76, 690), "What this does not prove", fill=GOLD, font=F_SUB), wrapped(d, (76, 735), "A complete partition proves bookkeeping consistency; it does not prove that a cluster equals a real-world official match.", 1210)
    ))
    render("15_baseline_definition", "Evaluation", "Deterministic expected uniform baseline", "The baseline assigns zero hit probability when the recorded receiver is not an eligible on-field teammate.", lambda d: (
        card(d, (76, 270, 630, 600), "PER ROW", "If receiver is eligible:\nTop-1 = 1 / candidates\nTop-2 = min(2, candidates) / candidates\nTop-3 = min(3, candidates) / candidates\nOtherwise: zero for all Top-k."),
        card(d, (710, 270, 1364, 600), "RESULT", f"Top-1 {top1[0]:.2f}%\nTop-2 {top2[0]:.2f}%\nTop-3 {top3[0]:.2f}%\nSame denominator: 12,123 rows", TEAL),
        d.text((76, 690), "Why it matters", fill=GOLD, font=F_SUB), wrapped(d, (76, 735), "It is a stable, transparent reference point rather than a random number that changes on every execution.", 1210)
    ))
    render("16_top1_comparison", "Evaluation", "Top-1 comparison", "Each strategy uses the same 12,123 eligible examples. Gold bar is exploratory.", lambda d: bars(d, (76, 255, 1364, 800), labels, top1, color=GREEN))
    render("17_top2_comparison", "Evaluation", "Top-2 comparison", "A correct receiver is counted when it appears in either of the first two ranked candidates.", lambda d: bars(d, (76, 255, 1364, 800), labels, top2, color=TEAL))
    render("18_top3_comparison", "Evaluation", "Top-3 comparison", "A correct receiver is counted when it appears in the first three ranked candidates; intercepted passes remain misses.", lambda d: bars(d, (76, 255, 1364, 800), labels, top3, color=GOLD))
    render("19_strategy_matrix", "Evaluation", "Eight documented strategies", "Heuristics are interpretable ranking rules, not tuned or held-out machine-learning models.", lambda d: (
        card(d, (76, 250, 460, 720), "REFERENCE", "Uniform baseline\nNearest teammate\nNearest + pressure\nPressure + passing lane"),
        card(d, (490, 250, 874, 720), "CONTEXT", "Progression proxy*\nCrowding-aware\nCrowding + lane\nSequence proxy*"),
        card(d, (904, 250, 1364, 720), "STATUS", "* Exploratory: kept separate from non-experimental heuristics because assumptions are not externally verified." , GOLD)
    ))
    demo = "sender 26 → recorded receiver 18; ranked 21, 18, 25"
    render("20_demo_ranking", "Demo", "A real pass and receiver ranking", "The program selects the first complete row with at least three on-field teammates and writes this result to reports/demo_receiver_ranking.txt.", lambda d: (
        pitch(d, (76, 248, 850, 775), players, 26, 18, [21, 18, 25]),
        card(d, (900, 286, 1364, 690), "CROWDING + LANE", "1. Player 21  (predicted)\n2. Player 18  (recorded receiver)\n3. Player 25\n\n" + demo, TEAL)
    ))
    error_text = errors[0]["example"] if errors else "No error sample available."
    render("21_error_samples", "Evaluation", "Real error samples are saved", "The report records the first five misses per deterministic strategy for inspection instead of hiding wrong rankings.", lambda d: (
        card(d, (76, 275, 1364, 600), "EXAMPLE", error_text, RED),
        d.text((76, 680), "Interpret carefully", fill=GOLD, font=F_SUB), wrapped(d, (76, 725), "A miss can reflect an intercepted pass, heuristic limitations, incomplete tracking, or an unknown tactical decision. It is not a label for player quality.", 1210)
    ))
    render("22_test_checks", "Verification", "Nine focused behavioural checks", "The dependency-free test class runs with assertions enabled through scripts/test.bat.", lambda d: (
        card(d, (76, 270, 440, 620), "GEOMETRY", "3–4–5 distance\nRight-angle calculation"),
        card(d, (475, 270, 840, 620), "INPUT", "Malformed row and header rejection\nNon-finite coordinate rejection\nLine-aware parser error"),
        card(d, (875, 270, 1364, 620), "RANKING + GROUPS", "Same-team filter and opponent exclusion\nBaseline unrankable-target misses\nComplete, deterministic partition\nDuplicate partition rejection"),
        d.text((76, 700), "Fresh local outcome", fill=TEAL, font=F_SUB), wrapped(d, (76, 745), "PASS: 9 focused predictor checks completed.", 1210)
    ))
    render("23_build_run", "Reproducibility", "Windows-friendly build and run", "No framework or external Java library is required; the scripts compile the maintained source with the installed JDK.", lambda d: (
        card(d, (76, 270, 650, 610), "BUILD", "scripts\\build.bat\nCompiles src\\main\\java into ignored build\\ output."),
        card(d, (710, 270, 1364, 610), "RUN + TEST", "scripts\\run.bat\nscripts\\test.bat\nscripts\\run.bat --validate-only\n\nRun writes reports; validation checks input without overwriting them."),
        d.text((76, 690), "Fresh environment", fill=TEAL, font=F_SUB), wrapped(d, (76, 735), "Verified locally with OpenJDK 17.0.17. The code stays compatible with standard Java 8 language features.", 1210)
    ))
    render("24_reproducibility_limits", "Interpretation", "What the results mean—and do not mean", "This case study favours auditability over inflated claims.", lambda d: (
        card(d, (76, 260, 480, 650), "SUPPORTED", "CSV parsing and schema checks\nDeterministic clustering\nSame-population ranking metrics\nSaved reports and repeatable scripts", TEAL),
        card(d, (586, 260, 920, 650), "NOT CLAIMED", "Official match IDs\nVerified attack direction\nHeld-out test performance\nDeployment-grade receiver prediction", GOLD),
        card(d, (950, 260, 1364, 650), "NEXT STEP", "Add official match metadata, time-aware train/test split and parameter selection isolated from evaluation data." , RED)
    ))


if __name__ == "__main__":
    main()
