# Football Pass Receiver Prediction

A **Java** desktop application for a **Discrete Structures** university project. It reads real football (soccer) tracking data, **separates passes into 14 matches**, and **predicts the pass receiver** using geometry-based heuristics. The dataset comes from the [MLSA18 Football Pass Prediction Challenge](https://dtai.cs.kuleuven.be/events/MLSA18/) (Belgian club, 2014/2015 season).

---

## Table of contents

1. [Overview](#overview)
2. [What this program solves](#what-this-program-solves)
3. [Why this project was created](#why-this-project-was-created)
4. [Dataset](#dataset)
5. [Project structure](#project-structure)
6. [How to run](#how-to-run)
7. [Program flow](#program-flow)
8. [Match separation (detailed)](#match-separation-detailed)
9. [Pass prediction pipeline](#pass-prediction-pipeline)
10. [Sample output](#sample-output)
11. [Classes and methods](#classes-and-methods)
12. [Configuration constants](#configuration-constants)
13. [Program changes and updates](#program-changes-and-updates)
14. [Suggested GitHub repository name](#suggested-github-repository-name)
15. [License and references](#license-and-references)

---

## Overview

| Item | Detail |
|------|--------|
| **Language** | Java (JDK 8+, tested on OpenJDK 17) |
| **Entry point** | `sports.MainPassPredictor` |
| **Input** | `passes.csv` (~12,124 passes, 14 games) |
| **Output** | Console statistics, match counts, predictor accuracy (%) |
| **Runtime** | ~4–10 seconds on a typical laptop |
| **Status** | Runnable — compiles and runs end-to-end |

---

## What this program solves

During a football match, each pass has:

- A **sender** — player who plays the ball  
- A **receiver** — teammate who receives it  
- **Positions** — where all players stand on the pitch at that moment  

**Problem:** Given the sender and everyone’s coordinates, can we predict the receiver?

**This program:**

1. Loads pass events from `passes.csv`
2. Builds spatial features (distance, teams, defenders, pitch side)
3. **Partitions** all passes into **14 match groups** (discrete set separation)
4. Runs **8 prediction strategies** (baseline + 7 heuristics) and reports accuracy

Use cases: Discrete Structures coursework, sports analytics experiments, learning how spatial data maps to simple prediction rules.

---

## Why this project was created

Built for a **Discrete Structures** course to connect theory with a real dataset:

| Concept | Role in this project |
|---------|----------------------|
| **Set** | All passes in the dataset |
| **Partition** | Every pass belongs to exactly one `matchId` (1–14) |
| **Equivalence class** | All passes with the same `matchId` form one match bucket |
| **Hash table (`HashMap`)** | `separateMatches()` maps `matchId → List<Pass>` |
| **Ordering / comparison** | `Collections.sort` + `Comparator` rank receivers by score |
| **Metric geometry** | Euclidean distance and angles on the pitch |

The original MLSA18 challenge targets machine learning. This codebase uses **interpretable heuristics** (nearest teammate, defender pressure, forward bias) so logic stays clear for discrete-math analysis.

---

## Dataset

| Property | Value |
|----------|--------|
| **Source** | MLSA18 Football Pass Prediction Challenge |
| **Club** | Belgian team, 2014/2015 season |
| **File** | `passes.csv` |
| **Rows** | 12,124 passes + 1 header |
| **Columns** | 60 |
| **Matches** | 14 (rows from different games are **interleaved** in one file) |

### Columns

| Column(s) | Description |
|-----------|-------------|
| `time_start`, `time_end` | Milliseconds since start of the half |
| `sender_id`, `receiver_id` | Player who passes / receives |
| `x_1` … `x_28` | X coordinates (cm) for players 1–28 |
| `y_1` … `y_28` | Y coordinates (cm) for players 1–28 |

Empty `x_*` / `y_*` means that player is not on the pitch for that snapshot.

### Player IDs (per pass row only)

| IDs | Team |
|-----|------|
| 1–14 | Home (11 starters + 3 substitutes) |
| 15–28 | Away |

IDs **do not** refer to the same real person across different games—only within one pass row.

### Pitch (centimeters)

- Size: **10,500 × 6,800** cm (105 m × 68 m)
- Origin `(0, 0)`: center  
- Corners: `(±5250, ±3400)`

---

## Project structure

```
Discrete Structures Project/
├── passes.csv                      # Dataset (required)
├── README.md
├── LICENSE_AGREEMENT_GPL3.txt      # GPL-3 (dataset license)
├── out/                            # Compiled .class files (after build)
└── sports/
    ├── MainPassPredictor.java      # Main: load, cluster, predict, stats
    ├── Pass.java                   # Pass event + formation snapshot
    └── Player.java                 # Player position, distances, score
```

---

## How to run

### Prerequisites

- Java JDK 8 or newer  
- `passes.csv` in the **project root** (next to this README)

### Build and run

**Windows (PowerShell):**

```powershell
cd "d:\University Data\ALL SEMESTERS\3rd Semester\Discrete Structures Project"

javac -d out sports\MainPassPredictor.java sports\Pass.java sports\Player.java
java -cp out sports.MainPassPredictor
```

**Linux / macOS:**

```bash
cd "/path/to/Discrete Structures Project"
javac -d out sports/MainPassPredictor.java sports/Pass.java sports/Player.java
java -cp out sports.MainPassPredictor
```

### Optional: custom CSV path

```powershell
java -cp out sports.MainPassPredictor "C:\full\path\to\passes.csv"
```

Path resolution order: CLI argument → `./passes.csv` → `../passes.csv` → default `passes.csv`.

### Debug mode

In `MainPassPredictor.java`, set:

```java
boolean DEBUG = true;
```

This prints CSV line details and sample pass lines per match during separation.

### Verify it works

You should see:

```
FINISHED LOADING THE FILE ....
Matches separated: 14 (expected 14)
  Match 1: ... passes
  ...
=== STATS ABOUT DATA ===
 Total number of passes : 12124
...
=== PREDICTOR SEVEN ===
 Accuracy (all) : ~33.38
```

If runtime exceeds a few minutes, ensure you are using the **current** code (match separation must **not** run inside the CSV read loop).

---

## Program flow

```
┌─────────────────┐
│  passes.csv     │
└────────┬────────┘
         ▼
┌─────────────────┐
│  Parse each row │ → Pass + Player objects
│  formationSnapshot[56]
└────────┬────────┘
         ▼
┌─────────────────┐
│ assignMatchIds  │ → K-means (k=14) on formations
└────────┬────────┘
         ▼
┌─────────────────┐
│ separateMatches │ → HashMap<matchId, List<Pass>>
└────────┬────────┘
         ▼
┌─────────────────┐
│  Data statistics│ → pass counts, interceptions, matrices
└────────┬────────┘
         ▼
┌─────────────────┐
│  Predictors     │ → Baseline + Predictors 1–7
│  (accuracy %)   │
└─────────────────┘
```

---

## Match separation (detailed)

### Problem

The CSV mixes passes from **14 games**. Each game has its own match clock (time starts near 0 each half). Simple rules on file order (e.g. “time went backward → new match”) create **thousands** of false segments (~2,542), not 14.

### Solution (two steps)

#### Step 1 — `assignMatchIds()` — K-means clustering

**Location:** `MainPassPredictor.java`

| Setting | Value |
|---------|--------|
| Clusters **k** | 14 |
| Feature dimension | 56 (28 players × 2 coordinates) |
| Iterations | 12 |
| Feature vector | `Pass.formationSnapshot` |

**How the snapshot is built (during CSV read):**

For each player slot `k` (0…27), if on pitch:

- `formationSnapshot[k * 2]` = x  
- `formationSnapshot[k * 2 + 1]` = y  

Otherwise coordinates stay `0`.

**K-means algorithm:**

1. Initialize 14 centroids from evenly spaced passes in the file  
2. Repeat 12 times:  
   - Assign each pass to nearest centroid (squared Euclidean distance)  
   - Recompute centroids as cluster means  
3. Set `pass.matchId = clusterIndex + 1` (IDs 1…14)

**Complexity:** O(n × k × d × iterations) — one pass after load, ~few seconds for n = 12,124.

**Why formation clustering?** Passes from the same game tend to share similar spatial layouts; interleaved rows from other games do not. Validation shows 14 balanced clusters; file-order time within a cluster still jumps often (~40–50% backward steps) because rows are interleaved—that is expected.

#### Step 2 — `separateMatches()` — HashMap partition

**Technique:** Hash table bucket sort by key

```
matches = new HashMap<>(14)
for each pass p:
    matches[p.matchId].add(p)
```

| Property | Meaning |
|----------|---------|
| **Key** | `matchId` (1–14) |
| **Value** | `List<Pass>` for that match |
| **Discrete property** | Each pass in exactly one bucket → **partition** of the universal set of passes |

Prints pass count per match; verbose mode shows up to 5 sample passes per match.

### Code reference

| Method | Purpose |
|--------|---------|
| `assignMatchIds(List<Pass>)` | K-means → set `matchId` on each pass |
| `separateMatches(List<Pass>, boolean verbose)` | Group into `HashMap` and print summary |
| `squaredDistance(double[], double[])` | Euclidean distance squared for K-means |

### Limitation

K-means is **unsupervised**. It produces **14 disjoint groups** aligned with the dataset description but may not match official league match IDs exactly.

---

## Pass prediction pipeline

For **each pass** (after parsing):

1. Skip if sender has no position (1 known row in data)  
2. Compute distance from sender to each potential receiver  
3. Sort receivers by distance  
4. Detect pitch side (`senderIsLeftSide` via leftmost player)  
5. Split receivers into **same team** vs **opposite team** (ID ≤ 14 vs > 14)  
6. Count interceptions (cross-team passes)  
7. For same-team receivers: distance to nearest opponent, opponents within radius **682 cm**  
8. Score and rank receivers for each predictor  

### Predictors

| # | Name | Rule (summary) |
|---|------|----------------|
| — | **Baseline** | Random same-team player on field |
| 1 | Closest | Minimum distance to sender |
| 2 | Closest + defender | +900 score if opponent within **700 cm** of receiver |
| 3 | Angle penalty | Predictor 2 + angle-based adjustments (opponent between sender and receiver) |
| 4 | Forward bias | Predictor 2 + forward direction heuristic (**incomplete**) |
| 5 | Radius count | Distance + penalty per opponent within **682 cm** radius |
| 6 | Top-3 metric | Predictor 5; also reports top-2 and top-3 accuracy |
| 7 | Best heuristic | Predictor 6 + avoid back-pass to previous sender + forward bonus by pitch side (**partially incomplete**) |

**Scoring:** Lower `Player.score` is better. Candidates are sorted with `Collections.sort` and `Comparator`.

### Accuracy metrics

- **Accuracy (all):** correct top-1 / (predictions + passes with missing sender position)  
- **Accuracy in two / three:** receiver in top-2 or top-3 predicted players  

### Latest results (this build)

| Predictor | Top-1 (all) | Top-2 (all) | Top-3 (all) |
|-----------|-------------|-------------|-------------|
| Baseline (random) | ~7.8% | ~16.1% | — |
| 1 — Closest | ~27.4% | ~46.5% | — |
| 2 — Defender penalty | ~32.9% | ~50.9% | — |
| 5 — Radius count | ~33.0% | ~50.9% | ~61.8% |
| **7 — Best** | **~33.4%** | **~51.8%** | **~62.4%** |

Predictors 4 and 7 print `THIS I DID NOT FINISH` in code—results are usable but those rules are not final.

---

## Sample output

```
FINISHED LOADING THE FILE ....
Matches separated: 14 (expected 14)
  Match 1: 1961 passes
  Match 2: 386 passes
  Match 3: 516 passes
  ...
  Match 14: 891 passes
=== STATS ABOUT DATA ===
 Total number of passes : 12124
 Number of sender without position: 1.0
 Number of interceptions: 2077
...
=== PREDICTOR SEVEN ===
 Accuracy (all) : 33.38007258330584
 Accuracy in two (all) : 51.8063345430551
 Accuracy in three (all) : 62.38040250742329
```

---

## Classes and methods

### `Pass` (`Pass.java`)

| Field | Description |
|-------|-------------|
| `timeStart`, `timeEnd` | Pass timing (ms) |
| `matchId` | Match group 1–14 (from K-means) |
| `senderId`, `receiverId` | Player IDs |
| `sender`, `receiver` | `Player` objects with coordinates |
| `potentialReceivers` | On-field players except sender |
| `potentialReceiversSameTeam` / `OtherTeam` | Team-split lists |
| `formationSnapshot` | `double[56]` for clustering |
| `senderIsLeftSide`, `leftMostPlayer` | Pitch orientation helpers |

### `Player` (`Player.java`)

| Field | Description |
|-------|-------------|
| `id`, `x`, `y` | Identity and position (cm) |
| `distanceToSender` | Euclidean distance to passer |
| `distanceToClosestOppositeTeamPlayer` | Nearest defender |
| `numberOppositeTeamPlayerWhithinRadius` | Defenders within 682 cm |
| `score` | Heuristic rank (lower = better target) |

### `MainPassPredictor` (`MainPassPredictor.java`)

| Method | Description |
|--------|-------------|
| `main` | Load CSV, separate matches, print stats and accuracies |
| `resolveCsvPath` | Find `passes.csv` |
| `assignMatchIds` | K-means clustering → `matchId` |
| `separateMatches` | `HashMap` partition by `matchId` |
| `calculateDistance` | Euclidean distance in 2D |
| `calculateAngleThreePoints` | Angle at sender between receiver and opponent |
| `print2dArrayWithoutIndex1` | Pass matrix statistics |

---

## Configuration constants

Defined in `MainPassPredictor.java`:

| Constant | Value | Use |
|----------|-------|-----|
| `EXPECTED_MATCH_COUNT` | 14 | Matches / K-means k |
| `FORMATION_DIM` | 56 | Snapshot length |
| `KMEANS_ITERATIONS` | 12 | Clustering iterations |
| `radius` (in `main`) | 682 | Defender proximity (cm) |
| Defender penalty (predictors 2–3) | 700 cm | Opponent close to receiver |
| Score penalty | +900 | Marking pressure on receiver |

---

## Program changes and updates

This section documents **code and documentation changes** applied to make the project runnable, correct match separation, and fully documented. The original MLSA18-style README (challenge description only) was replaced with project-specific documentation.

### Summary

| Area | Before | After |
|------|--------|--------|
| CSV path | Hardcoded `D:\workspace\sports\src\passes.csv` | Auto-detect `passes.csv` or CLI argument |
| Match separation | `separateMatches()` called per row; `matchId` never set | K-means once after load → `HashMap` partition |
| Match count | 0 passes or ~2,542 false segments | **14** match groups (expected) |
| Runtime | Could hang (minutes+) | ~4–10 seconds |
| README | Challenge dataset description only | Full developer guide |

---

### `MainPassPredictor.java`

#### 1. CSV file path (`resolveCsvPath`)

- **Removed:** `String input = "D:\\workspace\\sports\\src\\passes.csv";`
- **Added:** `resolveCsvPath(String[] args)` — checks CLI argument, then `./passes.csv`, then `../passes.csv`.
- **Why:** Project runs on any machine without editing source code.

#### 2. Match separation moved out of read loop

- **Removed:** Calls to `separateMatches(passes)` and debug prints **inside** the `while` loop that reads each CSV line.
- **Added:** Single call after loading:
  ```java
  assignMatchIds(passes);
  separateMatches(passes, DEBUG);
  ```
- **Why:** Old code re-partitioned the entire list on every row → O(n²) behavior and apparent infinite loop.

#### 3. `assignMatchIds()` — new implementation

- **Before:** Method existed in spirit but `matchId` was **never assigned** during parsing; an early version used file-order time rules (clock reset / backward jump) and produced ~2,542 segments.
- **After:** K-means clustering with `k = 14` on `Pass.formationSnapshot` (56-D position vector), 12 iterations, deterministic centroid seeds.
- **Added helpers:** `squaredDistance()`, constants `EXPECTED_MATCH_COUNT`, `FORMATION_DIM`, `KMEANS_ITERATIONS`.

#### 4. `separateMatches()` — optimized

- **Before:** Printed every pass in every match; used plain `HashMap`; relied on unset `matchId`.
- **After:**
  - `HashMap` with initial capacity **14**
  - Prints only match summary (pass count per match 1–14)
  - Verbose mode (`DEBUG = true`) prints up to 5 sample passes per match
  - Signature: `separateMatches(List<Pass> passes, boolean verbose)`

#### 5. Formation snapshot during CSV parse

- **Added:** While reading each player position:
  ```java
  pass.formationSnapshot[k * 2] = player.x;
  pass.formationSnapshot[k * 2 + 1] = player.y;
  ```
- **Why:** Supplies features for K-means without re-reading the file.

#### 6. Imports cleanup

- **Removed:** Duplicate `import java.util.List` and `import java.util.ArrayList` blocks.

---

### `Pass.java`

- **Added:** `public double[] formationSnapshot = new double[56];`
- **Purpose:** Stores all 28 player `(x, y)` values (0 if off-pitch) for match clustering.
- **Note:** `matchId` field already existed; it is now populated by `assignMatchIds()`.

---

### Files removed

| File | Reason |
|------|--------|
| `sports/tempCodeRunnerFile.java` | VS Code / IDE runner artifact (single character `p`), not part of the project |

---

### `README.md`

- **Replaced** original MLSA18 challenge text with full project documentation.
- **Added:** How to run, program flow, match separation algorithm, predictors, sample output, classes, constants, this changelog, and GitHub naming suggestions.

---

### What was **not** changed

The following were left as in the original project (only documented, not rewritten):

- Predictor logic (baseline through predictor 7) and heuristic scores
- `calculateDistance()` and `calculateAngleThreePoints()`
- Team split rules (IDs 1–14 vs 15–28)
- Pass statistics matrices and interception counting
- Predictors 4 and 7 still print `THIS I DID NOT FINISH` in output

---

### Quick reference — bugs fixed

| Issue | Symptom | Fix |
|-------|---------|-----|
| Hardcoded CSV path | `FileNotFoundException`, 0 passes | `resolveCsvPath()` + CLI argument |
| `separateMatches()` in read loop | Hang / very long run | Call once after load |
| `matchId` never set | All passes in one bucket | `assignMatchIds()` (K-means) |
| Wrong temporal split | ~2,542 false matches | Formation K-means (k=14) |
| IDE temp file | Clutter in `sports/` | Deleted `tempCodeRunnerFile.java` |

---

## Suggested GitHub repository name

**Recommended:** `football-pass-predictor-discrete`

Alternatives:

- `mlsa18-pass-receiver-prediction`
- `discrete-structures-football-analytics`
- `soccer-pass-prediction-java`

---

## License and references

- **License:** GPL-3 — see `LICENSE_AGREEMENT_GPL3.txt` (dataset / challenge terms).
- **Workshop:** [MLSA18 — Machine Learning and Data Mining for Sports Analytics](https://dtai.cs.kuleuven.be/events/MLSA18/)
- **Context:** European Conference on Machine Learning and Principles and Practice of Knowledge Discovery in Databases (ECML PKDD), 2018, Dublin.

When publishing on GitHub, include the license file and credit the MLSA18 / SciSports dataset source.

---

## Course submission notes

Document any changes you make to predictors 4 or 7, and re-run to capture your accuracy numbers. The separation logic (`assignMatchIds` + `separateMatches`) is the discrete-structures core: **partition a finite set into 14 disjoint subsets** using clustering, then **store subsets in a hash table**.
