# Dataset notes

## Files and roles

| File | Role | Verified local detail |
|---|---|---|
| `data/passes.csv` | Runtime input for the Java program | 12,124 data rows, 60 columns, 4,141,234 bytes |
| `data/passes_in_EXCEL_FORMAT.xls` | Spreadsheet-friendly representation | 12,124 canonical records, 5,110,784 bytes; 60 populated data columns plus 196 empty formatted columns |
| `data/LICENSE_AGREEMENT_GPL3.txt` | Dataset licence text shipped with this project | Kept beside both dataset representations |

The XLS and CSV files were compared by normalizing their first 60 fields into canonical numeric/text values and comparing the complete row multisets. They contain the same 12,124 records. The CSV is the maintained runtime source because the Java parser reads its explicit 60-column layout; the XLS remains useful for manual review and is not a separate evaluation set.

## Schema

The CSV header is:

```text
time_start,time_end,sender_id,receiver_id,x_1 … x_28,y_1 … y_28
```

`time_start` and `time_end` are numeric event times. Player IDs range from 1 to 28. The 28 x-coordinate fields are followed by the matching 28 y-coordinate fields; values are measured in centimetres. An empty x/y pair indicates a player who is not present in that tracking snapshot. The maintained loader rejects an incomplete pair so a partially located player cannot silently enter a ranking.

## Important assumptions

- IDs 1–14 and 15–28 are treated as two sides within one row. They are not interpreted as persistent real-player identities across the whole file.
- A recorded receiver on the opposing side is retained as a cross-team event. Because the predictor ranks only eligible teammates, it correctly counts as a miss in this receiver-ranking task.
- The project deterministically infers 14 formation-based groups for analysis. These are not asserted to be official match IDs.

## Provenance

The [official MLSA18 pass prediction challenge](https://dtai.cs.kuleuven.be/events/MLSA18/challenge.php) describes the receiver-prediction task and links its instructions and dataset. The local data files and their included licence are the authoritative project artifacts for this implementation.
