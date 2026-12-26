# Tehran metro community snapshot

The Android app bundles the unmodified normalized files `stations.json`, `lines.json`, `graph.json`, and `meta.json` from the `tehran` city folder in [Metto Data](https://github.com/aliinreallife/metto-data), pinned to commit `89c3d8126a94a4e3e453314fbe5c9abfc87cca52`. The source metadata reports dataset version `2026.10.22`, generated at `2026-09-11T14:35:21.093Z`, with 151 stations, 7 lines, 9 route records, 163 segments, and 2 explicit transfer records. The upstream commit recorded in that metadata is `bcf474e17f29a53684bd02229e73bcaa06c4f37d` in [Tehran Metro Data](https://github.com/mostafa-kheibary/tehran-metro-data).

Metto Data licenses the normalized city data under [Open Database License 1.0 (ODbL)](https://opendatacommons.org/licenses/odbl/1-0/). Its recommended attribution is:

> Contains information from Tehran Metro Data (https://github.com/mostafa-kheibary/tehran-metro-data), available under ODbL.

The app links to Metto Data's [data license notice](https://github.com/aliinreallife/metto-data/blob/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/DATA_LICENSE.md). The four machine-readable source files remain in `app/src/main/assets/metro/tehran/`. If these files are changed, update the pinned commit, this provenance record, and the in-app source link together. Review ODbL attribution, share-alike, and database-offer obligations before distributing a modified database.

## App interpretation

RouteWise uses route stop order and only builds ride links when the source marks both stops and their segment operational. This is an interpretation of a community snapshot; those statuses are not independently verified against the operator. Line-change edges are inferred when separate route records reuse the same station ID. Transfer duration is unknown, even where the source includes an estimate. The planner displays station sequences and counts only; it does not claim live service, opening status, departure times, walking access, or journey duration.

The separately bundled OpenStreetMap station and entrance directory is a different dataset. Its candidates have not been reconciled with these station IDs and are not used to calculate metro routes.
