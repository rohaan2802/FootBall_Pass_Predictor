# Source layout note

The repository originally stored Java source beside tracked `.class` files in `sports/` and `out/`. The maintained implementation now lives in `src/main/java/sports/`, with focused checks in `src/test/java/sports/` and Windows entry points in `scripts/`.

The original source and compiled artifacts remain available in the repository's Git history. They are not duplicated in the working tree, avoiding two competing versions of the predictor. The CSV and XLS dataset representations are kept under `data/`; `docs/DATASET.md` records their relationship and licence.
