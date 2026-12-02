# Local verification record

This record separates checks performed on the local checkout from claims about a published site or future model performance. The commands below run from the repository root on Windows.

## Source and input

- Git checkout: `main`, with the existing `origin` history preserved.
- Runtime source: `src/main/java/sports/`; focused checks: `src/test/java/sports/`.
- Runtime dataset: `data/passes.csv`, 12,124 records and 60 columns. The XLS review copy contains the same 12,124 canonical records. [Dataset notes](DATASET.md) explain the comparison.
- SHA-256 of `data/passes.csv`: `f1a7bfc5d8c20ae6fb2ea7da33003bad2d1d759a917dff992fc4f24bc1364f88`.
- SHA-256 of `data/passes_in_EXCEL_FORMAT.xls`: `a6d5d502d44d39091768bfed66639fcf1ba6184a53c37506aacdf93bfa1f4474`.

## Commands and observed outcomes

| Check | Command | Observed result |
|---|---|---|
| Java build | `scripts\build.bat` | Compiled the maintained source with OpenJDK 17.0.17. |
| Behaviour checks | `scripts\test.bat` | `PASS: 9 focused predictor checks completed.` |
| End-to-end run | `scripts\run.bat` | Loaded 12,124 rows, assigned all rows to 14 inferred formation groups and evaluated 12,123 eligible rows. |
| Input-only validation | `scripts\run.bat --validate-only` | Checked all 12,124 rows and 60 columns; exited before writing reports. |
| Figures | `python tools\generate_figures.py` | Produced 24 distinct full figures at 1440 × 900 and 24 previews at 960 × 600. |
| Site and figure checks | `python tools\verify_site.py` | Checked local links, figure/README parity, dimensions, full card images, fit/zoom behaviour and browser controls across desktop, tablet and mobile viewports in light and dark themes. |

The saved metrics are in [`../reports/verified_metrics.csv`](../reports/verified_metrics.csv). The same run saved group counts, selected errors, a real receiver ranking and a concise run summary in `reports/`. The site has copies of those text and CSV reports in `docs/assets/reports/` so they remain available when `docs/` is the Pages root.

## Interpretation boundary

The Top-k figures are descriptive same-data measurements. The 14 groups are inferred from formation vectors and are not verified match IDs. The current checks do not establish accuracy on unseen matches, a live deployment, or the availability of the GitHub Pages URL. See [method definitions](METHODS.md) for strategy details and the [README](../README.md) for the complete results table and limitations.
