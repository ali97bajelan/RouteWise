# Metro dataset staging contract

The Kotlin version 1 model in `app/src/main/java/com/example/routewise/data/MetroDataset.kt` and [JSON Schema](data/metro-dataset-v1.schema.json) define a staging contract for future dataset ingestion. No operational Tehran data is included, and the fixture demonstration does not consume this model. An in-memory Android JSON decoder validates the staging model; a generator, bounded file reader, Room import and upgrade procedure are not implemented.

Metadata records the schema version, a dataset version and generation instant. Source records retain an identifier, URL, licence description and extraction instant; every data record references at least one source. These fields record claims about provenance and do not establish permission or accuracy. Review original source terms and ODbL obligations before distribution.

Stations have WGS84 latitude and longitude, Persian and optional English names, optional historical or alternative name aliases, and an explicit operational status. Aliases inherit the station's source references; retain sources supporting each alias before use. Station search matches current Persian and English names and aliases, including common Persian/Arabic character and spacing variants. Entrances refer to physical stations and use an explicit accessibility status. Lines have optional colors; directed patterns provide optional direction labels and ordered station IDs. Ride records connect consecutive stops on a pattern; transfers refer to directed pattern/station states. Ride and transfer durations are nullable, with present values labeled sourced, estimated or synthetic; estimates require a written assumption and all values retain source references.

Service timing may specify a local window, days of week, inclusive validity dates and a headway. Missing values mean unknown, not unrestricted service. Window times use Asia/Tehran; a window ending before it starts crosses midnight, and equal endpoints are rejected as ambiguous. A headway is positive seconds, not a claim about exact departures. Operational status and accessibility marked unknown must not be treated as affirmative.

The UTF-8 JSON format uses Kotlin property names and uppercase enum names. Every field is required, including nullable fields, except station `aliases`: omitted means an empty list; use explicit `null` for unknown nullable values. Older v1 decoders reject documents containing `aliases`, so upgrade consumers before sending the extended format. Timestamps use RFC 3339 with an offset of at most ±18:00 and up to nine fractional digits; dates use `YYYY-MM-DD`, and local window times use `HH:mm` or `HH:mm:ss` with optional fractional seconds. A crossing-midnight window belongs to its starting service day. The schema rejects unrecognized fields; increment the schema version for incompatible changes.

To validate a staging file using Python 3:

```sh
python3 -m pip install -r tools/requirements-metro-dataset.txt
python3 tools/validate_metro_dataset.py tools/fixtures/metro-dataset-synthetic-v1.json
python3 -m unittest discover -s tools -p 'test_validate_metro_dataset.py' -v
```

The sample contains fictional coordinates and topology only. The CLI rejects malformed JSON, duplicate keys, non-finite numbers, schema violations, and cross-reference errors; exit codes are 0 for structurally valid input, 1 for validation errors, and 2 for unreadable or malformed JSON. JSON Schema alone does not check cross references; run the CLI for those checks. The Kotlin `MetroDatasetDecoder.decode()` rejects malformed or duplicate-key JSON, limits the in-memory input to 5,000,000 UTF-16 characters and 32 nesting levels, decodes the v1 model, and calls `validateStructure()` before returning. The caller must bound input before reading it into memory. The decoder is not connected to the app or to persistence.

These checks catch malformed IDs, coordinates, references, directed ride ordering, duplicate edges, invalid durations, and invalid timing ranges. They do not establish real-world status, access, source rights, network completeness, connectivity or legitimate disconnected services. A successful structural check is **not** permission to import or route with a dataset. Future validation must explicitly address complete coverage, verified operating status and source review, including cross-station transfers and production exclusion of synthetic values.
