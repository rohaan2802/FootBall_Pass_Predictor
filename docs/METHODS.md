# Methods and measurement notes

## Pipeline

```text
CSV row → strict parser → on-pitch players → same-team candidates
        → distance / pressure / crowding / lane features
        → deterministic formation groups → ranked candidates → Top-k report
```

`MainPassPredictor` uses no external Java packages. `Pass` holds one event and its tracking snapshot; `Player` is an immutable coordinate value. `MainPassPredictor` owns loading, grouping, scoring, measurement, saved reports and the command-line entry point.

## Inferred groups

The program uses a 56-value formation vector: 28 x/y pairs with zero retained for an absent player. It initializes 14 K-means centroids at evenly spaced rows and runs 12 fixed assignment/recompute iterations. There is no random initialization, so the output is reproducible for a fixed CSV and implementation. After assignment, `verifyPartition` checks that 14 group keys account for every parsed row exactly once.

This is a bookkeeping and exploratory grouping device. It is not evidence that a group equals an official match, half or competition fixture.

## Strategies

| Strategy | Rule | Status |
|---|---|---|
| Uniform baseline | Expected hit rate of uniformly choosing from on-field teammates | Reference |
| Nearest teammate | Lowest sender-to-candidate distance | Heuristic |
| Nearest + pressure | Adds 900 cm when closest opponent is within 700 cm | Heuristic |
| Pressure + passing lane | Adds 400 cm per opponent close to the open pass segment | Heuristic |
| Progression proxy | Rewards x-axis progress using a local left-edge orientation proxy | Exploratory |
| Crowding-aware | Penalizes candidates with nearby opponents inside 682 cm | Heuristic |
| Crowding + lane | Combines crowding and line-blocker costs | Heuristic |
| Sequence proxy | Applies a mild immediate-prior-sender penalty within an inferred group ordered by time | Exploratory |

Lower scores rank first. The two exploratory rules remain in the report for transparency, but are not presented as validated tactical features.

## Evaluation protocol

Every strategy uses the same 12,123 rows with a known sender and at least one on-field teammate. The recorded receiver does not have to be a candidate: cross-team recorded receivers remain in the denominator and cannot be recovered by a teammate-only ranker. Top-1, Top-2 and Top-3 are the percentage of those rows in which the recorded receiver occupies the relevant rank range. The baseline is an expected value rather than a shuffled result, so repeated runs remain stable. It contributes `min(k, candidate_count) / candidate_count` only when the recorded receiver is an eligible on-field teammate; intercepted or unavailable receivers contribute zero while remaining in the denominator.

These numbers are descriptive measurements on the same dataset used to define the rules. They are not held-out estimates and must not be read as deployment performance.
