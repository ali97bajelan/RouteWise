# Line 6 timetable source

`source.xlsx` is the workbook supplied by the user. Its source, publication
date, exact effective dates and redistribution terms are not stated. Its
SHA-256 is `5aed3897f01af8ca312878106294192e7b28f473ed0ecf895832ba82a938f589`.

The six sheets contain both directions between Shahid Arman and Dowlat Abad,
for ordinary weekdays, Thursdays, and Fridays/public holidays. The app uses
the cached station times extracted by `tools/extract_line6_timetable.py`; they
are scheduled values, not live service information. Public holidays must be
selected manually. Departures on the following day and transfer itineraries
are not calculated; a train boarded on the selected day can arrive after midnight.

The workbook's Shahid Arman corresponds to the snapshot's Kouhsar station
([station opening coverage](https://www.tasnimnews.ir/fa/news/1402/07/18/2969049/)).
The workbook omits 17 Shahrivar, which is marked under construction on the
snapshot's Line 6 route, and does not cover stations beyond Dowlat Abad. The app
only matches consecutive station sequences in both sources; it does not infer
timings for omitted stations or change the bundled graph's operational status.
Confirm source terms before distribution and replace the timetable when updated.
