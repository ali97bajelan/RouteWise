# Tehran metro community snapshot

The Android app bundles the unmodified normalized files `stations.json`, `lines.json`, `graph.json`, and `meta.json` from the `tehran` city folder in [Metto Data](https://github.com/aliinreallife/metto-data), pinned to commit `89c3d8126a94a4e3e453314fbe5c9abfc87cca52`. The source metadata reports dataset version `2026.10.22`, generated at `2026-09-11T14:35:21.093Z`, with 151 stations, 7 lines, 9 route records, 163 segments, and 2 explicit transfer records. The upstream commit recorded in that metadata is `bcf474e17f29a53684bd02229e73bcaa06c4f37d` in [Tehran Metro Data](https://github.com/mostafa-kheibary/tehran-metro-data).

Metto Data licenses the normalized city data under [Open Database License 1.0 (ODbL)](https://opendatacommons.org/licenses/odbl/1-0/). Its recommended attribution is:

> Contains information from Tehran Metro Data (https://github.com/mostafa-kheibary/tehran-metro-data), available under ODbL.

The app links to Metto Data's [data license notice](https://github.com/aliinreallife/metto-data/blob/89c3d8126a94a4e3e453314fbe5c9abfc87cca52/DATA_LICENSE.md). The four machine-readable source files remain in `app/src/main/assets/metro/tehran/`. If these files are changed, update the pinned commit, this provenance record, and the in-app source link together. Review ODbL attribution, share-alike, and database-offer obligations before distributing a modified database.

## App interpretation

RouteWise uses route stop order and only builds ride links when the source marks both stops and their segment operational. This is an interpretation of a community snapshot; those statuses are not independently verified against the operator. Line-change edges are inferred when separate route records reuse the same station ID. Transfer duration is unknown, even where the source includes an estimate. The planner displays station sequences and counts, proxy metro effort, and best-effort walking estimates. Separately supplied Line 6 and 7 timetables can provide scheduled times for eligible uninterrupted rides; they are not live service or operator verification.

The separately bundled OpenStreetMap station and entrance directory is a different dataset. A unique name or alias match with an entrance within 200 m of a routable snapshot station associates directory entrances with that station; a supplied entrance is also used for Bustan-e Laleh. These entrances support best-effort walking estimates, not metro topology. This matching rule does not independently establish station identity, current access, or a walkable connection.
