# Station identity comparison — 2026-12-25

This is a screening of station identity evidence, not validation for real directions. The supplied [Tehran metro map](https://www.google.com/maps/d/viewer?mid=1cq4EhuPeiD53AYQbw3xllM6_EM9n4Eqd) has unknown update date, data lineage and reuse licence. Its description links to a third-party article; independence from OSM has not been established. Its inclusion of a station does not show that it is operating. Do not import its coordinates or geometry into the app.

- [station-identity-review.csv](station-identity-review.csv) lists all 150 extracted candidate station objects. **114** have an automated same-line normalized Persian name match to a map point within 200 m of an OSM route-stop position, and **8** more have a manually reviewed spelling or name match under the same distance limit. **23** additional objects have a schematic name match only; their locations remain unverified. The remaining **5** have no accepted match in this screening and are deferred. This counts OSM objects, not deduplicated physical stations.
- [map-station-follow-up.csv](map-station-follow-up.csv) lists **32 map placemarks** remaining after that review. This is a separate, overlapping list of map entries, not 32 additional OSM stations. The nearest OSM stop may be unrelated; it is included only to aid review.

The matched rows are evidence of matching names and approximate locations, not proof of current service, entrance accessibility, exact coordinate accuracy, unique identity, or independent corroboration. Some mapped points could represent planned or closed stations. The station and follow-up lists should be checked manually before treating any association as verified. All rows retain outstanding checks for operational status, service, entrances, and source independence. In particular, consult a current operator source before marking a station operational.

## Manual alias review

Nine previously deferred map entries were associated with eight OSM station objects, based on their same-line names and nearby positions. These decisions resolve the spelling or name comparison only; they do not verify present service or entrances.

| Station object | Map name and review | Stop-position distance |
| --- | --- | --- |
| [5604727197](https://www.openstreetmap.org/node/5604727197) | Tehran (Sadeghiyeh), lines 2 and 5: parenthetical station name | 29 m; 75 m |
| [5162910441](https://www.openstreetmap.org/node/5162910441) | Niroo-ye Havaei, line 4: spelling variation نیروی/نیرو | 19 m |
| [5602602180](https://www.openstreetmap.org/node/5602602180) | Alborz (Atmosfer), line 5: the map explicitly includes Atmosfer in parentheses; a [station profile](https://en.wikipedia.org/wiki/Atmosfer_Metro_Station) also describes Alborz as the former name | 120 m |
| [9149513248](https://www.openstreetmap.org/node/9149513248) | Shahid Rezaei, line 6: final-character spelling variation رضائی/رضایی | 44 m |
| [13279314257](https://www.openstreetmap.org/node/13279314257) | Nejatollahi / Maryam-e Moghaddas, line 6: a [2025 opening report](https://www.tasnimnews.ir/fa/news/1404/09/08/3459088/) identifies Nejatollahi as the earlier planning name | 16 m |
| [14064336782](https://www.openstreetmap.org/node/14064336782) | Jannat Abad / Ayatollah Kashani, line 6: the [city council naming report](https://www.sarkhat.com/fa/news/146967834/) places the station at the Jannat Abad South intersection; the map uses the area name | 72 m |
| [14064708967](https://www.openstreetmap.org/node/14064708967) | Shahid Abshenasan / Shohada-ye Kan, line 6: the [line 6 project manager](https://www.sarkhat.com/fa/news/146969923/) used Abshenasan and Shohada-ye Kan for the same planned station | 7 m |
| [11281445852](https://www.openstreetmap.org/node/11281445852) | Baqershahr / Palayeshgah, line 1: a [station history](https://en.wikipedia.org/wiki/Palayeshgah_Metro_Station) identifies Baqershahr as its former name | 101 m |

## User-supplied network schematic

On 2026-12-25 a second map was supplied as an image in the conversation. It bears Tehran Urban & Suburban Railway Operation Co. branding, but the image's original URL, publication date, edition and redistribution rights were not supplied or independently confirmed. It is a schematic: positions and distances on the drawing are not geographic evidence. Its legend marks dotted circles or outlines as under construction. Its symbols describe that edition and do not prove present-day service. The image is not included in this repository.

The schematic provides the following name and network evidence for deferred cases:

- It shows distinct line 4 stations for Mehrabad terminals **1 & 2** and **4 & 6**. The extract also has separate station nodes [11417054161](https://www.openstreetmap.org/node/11417054161) and [11417054143](https://www.openstreetmap.org/node/11417054143). The nearest-point results for the map's 4 & 6 entries instead point to the 1 & 2 station; they must not be accepted as associations. The two map entries labeled 4 & 6 are approximately 846 m and 868 m from the nearest OSM stop position associated with node 11417054143. The follow-up keeps the original nearest-stop distances separately; all these location associations remain unresolved.
- It shows **Shahr-e Ziba** and **Shahran** as distinct line 6 stations, and **Helal Ahmar** and **Beryanak** as distinct line 7 stations. The nearest-point result chose the latter in each pair. The follow-up now identifies the corresponding OSM name candidates [14072135587](https://www.openstreetmap.org/node/14072135587) and [3784645954](https://www.openstreetmap.org/node/3784645954); the map-point distances to the nearest associated OSM stop positions are approximately 744 m and 552 m respectively, so their locations remain unresolved.
- Its line 5 shows Shahid Fakhrizadeh and Shahid Sepahbod Ghasem Soleimani beyond Golshahr; the first supplied map's line 5 layer stops at Golshahr. This supports reviewing those named extension stations; the schematic does not establish current stopping patterns or whether a change of trains is needed.
- It shows **Vavan** on line 1 and **Cheshmeh Ali**, **Ebn-e Babviyeh** and the southern Hazrat Abdolazim extension on line 6 with construction styling. It also shows **Sarbaz** with construction styling, whereas the later [2026 opening report](https://nournews.ir/fa/news/268656/) identifies Sarbaz-e Vatan as opened. These differences illustrate why the drawing cannot be used alone as a current operational inventory. No current status is inferred for the other stations.
- It identifies line 7 **Modafean-e Salamat** and line 6 **Maryam-e Moghaddas (Shahid Nejatollahi)**. Preserve the documented earlier names as search aliases, subject to source review. The Baqerkhan map-point discrepancy remains unresolved.

## Further schematic name matches

The station review also records 22 other previously deferred objects whose names appear on the supplied schematic: Shahr-e Parand and Palayeshgah on line 1; Allameh Jafari and both Mehrabad airport terminal stations on line 4; Shahr-e Ziba, Shohada-ye Dowlat Abad, Sarbaz, Shahrak-e Azmayesh, Shahid Arman Aliverdi (Kohsar), Shahid Ashrafi Esfahani, Shahid Sattari, Marzdaran and Boostan-e Laleh on line 6; and Ahang, Basij, Boostan-e Goftegu, Modafean-e Salamat, Helal Ahmar, Varzeshgah-e Takhti, Chehel Tan-e Doulab and Beryanak on line 7. Sarbaz is shown with construction styling in the schematic; the historical opening report below is more recent evidence of an opening. The schematic also uses the shortened name Kohsar for Shahid Arman Aliverdi.

These were recorded as **name-only** matches, not geographic matches; Palayeshgah has since also been matched to an old-name map point. Several still have large first-map position discrepancies, and their map entries remain on the follow-up list. The five objects still deferred are Rajaei Shahr, Shahid Soltani, Chaharrah Taleghani, 45 Metri Golshahr and Chahardangeh; the schematic did not provide an accepted name match for them in this review. Their inclusion in this extract is not proof that they belong to the selected operational network.

## Five unmatched objects: network and construction review

These five remain deferred: matching a reported name to a geographic OSM object still needs independent identity verification. None appears among the selected Tehran network's route-stop candidates in this extract; this is an extraction result, not a statement that service does not exist.

- [Rajaei Shahr](https://www.openstreetmap.org/node/11528229167), [Chaharrah Taleghani](https://www.openstreetmap.org/node/10701601168) and [45 Metri Golshahr](https://www.openstreetmap.org/node/10701601167): a [2024 Tasnim report quoting Karaj officials](https://www.tasnimnews.ir/fa/news/1403/03/05/3092160/%D8%A8%D9%87%D8%B1%D9%87-%D8%A8%D8%B1%D8%AF%D8%A7%D8%B1%DB%8C-%D8%A7%D8%B2-%D8%AE%D8%B7-2-%D9%85%D8%AA%D8%B1%D9%88-%DA%A9%D8%B1%D8%AC-%D9%86%D8%AA%DB%8C%D8%AC%D9%87-%D8%AA%D9%84%D8%A7%D8%B4-%D8%AF%D9%88%D9%84%D8%AA-%D8%B4%D9%87%DB%8C%D8%AF-%D8%B1%D8%A6%DB%8C%D8%B3%DB%8C-%D8%A8%D9%88%D8%AF/amp) describes stations with these names on Karaj urban rail line 2. They are candidates for a separate Karaj service, not evidence of Tehran line 2 membership. Current service, exact OSM associations and whether this service belongs in the product scope need confirmation.
- [Shahid Soltani](https://www.openstreetmap.org/node/13127975089): its OSM node carries a Karaj metro network tag. A [2025 report](https://khabarfarsi.com/u/225263302) describes opening a Karaj line 2 segment between Karaj (Shahid Soltani) and 45 Metri Golshahr. A [local report quoting a Karaj rail official](https://karajrasa.ir/121571/) describes the four station names and a nearby connection to the Tehran–Karaj railway. The OSM Shahid Soltani and line 5 Karaj station nodes are about 321 m apart straight-line; the report's approximate distance refers to its station/railway context and cannot be equated to node-to-node distance. Confirm whether these nodes represent one interchange complex or separate stations, and verify the actual pedestrian transfer and service; do not merge them solely by name or proximity.
- [Chahardangeh station way](https://www.openstreetmap.org/way/1574727404): the [project consultant](https://www.metraconsultant.com/project/%D9%86%D8%B8%D8%A7%D8%B1%D8%AA-%D8%B9%D8%A7%D9%84%DB%8C%D9%87-%D9%88-%DA%A9%D8%A7%D8%B1%DA%AF%D8%A7%D9%87%DB%8C-%D8%A7%D8%AD%D8%AF%D8%A7%D8%AB-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AA/) describes construction on the Tehran–Islamshahr extension intended to connect to line 3. A [November 2026 construction report](https://www.tasnimnews.ir/fa/news/1405/09/04/3757432/%D9%BE%DB%8C%D8%B4%D8%B1%D9%81%D8%AA-65-%D8%AF%D8%B1%D8%B5%D8%AF%DB%8C-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AA%D8%B1%D9%88-%DA%86%D9%87%D8%A7%D8%B1%D8%AF%D8%A7%D9%86%DA%AF%D9%87/amp) describes the station as 65% complete at that time. This is not evidence of current passenger service or a confirmed match to the OSM way; keep it out of an operational graph until independently verified.

The sources above are linked for review; their reuse licences, current operational schedules and the stations' entrance access are not established. The dated opening reports do not establish uninterrupted service today.

## Line 5 station-by-station name comparison

The user-supplied schematic labels each of the following 13 station names on line 5. IDs are candidate OSM station objects, not coordinates extracted from the schematic. The first 11 also have name-and-position matches against the separate Google My Maps screening. The last two are labeled `schematic_name_only` in the station review: that map has no points for them, and the schematic has no geographic coordinates. Names and schematic order do not establish current operation, stop patterns, through service or entrance access; those remain open for every row. The schematic's publication date and source independence remain unknown.

| Station in schematic order | OSM station candidate | Comparison |
| --- | --- | --- |
| صادقیه | [5604727197](https://www.openstreetmap.org/node/5604727197) | Name and first-map position match |
| ارم سبز | [5602579936](https://www.openstreetmap.org/node/5602579936) | Name and first-map position match |
| ورزشگاه آزادی | [5604726880](https://www.openstreetmap.org/node/5604726880) | Name and first-map position match |
| چیتگر | [5604726917](https://www.openstreetmap.org/node/5604726917) | Name and first-map position match |
| ایران خودرو | [5604727187](https://www.openstreetmap.org/node/5604727187) | Name and first-map position match |
| وردآورد | [5604713689](https://www.openstreetmap.org/node/5604713689) | Name and first-map position match |
| گرمدره | [5606659846](https://www.openstreetmap.org/node/5606659846) | Name and first-map position match |
| اتمسفر | [5602602180](https://www.openstreetmap.org/node/5602602180) | Name and first-map position match; map also uses البرز |
| کرج | [5607263132](https://www.openstreetmap.org/node/5607263132) | Name and first-map position match |
| محمد شهر | [5607262986](https://www.openstreetmap.org/node/5607262986) | Name and first-map position match |
| گلشهر | [5602562105](https://www.openstreetmap.org/node/5602562105) | Name and first-map position match |
| شهید فخری زاده | [11737927451](https://www.openstreetmap.org/node/11737927451) | Schematic name only; location unresolved |
| شهید قاسم سلیمانی | [5230301190](https://www.openstreetmap.org/node/5230301190) | Schematic name only; location unresolved |

## Historical opening evidence for deferred cases

These reports establish historical station openings or announced passenger service by name, not that the map coordinates are correct or that the stations are operating today. Their location discrepancies remain in the follow-up list; obtain current operator and entrance information before using them for directions.

- **Shahrak-e Azmayesh** ([node 14072135584](https://www.openstreetmap.org/node/14072135584)): a [2021 rail contractor report](https://pubhtml5.com/tecc/lmbj/basic/) records its inauguration; map-to-stop separation is 342 m.
- **Marzdaran, Shahid Ashrafi Esfahani and Shahid Sattari** ([8890549263](https://www.openstreetmap.org/node/8890549263), [14072135586](https://www.openstreetmap.org/node/14072135586), [14065945232](https://www.openstreetmap.org/node/14065945232)): a [2021 report quoting the metro company's manager](https://samafile.ir/fa/news/1400/02/25/2503653/) describes Marzdaran's opening and the earlier opening of the other two. Their map-to-stop separations are 284 m, 281 m and 599 m respectively.
- **Boostan-e Laleh** ([way 1169531671](https://www.openstreetmap.org/way/1169531671)): a [2023 report quoting the line 6 project manager](https://www.sarkhat.com/fa/group/iwgfbq/) announced its opening with adjacent stations. Its map-to-stop separation is 369 m; the report is an announcement, not proof of the actual opening date.
- **Sarbaz-e Vatan** ([node 14060820580](https://www.openstreetmap.org/node/14060820580)): a [2026 opening report](https://nournews.ir/fa/news/268656/) identifies the line 6 station between Imam Hossein and Bahar Shiraz; map-to-stop separation is 300 m.

## Unmatched map labels: project and mode checks

These first-map entries remain in [map-station-follow-up.csv](map-station-follow-up.csv); the distances there are to the nearest selected OSM route stop, not proof that it is the same station.

- **Vavan, line 1:** the user-supplied schematic marks Vavan as under construction. An [October 2026 Tasnim report](https://www.samafile.ir/fa/news/1405/07/28/3727252/%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%88%D8%A7%D9%88%D8%A7%D9%86-%D8%AD%D9%84%D9%82%D9%87-%DA%AF%D9%85%D8%B4%D8%AF%D9%87-%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%D8%AA%D9%87%D8%B1%D8%A7%D9%86-%D9%BE%D8%B1%D9%86%D8%AF) describes the station project as incomplete. Its 11,106 m nearest-stop result is not a match; do not add Vavan as an operational stop without current confirmation.
- **Niavaran, line 3:** a [2018 report quoting the metro company's manager](https://www.sarpoosh.com/society/city-village/city-village971005428.html) discusses a proposed branch and work at a planned Niavaran station. It does not establish present service, the map point's identity, or the status of the separate Bahonar label. Keep both entries for review.
- **Mokhber and Vahdat-e Eslami, labeled line 7 on the first map:** a [third-party BRT line 2 list](https://reylo.ir/brt-line/tehran-brt-line-2/) contains both names as bus stops. This suggests a possible mode-label mix-up, but does not prove what the first-map points represent. Neither should be assigned to the nearby metro station by proximity alone.

The BRT source reports using open city map data; independence from OSM is unknown. No coordinates or service schedules were imported from these sources. Confirm present station and service status with the operator before including these labels in the operational metro graph.

## Line 7 historical opening evidence

The following sources record historical openings or reopening by station name. They do not establish that a particular OSM object or map point is correct, that the entrance is accessible, or that passenger service is currently running. The map-location discrepancies remain in [map-station-follow-up.csv](map-station-follow-up.csv).

| Station candidate | Historical evidence | Map-to-stop separation |
| --- | --- | --- |
| [Varzeshgah-e Takhti](https://www.openstreetmap.org/node/13817588094) | A [May 2026 opening report](https://agah.news/news/248104/detail) quotes the mayor on the station's opening. The supplied schematic shows it with construction styling, so the schematic alone cannot establish the later status. | 389 m to this named candidate |
| [Ahang](https://www.openstreetmap.org/node/14075125225) | A [2021 Farab report](https://www.farab.com/fa/wp-content/uploads/2021/06/No73-Magazine-2.pdf#page=10) quotes the metro company's manager describing Ahang as made available to passengers. | 704 m to this named candidate |
| [Boostan-e Goftegu](https://www.openstreetmap.org/node/14075284474) | A [2022 report](https://spnfa.ir/20220317/%D9%BE%D8%B0%DB%8C%D8%B1%D8%B4-%D9%85%D8%B3%D8%A7%D9%81%D8%B1-%D8%AF%D8%B1-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D8%AC%D8%AF%DB%8C%D8%AF-%D8%A8%D9%88%D8%B3%D8%AA%D8%A7%D9%86-%DA%AF%D9%81%D8%AA%DA%AF%D9%88-%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%D8%AA%D9%87%D8%B1%D8%A7%D9%86--%D8%A2%D8%BA%D8%A7%D8%B2-%D8%B4%D8%AF-10444246.html) quotes the operating company's manager on its opening and passenger service. | 391 m to this named candidate |
| [Beryanak](https://www.openstreetmap.org/way/678594658) | [UrbanRail's line chronology](https://www.urbanrail.net/as/ir/tehr/tehran.htm) lists Beryanak among stations reopened in July 2018. | 458 m to an associated stop position |
| [Helal Ahmar](https://www.openstreetmap.org/node/3784645954) | A [2019 Farab report](https://www.farab.com/fa/wp-content/uploads/2019/06/63.pdf#page=7) describes its opening. | 552 m to this named candidate; the 272 m nearest stop belongs to a different candidate |

## Historical names and collisions

The first map's باقرشهر point is approximately 101 m from a route-stop position associated with Palayeshgah; [a station history](https://en.wikipedia.org/wiki/Palayeshgah_Metro_Station) describes باقرشهر as Palayeshgah's former name. The distinct station شاهد–باقرشهر also includes باقرشهر in its current name. Retain the old name as a sourced search alias for Palayeshgah when the data is accepted, but allow searches for باقرشهر to return both distinct stations with their current display names. Do not merge them or infer present access from this name comparison.

A [2021 Farab opening report](https://www.farab.com/fa/%D8%AF%D9%88-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D9%8A%D8%AF%D8%A7%D9%86-%D9%82%DB%8C%D8%A7%D9%85-%D9%88-%D8%AF%D9%88%D9%84%D8%A7%D8%A8-%D8%AF%D8%B1-%D8%AE%D8%B7-7-%D9%85%D8%AA%D8%B1/) calls a line 7 station Dolab (Meydan Shahid Mahallati). This supports a name clue for the first map's میدان شهید محلاتی and the schematic's چهل تن دولاب, but their map-to-stop separation is 344 m; retain the location case for follow-up and confirm the exact identity before accepting that alias.

## Historical name to retain

The line 7 station [Modafean-e Salamat](https://www.openstreetmap.org/node/14075053790) was named Baqerkhan (باقرخان); the rename is recorded by [Farab's 2021 opening report](https://www.farab.com/fa/%D8%A7%D9%8A%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AF%D8%A7%D9%81%D8%B9%D8%A7%D9%86-%D8%B3%D9%84%D8%A7%D9%85%D8%AA-%E2%80%8C%D8%B7%D9%8A%D9%81-%D9%88%D8%B3%D9%8A%D8%B9%DB%8C-%D8%A7%D8%B2-%D9%85/). Retain باقرخان as a searchable historical alias if this station is accepted into a sourced dataset. The user's map point is about 427 m from the nearest mapped route-stop position, so its positional discrepancy remains in the follow-up list. The rename does not establish current operation or entrance access.

## Method and provenance

On 2026-12-25 the map's public KML export had SHA-256 `c6d232a29066bae2063e2070f3fd829aaffa5204c003e025a0bf3300110ff326`. The export had 170 point placemarks in seven line layers; repeated interchanges and non-station features are not deduplicated. It is not retained in this repository. The OSM input is the dated extract and stop-to-station candidates described in [README](README.md).

For each map point, the comparison selected the nearest route-stop position on the same numbered line, grouped by its mapped OSM station object. It accepted a match when the nearest stop was at most 200 m away and the Persian names agreed after Arabic/Persian character normalization, removal of parenthetical text, common titles and generic station words, and whitespace/punctuation. A substring match was allowed when the shorter normalized name had at least four characters. Distances are approximate straight-line distances from the map point to an OSM route-stop position, not to a station entrance or a walking distance. This heuristic can produce false matches, miss aliases and miss stations outside selected OSM route relations. It cannot establish the operating status of a stop.

The map's line 5 layer stops at Golshahr, while the OSM extract includes two named stops beyond it. Its line 6 layer also includes planned-extension candidates. These omissions and additions are kept for later review rather than used to infer present service. Follow-up candidate distances use the same KML snapshot and straight-line approximation as the original screening, but compare against the nearest stop position belonging to the named candidate; they do not establish which source is correct. Attribution and licensing for OSM are described in the extract README; permission to redistribute or derive a production database from the third-party map has not been established.
