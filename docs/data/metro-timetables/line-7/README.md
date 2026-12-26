# Line 7 timetable source

The supplied workbook `source.xlsx` was provided by the user, who identified the
Tehran Metro Bale bot as its source. Its SHA-256 is
`5d9e9c36f045b7df484fa262b7494c0306580b0cc957139a638d17062add0ff0`.
The user says it should remain valid for a few months; exact effective dates,
publication date and redistribution terms are unknown.
The workbook's modification time reflects the format conversion and must not
be used as an effective date.

The six worksheets cover Meydan-e Ketab to Takhti Stadium and the reverse,
each for Saturday–Wednesday, Thursday, and Friday/public holidays. Station
times include calculated cells. The workbook also contains an external link;
cached values have not been independently verified or recalculated.

The app bundles cached station times extracted by `tools/extract_line7_timetable.py`.
It uses them for uninterrupted Line 7 trips on the selected service day, with a
manual public-holiday override. It does not predict transfers or the next day's
service. The timetable is not live and has no known expiry date. Confirm the
source terms before distribution and replace the file when an updated schedule
is supplied. Other lines can be collected separately from the pinned community
snapshot.
