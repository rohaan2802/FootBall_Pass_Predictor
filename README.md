<div align="center">

# Football Pass-Receiver Predictor

**A reproducible Java case study that ranks likely football pass receivers from spatial tracking snapshots.**

[![Java](https://img.shields.io/badge/Java-8%2B-0b6e4f?style=for-the-badge&logo=openjdk&logoColor=white)](https://github.com/rohaan2802/football_pass_predictor)
[![Data](https://img.shields.io/badge/Pass_rows-12%2C124-168b70?style=for-the-badge&logo=databricks&logoColor=white)](docs/DATASET.md)
[![Evaluation](https://img.shields.io/badge/Eligible_rows-12%2C123-205493?style=for-the-badge&logo=chartdotjs&logoColor=white)](reports/verified_metrics.csv)
[![Checks](https://img.shields.io/badge/Focused_checks-9-9b5d13?style=for-the-badge&logo=checkmarx&logoColor=white)](src/test/java/sports/PredictorTests.java)
[![Licence](https://img.shields.io/badge/Dataset_licence-GPL--3.0-7c3aed?style=for-the-badge&logo=gnu&logoColor=white)](data/LICENSE_AGREEMENT_GPL3.txt)
[![Source](https://img.shields.io/badge/Source-Java_classes-233d66?style=for-the-badge&logo=github&logoColor=white)](src/main/java/sports/MainPassPredictor.java)
[![Figures](https://img.shields.io/badge/Figures-24-235f82?style=for-the-badge&logo=googlephotos&logoColor=white)](#evidence-figures)
[![Reports](https://img.shields.io/badge/Reports-Reproducible-8b5420?style=for-the-badge&logo=files&logoColor=white)](reports/verified_run.txt)
[![Site](https://img.shields.io/badge/Site-Interactive-6146a3?style=for-the-badge&logo=githubpages&logoColor=white)](docs/index.html)

</div>

---

## Live Links

| What | Link |
|---|---|
| Repository | [https://github.com/rohaan2802/football_pass_predictor](https://github.com/rohaan2802/football_pass_predictor) |
| GitHub Pages | [https://rohaan2802.github.io/football_pass_predictor/](https://rohaan2802.github.io/football_pass_predictor/) |
| MLSA18 pass prediction challenge | [https://dtai.cs.kuleuven.be/events/MLSA18/challenge.php](https://dtai.cs.kuleuven.be/events/MLSA18/challenge.php) |

## Contents

1. [Overview](#overview)
2. [What the program solves](#what-the-program-solves)
3. [What's inside](#whats-inside)
4. [Dataset and licence](#dataset-and-licence)
5. [Method and design](#method-and-design)
6. [Verified local results](#verified-local-results)
7. [Run it locally](#run-it-locally)
8. [Demo and saved outputs](#demo-and-saved-outputs)
9. [Verification](#verification)
10. [Evidence figures](#evidence-figures)
11. [Limitations and next steps](#limitations-and-next-steps)
12. [Author](#author)

## Overview

This project studies one precise sports-analytics task: given a recorded football pass, its sender and the player positions in the same snapshot, rank the on-field teammates most likely to receive it. It is **not** a match-winner, score or player-value predictor.

The maintained implementation uses plain Java, a strict CSV loader, deterministic formation grouping, readable heuristic rules, saved evaluation artifacts and focused behaviour checks. It makes the data flow and the limits of the evidence inspectable without a large framework.

| Item | Verified detail |
|---|---|
| Language | Java 8+ language features; locally compiled with OpenJDK 17.0.17 |
| Entry point | `sports.MainPassPredictor` |
| Runtime input | `data/passes.csv` |
| Input size | 12,124 rows × 60 columns |
| Grouping | 14 deterministic **inferred** formation clusters |
| Measurement population | 12,123 rows with a known sender and at least one on-field teammate |
| Saved outputs | Metrics, group counts, error samples and a real ranking demo under `reports/` |

## What the program solves

For each event, the program validates the schema, builds immutable `Player` positions from the present x/y pairs, finds same-team candidates, calculates spatial context, ranks candidates, and records whether the actual receiver occurs in the Top-1, Top-2 or Top-3.

```text
CSV row → strict parser → on-pitch players → eligible teammates
        → spatial features → inferred formation group → ranked receiver list
        → Top-k evaluation → saved evidence
```

Cross-team recorded receivers remain in the denominator. A teammate-only ranker cannot recover them, so they correctly count as misses instead of vanishing from the measurement.

## What's inside

| Area | Location | Purpose |
|---|---|---|
| Maintained Java source | `src/main/java/sports/` | Strict parser, features, grouping, ranking and reports |
| Behaviour checks | `src/test/java/sports/PredictorTests.java` | Geometry, parser rejection, candidate filtering and grouping invariants |
| Dataset | `data/` | Runtime CSV, equivalent XLS review copy and included licence |
| Windows commands | `scripts/` | Build, run and test entry points |
| VS Code workspace | `football_pass_predictor.code-workspace` | Opens the maintained Java source and hides generated classes |
| Saved evidence | `reports/` | Current metrics, group sizes, error samples and demo ranking |
| Documentation | `docs/DATASET.md`, `docs/METHODS.md`, `docs/VERIFICATION.md`, `docs/ARCHIVE.md` | Data comparison, methods, check record and source-layout note |
| GitHub Pages site | `docs/index.html` | Responsive case study with 24-figure gallery |
| Figure generator | `tools/generate_figures.py` | Rebuilds figures and published report copies from project artifacts |

```text
football_pass_predictor/
├── data/                 # CSV, XLS review copy, included licence
├── docs/                 # Pages site, docs and visual assets
├── reports/              # Reproducible local-run outputs
├── scripts/              # build.bat, run.bat, test.bat
├── football_pass_predictor.code-workspace  # optional VS Code project file
├── src/main/java/sports/ # MainPassPredictor, Pass, Player
├── src/test/java/sports/ # focused checks
└── tools/                # evidence-figure generator
```

## Dataset and licence

`data/passes.csv` is the runtime input: 12,124 data rows and 60 columns. The fields are `time_start`, `time_end`, `sender_id`, `receiver_id`, `x_1`…`x_28`, and `y_1`…`y_28`. IDs are checked to remain in 1–28 and coordinates are in centimetres. An empty x/y pair means a player is absent from a snapshot; a half-complete pair is malformed input.

The XLS file was compared against the CSV by canonicalizing all 60 fields in all rows. It contains the same 12,124 records. Its worksheet exposes 256 columns because 196 are empty formatting columns. The CSV is the maintained runtime source; the XLS file is preserved for spreadsheet inspection. The included licence remains at [data/LICENSE_AGREEMENT_GPL3.txt](data/LICENSE_AGREEMENT_GPL3.txt). See [dataset notes](docs/DATASET.md) for the full comparison.

## Method and design

### Classes and responsibilities

| Class / method area | Responsibility |
|---|---|
| `Player` | Immutable `id`, `x`, `y` coordinate and distance helper |
| `Pass` | Event metadata, snapshot, candidate and opponent views |
| `loadCsv` / `parseCsvRow` | Header, width, numeric, range and coordinate-pair validation |
| `assignMatchIds` | Deterministic 14-centroid K-means over 56-value formation vectors |
| `partitionByMatch` / `verifyPartition` | Creates and checks a complete inferred-group partition |
| `rankCandidates` | Scores on-field teammates with documented rules |
| `evaluateAll` | Applies every strategy to the same eligible-row definition |
| `writeReports` | Saves metrics, groups, errors and demo ranking |

The grouping uses 28 x/y pairs; zeros remain in the 56-value snapshot for absent players. Centroids begin at evenly spaced rows and run a fixed 12 iterations, so the result is deterministic for a fixed file and implementation. It is a reproducible partitioning aid, **not proof of official match IDs**.

### Strategies

| Strategy | Scoring idea | Status |
|---|---|---|
| Uniform baseline | Expected hit probability of a uniform eligible-teammate selection | Reference |
| Nearest teammate | Lowest Euclidean sender distance | Heuristic |
| Nearest + pressure | Adds 900 cm when closest opponent is under 700 cm away | Heuristic |
| Pressure + passing lane | Adds 400 cm per opponent close to the open pass segment | Heuristic |
| Progression proxy | Rewards locally inferred x-axis progress | Exploratory |
| Crowding-aware | Penalizes nearby opponents inside 682 cm | Heuristic |
| Crowding + lane | Combines crowding and lane penalties | Heuristic |
| Sequence proxy | Mild prior-sender cost in time-ordered inferred groups | Exploratory |

Lower scores rank first. The progression and sequence rules are explicitly exploratory: the data does not independently verify attack direction or official match identity. Exact definitions are in [methods notes](docs/METHODS.md).

### Engineering decisions

| Decision | Why it matters in this implementation |
|---|---|
| Validate all 60 header fields and each data row | A shifted coordinate column fails immediately instead of silently changing player locations. |
| Reject non-finite coordinates and half-complete x/y pairs | Distance and lane calculations never receive undefined positions. |
| Keep intercepted and unavailable recorded receivers in the denominator | Every ranker, including the expected uniform baseline, measures the same candidate-selection task. |
| Check each pass identity in the inferred-group partition | A duplicate and a missing pass cannot cancel out in a simple row-count check. |
| Save errors and a visible Top-1 miss | The result can be inspected beyond an aggregate accuracy percentage. |

The code has no external Java runtime dependency. Its command line includes a validation-only mode for checking a new compatible CSV without clustering, evaluating, or overwriting reports.

## Verified local results

The table below comes from a fresh local execution on `data/passes.csv`. Every strategy uses the same **12,123** rows with a known sender and at least one on-field teammate. These are descriptive same-data measurements, not held-out deployment estimates.

| Strategy | Top-1 | Top-2 | Top-3 | Status |
|---|---:|---:|---:|---|
| Uniform baseline | 8.29% | 16.58% | 24.87% | Expected uniform selection; unrankable receivers count as misses |
| Nearest teammate | 27.45% | 46.56% | 58.05% | Heuristic |
| Nearest + pressure | 32.83% | 50.90% | 61.82% | Heuristic |
| Pressure + passing lane | 32.96% | 51.02% | 61.85% | Heuristic |
| Progression proxy | 33.18% | 51.69% | 62.34% | Exploratory |
| Crowding-aware | 32.91% | 50.89% | 61.73% | Heuristic |
| Crowding + lane | 32.90% | 50.94% | 61.68% | Heuristic |
| Sequence proxy | 32.80% | 51.02% | 61.78% | Exploratory |

The run reconciled all 12,124 rows across 14 inferred groups, found one sender with missing coordinates and one receiver with missing coordinates, and observed 2,077 cross-team recorded receivers. Review [verified metrics](reports/verified_metrics.csv), [group counts](reports/inferred_group_counts.csv), [error samples](reports/error_samples.csv), and [the run summary](reports/verified_run.txt).

The uniform baseline assigns zero hit probability when the recorded receiver is not an eligible on-field teammate. Its denominator is unchanged, matching the seven deterministic strategies. Earlier saved baseline rates overstated expected hits for intercepted and unavailable receivers.

## Run it locally

### Prerequisites

- A JDK. This checkout was verified with OpenJDK 17.0.17; source syntax remains Java 8+.
- Python 3 plus Pillow only for regenerating the evidence figures (`python -m pip install -r tools/requirements.txt`). Java build/run/test does not require Python.
- For optional automated site checks, install `tools/requirements-site.txt` and a Playwright Chromium browser (`python -m playwright install chromium`).

### Windows

```bat
scripts\build.bat
scripts\test.bat
scripts\run.bat
scripts\run.bat --validate-only
python tools\generate_figures.py
python tools\verify_site.py
```

### macOS / Linux

```bash
mkdir -p build
javac -encoding UTF-8 -d build $(find src/main/java -name '*.java')
java -cp build sports.MainPassPredictor
python3 tools/generate_figures.py
```

### Inputs and outputs

```text
java -cp build sports.MainPassPredictor [--data path/to/passes.csv] [--reports output-directory] [--no-reports]
java -cp build sports.MainPassPredictor --validate-only [--data path/to/passes.csv]
java -cp build sports.MainPassPredictor --help
```

`--data` selects a compatible CSV, `--reports` chooses an output folder, and `--no-reports` prints the full result without overwriting saved evidence. `--validate-only` checks the schema and every row, prints the row count, and writes no reports; `--help` prints the available options.

## Demo and saved outputs

The program selects a real complete pass from the input after evaluation. The verified run used inferred group 1: sender 26, recorded receiver 18. `Crowding + lane` ranked player 21 first, player 18 second and player 25 third. This is retained because it is transparent—not because it is a curated success.

| Output | Contents |
|---|---|
| [verified_metrics.csv](reports/verified_metrics.csv) | Strategy status, denominator, Top-k values and percentages |
| [inferred_group_counts.csv](reports/inferred_group_counts.csv) | 14 inferred group labels and row counts |
| [error_samples.csv](reports/error_samples.csv) | First five misses kept per non-baseline strategy |
| [demo_receiver_ranking.txt](reports/demo_receiver_ranking.txt) | Dataset example and its candidate ranking |
| [verified_run.txt](reports/verified_run.txt) | Compact human-readable result summary |

## Verification

Fresh local checks completed:

- `scripts/build.bat` compiled maintained source into ignored `build/` output.
- `scripts/test.bat` passed nine focused checks: distance/angle, malformed-row rejection, same-team filtering, opponent exclusion, deterministic complete partitioning, unrankable baseline misses, duplicate-group rejection, non-finite coordinate rejection, and full header validation.
- `scripts/run.bat` loaded the relocated CSV and regenerated reports end-to-end.
- CSV/XLS comparison confirmed matching canonical records across all 12,124 rows.
- All 24 full figures were checked at 1440 × 900 and all 24 previews at 960 × 600.

The Pages site includes keyboard-visible focus, light/dark control, mobile menu, active navigation, visible horizontal sliders for wide tables and code, a filled arrow-only Back to Top button, and gallery search, filters, zoom, previous/next, keyboard and swipe controls.

The [local verification record](docs/VERIFICATION.md) lists the commands, observed outcomes and input hashes. Its browser checks use the local `docs/index.html`; the public Pages URL is not claimed to be live-tested here.

## Evidence figures

Figure previews are left-aligned links to 1440 × 900 originals. The same files, captions and order appear in the webpage gallery.

### 01. Project overview
Input-to-output scope: receiver ranking, not match prediction.

[![01. Project overview](docs/assets/figures/previews/01_project_scope.png)](docs/assets/figures/full/01_project_scope.png)

### 02. MLSA18-style CSV schema
Verified 60-column event and coordinate contract.

[![02. MLSA18-style CSV schema](docs/assets/figures/previews/02_dataset_schema.png)](docs/assets/figures/full/02_dataset_schema.png)

### 03. Local data profile
CSV counts and missing-pair convention measured locally.

[![03. Local data profile](docs/assets/figures/previews/03_dataset_profile.png)](docs/assets/figures/full/03_dataset_profile.png)

### 04. CSV and XLS roles
Equivalent records; CSV runs the program and XLS supports inspection.

[![04. CSV and XLS roles](docs/assets/figures/previews/04_xls_csv_comparison.png)](docs/assets/figures/full/04_xls_csv_comparison.png)

### 05. Strict parser validation
Schema, width, ID, numeric and coordinate-pair checks.

[![05. Strict parser validation](docs/assets/figures/previews/05_parser_validation.png)](docs/assets/figures/full/05_parser_validation.png)

### 06. Representative tracking snapshot
First CSV snapshot plotted in pitch coordinates.

[![06. Representative tracking snapshot](docs/assets/figures/previews/06_tracking_snapshot.png)](docs/assets/figures/full/06_tracking_snapshot.png)

### 07. Eligible receiver filtering
Only on-field teammates become receiver candidates.

[![07. Eligible receiver filtering](docs/assets/figures/previews/07_candidate_filter.png)](docs/assets/figures/full/07_candidate_filter.png)

### 08. Distance geometry
Euclidean sender-to-candidate distance starts every ranking.

[![08. Distance geometry](docs/assets/figures/previews/08_distance_geometry.png)](docs/assets/figures/full/08_distance_geometry.png)

### 09. Pressure rule
A close opponent adds a documented pressure cost.

[![09. Pressure rule](docs/assets/figures/previews/09_pressure_rule.png)](docs/assets/figures/full/09_pressure_rule.png)

### 10. Passing-lane awareness
Opponents close to the open segment add lane costs.

[![10. Passing-lane awareness](docs/assets/figures/previews/10_passing_lane.png)](docs/assets/figures/full/10_passing_lane.png)

### 11. Progression proxy
Experimental orientation proxy is labelled, not promoted as fact.

[![11. Progression proxy](docs/assets/figures/previews/11_progression_proxy.png)](docs/assets/figures/full/11_progression_proxy.png)

### 12. Formation grouping workflow
Deterministic 56-value formation clustering into 14 groups.

[![12. Formation grouping workflow](docs/assets/figures/previews/12_grouping_workflow.png)](docs/assets/figures/full/12_grouping_workflow.png)

### 13. Inferred group counts
All inferred group sizes sum to the parsed-row total.

[![13. Inferred group counts](docs/assets/figures/previews/13_group_counts.png)](docs/assets/figures/full/13_group_counts.png)

### 14. Partition invariant
Every parsed row belongs to exactly one inferred group.

[![14. Partition invariant](docs/assets/figures/previews/14_partition_invariant.png)](docs/assets/figures/full/14_partition_invariant.png)

### 15. Expected uniform baseline
Unrankable recorded receivers contribute zero expected hits.

[![15. Expected uniform baseline](docs/assets/figures/previews/15_baseline_definition.png)](docs/assets/figures/full/15_baseline_definition.png)

### 16. Top-1 comparison
Top-1 rates on one common eligible-row denominator.

[![16. Top-1 comparison](docs/assets/figures/previews/16_top1_comparison.png)](docs/assets/figures/full/16_top1_comparison.png)

### 17. Top-2 comparison
Top-2 rates on the same eligible examples.

[![17. Top-2 comparison](docs/assets/figures/previews/17_top2_comparison.png)](docs/assets/figures/full/17_top2_comparison.png)

### 18. Top-3 comparison
Top-3 rates on the same eligible examples.

[![18. Top-3 comparison](docs/assets/figures/previews/18_top3_comparison.png)](docs/assets/figures/full/18_top3_comparison.png)

### 19. Eight strategy matrix
Heuristic and exploratory status is visible.

[![19. Eight strategy matrix](docs/assets/figures/previews/19_strategy_matrix.png)](docs/assets/figures/full/19_strategy_matrix.png)

### 20. Real demo ranking
A saved receiver ranking from the actual dataset.

[![20. Real demo ranking](docs/assets/figures/previews/20_demo_ranking.png)](docs/assets/figures/full/20_demo_ranking.png)

### 21. Saved error samples
Representative misses remain available for inspection.

[![21. Saved error samples](docs/assets/figures/previews/21_error_samples.png)](docs/assets/figures/full/21_error_samples.png)

### 22. Focused test checks
Nine behaviour-oriented checks verified locally.

[![22. Focused test checks](docs/assets/figures/previews/22_test_checks.png)](docs/assets/figures/full/22_test_checks.png)

### 23. Build and run workflow
Windows scripts compile, test and reproduce reports.

[![23. Build and run workflow](docs/assets/figures/previews/23_build_run.png)](docs/assets/figures/full/23_build_run.png)

### 24. Reproducibility boundaries
Supported conclusions and important limitations.

[![24. Reproducibility boundaries](docs/assets/figures/previews/24_reproducibility_limits.png)](docs/assets/figures/full/24_reproducibility_limits.png)

## Limitations and next steps

- The 14 groups are deterministic formation clusters, not verified official match IDs.
- The data does not independently label attacking direction; progression remains exploratory.
- The heuristic constants were not selected under a separate validation protocol.
- Evaluation uses the same data that informed the strategies; it is not a held-out estimate.
- Snapshots do not expose intended target, ball trajectory, play state or tactical instruction.

A defensible next experiment would add verified match metadata, a time-aware train/validation/test split, parameters selected only on validation data, and comparison with a clearly specified statistical or learned baseline.

## Author

**M. Rohaan** · GitHub: [@rohaan2802](https://github.com/rohaan2802)

The project is presented as a compact, reproducible Java and sports-analytics case study: source, data handling, figures, reports and reviewer-facing documentation are kept together in the repository.
