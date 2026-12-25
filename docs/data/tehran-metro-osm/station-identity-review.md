# Station identity comparison — 2026-12-25

This is a screening of station identity evidence, not validation for real directions. The supplied [Tehran metro map](https://www.google.com/maps/d/viewer?mid=1cq4EhuPeiD53AYQbw3xllM6_EM9n4Eqd) has unknown update date, data lineage and reuse licence. Its description links to a third-party article; independence from OSM has not been established. Its inclusion of a station does not show that it is operating. Do not import its coordinates or geometry into the app.

- [station-identity-review.csv](station-identity-review.csv) lists all 150 extracted candidate station objects. **114** have an automated same-line normalized Persian name match to a map point within 200 m of an OSM route-stop position, and **8** more have a manually reviewed spelling or name match under the same distance limit. **23** additional objects have a schematic name match only; their locations remain unverified. The remaining **5** have no accepted match in this screening and are deferred. This counts OSM objects, not deduplicated physical stations.
- [map-station-follow-up.csv](map-station-follow-up.csv) lists **32 map placemarks** remaining after that review. This is a separate, overlapping list of map entries, not 32 additional OSM stations. The nearest OSM stop may be unrelated; it is included only to aid review.

The matched rows are evidence of matching names and approximate locations, not proof of current service, entrance accessibility, exact coordinate accuracy, unique identity, or independent corroboration. Some mapped points could represent planned or closed stations. The station and follow-up lists should be checked manually before treating any association as verified. All rows retain outstanding checks for operational status, service, entrances, and source independence. In particular, consult a current operator source before marking a station operational.

## First five map follow-ups

These five entries were reviewed against the listed sources. They remain in [map-station-follow-up.csv](map-station-follow-up.csv) because the map-point identities or present service have not been confirmed. The nearest OSM stop in that file is a screening result, not automatically the same station.

- **Vavan, line 1:** a [Tasnim project report](https://www.tasnimnews.ir/fa/news/1405/07/28/3727252/%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%88%D8%A7%D9%88%D8%A7%D9%86-%D8%AD%D9%84%D9%82%D9%87-%DA%AF%D9%85%D8%B4%D8%AF%D9%87-%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%D8%AA%D9%87%D8%B1%D8%A7%D9%86-%D9%BE%D8%B1%D9%86%D8%AF/amp) describes Vavan as an incomplete Tehran–Parand station project. The supplied schematic also marks it as under construction. The nearest selected OSM stop is Shahr-e Aftab, approximately 11.1 km from the map point; it must not be assigned to Vavan. Exclude Vavan from operational routes pending current confirmation.
- **Imam Khomeini International Airport, line 1:** the map point's label identifies the airport but does not say metro station. The separate station-labeled point is already matched to the station candidate, as described below. The airport point remains unresolved and must not be treated as a station entrance.
- **Niavaran and Bahonar, line 3:** a [report quoting the Tehran metro manager](https://www.sarpoosh.com/society/city-village/city-village971005428.html) describes a planned branch with an intermediate Niavaran station and Shahid Bahonar terminus and reports that access to its tunnel was blocked. This is historical project evidence, not current service confirmation. Neither map point should be assigned to the nearest Aghdasiyeh stop; exclude them from operational routes pending current confirmation.
- **Eram-e Sabz, line 4:** [Metto](https://metto.ir/tehran/stations/eram-e-sabz) lists an interchange for lines 4 and 5, as does the supplied schematic. The line 4 map point is approximately 517 m from OSM line 4 stop [5161529740](https://www.openstreetmap.org/node/5161529740), but 177 m from the closest selected line 5 stop and 183 m from station candidate [5602579936](https://www.openstreetmap.org/node/5602579936). The line 4 stop and station candidate share an OSM stop area and are about 347 m apart. These observations support a possible association with the same station complex, but do not locate a line 4 platform or entrance; retain the positional discrepancy. Metto is not current operator confirmation.

Distances are approximate straight-line distances, not walking routes. The Eram comparison uses the same user-supplied KML snapshot identified in Method and provenance; the point coordinates were not imported. These findings do not change the existing candidate classifications or the 32 unresolved map-point count.

## Map follow-ups six through ten

- **Mehrabad terminals 1 & 2:** the supplied schematic and [Metto's station listing](https://metto.ir/tehran/stations/mehrabad-airport-terminal-1-2?lang=fa) identify a line 4 branch station. OSM station candidate [11417054161](https://www.openstreetmap.org/node/11417054161) and its mapped stop positions share a stop area. The two map points labeled for terminals 1 & 2 are approximately 503 m and 529 m from the nearest selected stop, so neither is accepted as a geographic match. The second label does not explicitly say metro station and could instead identify an airport feature.
- **Mehrabad terminals 4 & 6:** the schematic and [a separate station listing](https://reylo.ir/station/tehran-mehrabad-airport-terminals-4-6/) identify a different line 4 station, with OSM candidate [11417054143](https://www.openstreetmap.org/node/11417054143). Both map points labeled 4 & 6 are closer to the 1 & 2 stop, a different named candidate; the closest mapped stops belonging to the 4 & 6 candidate are approximately 846 m and 868 m away. The point labeled only as terminals could identify an airport feature. Keep both map associations unresolved rather than merging the stations.
- **Hazrat Abdolazim, line 6:** a [report on the southern extension project](https://nournews.ir/fa/news/338682/%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D8%AD%D8%B1%D9%85-%D8%AD%D8%B6%D8%B1%D8%AA-%D8%B9%D8%A8%D8%AF%D8%A7%D9%84%D8%B9%D8%B8%DB%8C%D9%85-%D8%AF%D8%B1) describes a station at Meydan-e Haram Hazrat Abdolazim; the user-supplied schematic depicts shrine-area extension stations with construction styling. The first map's label does not resolve which point or entrance it represents. Its nearest selected stop is Shohada-ye Dowlat Abad, approximately 4.6 km away and a different station. Do not assign it to that stop or treat it as operational without current confirmation.

Distances are approximate straight-line distances, not walking distances. The third-party station listings' data lineage and current status are not established. These five points remain in [map-station-follow-up.csv](map-station-follow-up.csv), and the existing station classifications and follow-up count are unchanged.

## Map follow-ups eleven through fifteen

- **Ebn-e Babviyeh and Cheshmeh Ali:** the user-supplied schematic depicts both on the line 6 southern extension with construction styling; the [Sabir project catalogue](https://sabir-intl.com/wp-content/uploads/2021/08/Sabir-intl-Catalog-FA.pdf#page=51) names both among line 6 station projects. The nearest selected stop for each map point is Shohada-ye Dowlat Abad, a different station, approximately 2,555 m and 1,970 m away respectively. The sources do not establish either map point's identity or current passenger service.
- **Dowlat Abad:** [Metto](https://metto.ir/tehran/stations/shohada-ye-dowlat-abad) lists Shohada-ye Dowlat Abad on line 6, matching the name of OSM candidate [6390530105](https://www.openstreetmap.org/node/6390530105). The first map's point is approximately 1,573 m from its associated selected stop, so the name match does not resolve the location discrepancy.
- **Shohada-ye Hefdah-e Shahrivar:** the nearest selected line 6 stop is Meydan-e Khorasan, a different station. The first map's line 6 point is approximately 22 m from the named line 7 station candidate [13284688255](https://www.openstreetmap.org/node/13284688255) and 47 m from its selected line 7 stop [9817359618](https://www.openstreetmap.org/node/9817359618). The supplied schematic marks the line 6 side as under construction; [Metto's map](https://metto.ir/map?lang=fa&station=shohada-ye-hefdah-e-shahrivar) also says line 6 does not yet board passengers there. The name and proximity support the line 7 candidate as a lead, not a verified line 6 stop or interchange. Current operator confirmation is still needed.
- **Sarbaz:** a [report](https://nournews.ir/fa/news/268656/%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%D8%B3%D8%B1%D8%A8%D8%A7%D8%B2-%D9%88%D8%B7%D9%86-%D8%A7%D9%81%D8%AA%D8%AA%D8%A7%D8%AD) uses Sarbaz and Sarbaz-e Vatan for the line 6 station between Bahar Shiraz and Imam Hossein. The first map's point is approximately 300 m from the selected stop for OSM candidate [14060820580](https://www.openstreetmap.org/node/14060820580), so retain its location discrepancy.

Distances are approximate straight-line distances, not walking routes. The Hefdah comparison uses the same user-supplied KML snapshot identified in Method and provenance; no point coordinates were imported. Source independence and current service are not established. These five entries remain in [map-station-follow-up.csv](map-station-follow-up.csv).

## Map follow-ups sixteen through twenty

The [line 6 station listing](https://metto.ir/tehran/lines/6) and the user-supplied schematic contain all five names below. Their positions remain unresolved: each first-map point is more than 200 m from its nearest selected same-line stop, and also more than 200 m from the listed mapped entrance candidates. The distances to entrances below are new comparisons against the same KML snapshot documented in Method and provenance.

| Station candidate | Map point to selected stop | Map point to mapped entrance candidates |
| --- | ---: | --- |
| [Boostan-e Laleh](https://www.openstreetmap.org/way/1169531671) | 369 m | [10746895092](https://www.openstreetmap.org/node/10746895092): 363 m |
| [Shahrak-e Azmayesh](https://www.openstreetmap.org/node/14072135584) | 342 m | [13229504955](https://www.openstreetmap.org/node/13229504955): 400 m |
| [Marzdaran](https://www.openstreetmap.org/node/8890549263) | 284 m | [8906980008](https://www.openstreetmap.org/node/8906980008): 248 m; [13229146928](https://www.openstreetmap.org/node/13229146928): 206 m |
| [Shahid Ashrafi Esfahani](https://www.openstreetmap.org/node/14072135586) | 281 m | [6694194498](https://www.openstreetmap.org/node/6694194498): 214 m; [13228373011](https://www.openstreetmap.org/node/13228373011): 359 m |
| [Shahid Sattari](https://www.openstreetmap.org/node/14065945232) | 599 m | [12167854848](https://www.openstreetmap.org/node/12167854848): 611 m; [13208293349](https://www.openstreetmap.org/node/13208293349): 591 m |

The distances are approximate straight-line measurements, not walking paths; mapped stop-area membership and proximity do not independently verify an entrance or its current access. The Boostan-e Laleh OSM object is a station-area way, not a representative point. Source independence and current service are unconfirmed. Keep all five in [map-station-follow-up.csv](map-station-follow-up.csv), with their existing station-review classifications unchanged.

## Map follow-ups twenty-one through thirty

The following comparisons use the same first-map KML snapshot documented in Method and provenance. Distances are approximate straight-line measurements, not walking routes. An entrance candidate is an OSM mapping association; proximity alone does not verify identity, public access or current service.

| Map label | Review finding |
| --- | --- |
| Shahr-e Ziba | The nearest selected stop is the different station Shahran. The named [Shahr-e Ziba candidate](https://www.openstreetmap.org/node/14072135587) has a stop 744 m and a mapped entrance 693 m from the point. A [metro-project report](https://www.tasnimnews.ir/fa/news/1402/11/14/3033442/%D8%B4%D9%85%D8%A7%D8%B1%D8%B4-%D9%85%D8%B9%DA%A9%D9%88%D8%B3-%D8%A8%D8%B1%D8%A7%DB%8C-%D8%A7%D9%81%D8%AA%D8%AA%D8%A7%D8%AD-2-%D9%88%D8%B1%D9%88%D8%AF%DB%8C-%D8%AC%D8%AF%DB%8C%D8%AF-%D8%AF%D8%B1-%D8%AE%D8%B7-6-%D9%85%D8%AA%D8%B1%D9%88/amp) treats Shahran and Shahr-e Ziba as separate stations. |
| Shohada-ye Kan (Solqan) terminus | The nearest selected stop is Shahid Arman Aliverdi (Kohsar), 450 m away; the distinct named Shohada-ye Kan stop is approximately 1,333 m away. The [line 6 list](https://metto.ir/tehran/lines/6) lists Kohsar and Shohada-ye Kan separately. The intended map identity remains uncertain. |
| Takhti Stadium | The map point is 389 m from the selected stop for [station candidate 13817588094](https://www.openstreetmap.org/node/13817588094), but 98 m from [entrance candidate 13817588095](https://www.openstreetmap.org/node/13817588095). That entrance and station share a mapped stop area and are themselves 316.5 m apart. The point may represent an entrance, but the association and access require independent confirmation. |
| Basij | The named station stop is 221 m from the map point; the nearest of two mapped entrance candidates, [5183499958](https://www.openstreetmap.org/node/5183499958), is 236 m away. |
| Meydan Shahid Mahallati | A [Farab report](https://www.farab.com/fa/wp-content/uploads/2021/06/Farab-Mag-72_20210317_134331.pdf#page=12) uses Dolab and Meydan Shahid Mahallati together. This is a name clue for the Chehel Tan-e Doulab candidate, not proof of identity: its stop is 344 m and its mapped entrance 347 m from the map point. Do not add an alias on proximity alone. |
| Mokhber | A [BRT line 2 listing](https://reylo.ir/brt-line/tehran-brt-line-2/) includes Mokhber. The nearest selected metro stop is Shohada-ye Hefdah-e Shahrivar, 667 m away; a metro station identity is not established. |
| Ahang | The named station stop is 704 m from the point; its mapped entrance candidate [9266851430](https://www.openstreetmap.org/node/9266851430) is 575 m away. |
| Vahdat-e Eslami | The same BRT listing includes Vahdat-e Eslami. The nearest selected metro stop is Mahdiyeh, 677 m away; a metro station identity is not established. |
| Helal Ahmar | The nearest selected stop is the different station Beryanak. The named Helal Ahmar candidate's stop is 552 m away and its closest mapped entrance candidate [13423300360](https://www.openstreetmap.org/node/13423300360) is 528 m away. [Metto](https://metto.ir/tehran/stations/beryanak?lang=fa) lists the two stations separately. |
| Beryanak | The named station's selected stop is 458 m from the map point and its mapped entrance candidate [5156504221](https://www.openstreetmap.org/node/5156504221) is 442 m away. The station object is a mapped area, not a representative coordinate. |

All ten remain in [map-station-follow-up.csv](map-station-follow-up.csv). The comparisons add evidence but do not establish map-point identity or access; source independence and current service remain unconfirmed.

## Final two map follow-ups

- **Baqerkhan / Modafean-e Salamat:** [Farab](https://www.farab.com/fa/%D8%A7%D9%8A%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AF%D8%A7%D9%81%D8%B9%D8%A7%D9%86-%D8%B3%D9%84%D8%A7%D9%85%D8%AA-%E2%80%8C%D8%B7%D9%8A%D9%81-%D9%88%D8%B3%D9%8A%D8%B9%DB%8C-%D8%A7%D8%B2-%D9%85/) identifies باقرخان as the earlier name of the line 7 station مدافعان سلامت. Retain both names for search. The map point is approximately 427 m from the selected stop for [station candidate 14075053790](https://www.openstreetmap.org/node/14075053790), and 403 m and 388 m from mapped entrance candidates [9025939362](https://www.openstreetmap.org/node/9025939362) and [9366193868](https://www.openstreetmap.org/node/9366193868). The name is supported; the map point's location remains unresolved.
- **Boostan-e Goftegu:** [Metto](https://metto.ir/tehran/stations/boostan-e-goftegou?lang=fa) lists the name on line 7. The map point is approximately 391 m from the selected stop for [station candidate 14075284474](https://www.openstreetmap.org/node/14075284474), and 314 m from mapped entrance candidate [9025939361](https://www.openstreetmap.org/node/9025939361). The map point's location remains unresolved.

Distances are approximate straight-line measurements using the first-map KML snapshot documented in Method and provenance; no point coordinates were imported. Mapped stop-area membership and proximity do not independently verify entrances or current access. All 32 entries in [map-station-follow-up.csv](map-station-follow-up.csv) have now been reviewed, but they remain listed because their identity, location or current service still requires confirmation.

## Line 1 station location context

The following references provide location context for two station candidates that already have first-map name and nearby-position matches. They describe the station areas, not the exact OSM objects or usable entrance coordinates.

| Station candidate | Location evidence | Extracted entrance candidates |
| --- | --- | --- |
| [Tajrish, node 13381264374](https://www.openstreetmap.org/node/13381264374) | A [local guide](https://purson.ir/fa/content/789498/%DA%AF%D8%B1%D8%AF%D8%B4-%D8%A8%D8%AF%D9%88%D9%86-%D8%AA%D8%B1%D8%A7%D9%81%DB%8C%DA%A9-%D9%88-%DA%A9%D9%85-%D9%87%D8%B2%DB%8C%D9%86%D9%87-%D8%B4%D9%85%D8%A7%D9%84-%D8%AA%D9%87%D8%B1%D8%A7%D9%86) places Tajrish on line 1 at Shariati Street and Qods Square. | [Qods Square](https://www.openstreetmap.org/node/3784895492) and [Shahrdari](https://www.openstreetmap.org/node/6468302494) |
| [Gheytariyeh, node 13381264373](https://www.openstreetmap.org/node/13381264373) | The [Omran Sarir project catalogue](https://acco.ir/wp-content/uploads/2022/05/omransarir-catalogue.pdf#page=30) names the line 1 station at Shariati Street and Pol-e Rumi. | [Northeast](https://www.openstreetmap.org/node/5207068055) and [southeast](https://www.openstreetmap.org/node/13198401486) |

The entrance candidates share an OSM stop area with their respective station candidates in the extract. Neither source establishes the individual entrance-node associations, present entrance access, exact location accuracy or current service. Source independence from the supplied maps has not been established. The existing identity classifications and follow-up counts are unchanged.

## Imam Khomeini Airport station and airport map point

The line 1 station candidate [node 5162855464](https://www.openstreetmap.org/node/5162855464) already has a first-map station-name match at an 11 m straight-line distance to an associated route-stop position. A separate map point named فرودگاه بین المللی امام خمینی is 181 m from its nearest associated stop, but its label names the airport without specifying a metro station; it remains in [map-station-follow-up.csv](map-station-follow-up.csv) because it could represent the airport rather than the station.

The [Harazrah project portfolio](https://harazrah.com/wp-content/uploads/2022/09/Harazrah_Company_Profile_FA_1402.pdf#page=64) identifies an Imam International Airport metro station project in front of airport terminals 1, 2 and 3. This is independent project-context evidence of a metro station at the airport, not a precise coordinate or evidence that either map point identifies a particular entrance. The exact OSM association, present access and service still need verification; do not combine an airport point with the station solely because their names and locations are similar.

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

## Additional line-list comparison

On 2026-12-25 the [Metto line lists](https://metto.ir/tehran/lines/1) were compared with the candidate tables below. Across [line 1](https://metto.ir/tehran/lines/1), [line 2](https://metto.ir/tehran/lines/2), [line 3](https://metto.ir/tehran/lines/3), [line 4](https://metto.ir/tehran/lines/4), [line 5](https://metto.ir/tehran/lines/5), [line 6](https://metto.ir/tehran/lines/6), and [line 7](https://metto.ir/tehran/lines/7), the names correspond to the existing tables: respectively 32, 22, 25, 22, 13, 26 and 22 line memberships. These total 162 line memberships, not 162 distinct stations: interchanges occur on multiple lines. Branch junctions are counted once per line.

The comparisons allow obvious contextual label variations, such as شهید باقری / شهیدان باقری on line 2, کوهسار / شهید آرمان علی وردی (کوهسار) on line 6, and برج میلاد / برج میلاد تهران on line 7. The listing uses مدافعان سلامت on line 7; the previously documented historical name باقرخان remains a search alias, not a separate station. These variations do not resolve the map-position discrepancies already in [map-station-follow-up.csv](map-station-follow-up.csv).

Metto cites the [Tehran Metro Graph Data project](https://github.com/mostafa-kheibary/tehran-metro-data) and notes that its ordering does not establish live service or a direct train. Its data freshness and independence from the other sources are unknown. This comparison checks names and listed line membership only; it does not establish geographic identity, station operation, accessible entrances or usable interchanges. Existing review classifications and deferred cases are unchanged.

## Line 1 station-by-station name comparison

The selected OSM line 1 route stops reference the 32 station objects below, and their names appear on the user-supplied schematic. Thirty-one have line 1 name-and-position matches in the first-map screening; Shahr-e Parand has schematic name evidence only. The schematic depicts a branch toward the airport and Parand, as well as Vavan with construction styling. Vavan is not among the selected route-stop candidates and remains on the follow-up list. The station named پالایشگاه previously carried the name باقرشهر, which is also part of the distinct current name شاهد–باقرشهر; retain this ambiguity for search rather than merging the stations.

The table follows the schematic's main corridor from Tajrish to Kahrizak, then lists the three selected branch candidates. The schematic does not establish geographic location, current service, through trains, transfers, schedules or entrance access. The sources' independence is unknown and the mapped stop-area associations remain unverified.

| Station name | Candidate OSM station object | First-map comparison |
| --- | --- | --- |
| تجریش | [node 13381264374](https://www.openstreetmap.org/node/13381264374) | Line 1 name and position match |
| قیطریه | [node 13381264373](https://www.openstreetmap.org/node/13381264373) | Line 1 name and position match |
| شهید صدر | [node 13381123770](https://www.openstreetmap.org/node/13381123770) | Line 1 name and position match |
| قلهک | [node 2169380700](https://www.openstreetmap.org/node/2169380700) | Line 1 name and position match |
| دکتر شریعتی | [node 13381123759](https://www.openstreetmap.org/node/13381123759) | Line 1 name and position match |
| میرداماد | [node 13381123758](https://www.openstreetmap.org/node/13381123758) | Line 1 name and position match |
| شهید حقانی | [node 13381123745](https://www.openstreetmap.org/node/13381123745) | Line 1 name and position match |
| شهید همت | [node 660658572](https://www.openstreetmap.org/node/660658572) | Line 1 name and position match |
| مصلی امام خمینی | [node 13381123730](https://www.openstreetmap.org/node/13381123730) | Line 1 name and position match |
| شهید بهشتی | [node 5540220849](https://www.openstreetmap.org/node/5540220849) | Line 1 name and position match |
| شهید مفتح | [node 13381123725](https://www.openstreetmap.org/node/13381123725) | Line 1 name and position match |
| شهدای هفتم تیر | [node 5183508081](https://www.openstreetmap.org/node/5183508081) | Line 1 name and position match |
| آیت‌الله طالقانی | [node 13380785625](https://www.openstreetmap.org/node/13380785625) | Line 1 name and position match |
| دروازه دولت | [node 5188247275](https://www.openstreetmap.org/node/5188247275) | Line 1 name and position match |
| سعدی | [node 13380785610](https://www.openstreetmap.org/node/13380785610) | Line 1 name and position match |
| امام خمینی | [node 5186262276](https://www.openstreetmap.org/node/5186262276) | Line 1 name and position match |
| پانزده خرداد | [node 4396461099](https://www.openstreetmap.org/node/4396461099) | Line 1 name and position match |
| خیام | [node 5162855447](https://www.openstreetmap.org/node/5162855447) | Line 1 name and position match |
| میدان محمدیه | [node 6737096941](https://www.openstreetmap.org/node/6737096941) | Line 1 name and position match |
| شوش | [node 13380425834](https://www.openstreetmap.org/node/13380425834) | Line 1 name and position match |
| پایانه جنوب | [node 13380425818](https://www.openstreetmap.org/node/13380425818) | Line 1 name and position match |
| شهید بخارایی | [node 13380425728](https://www.openstreetmap.org/node/13380425728) | Line 1 name and position match |
| علی آباد | [node 5183513583](https://www.openstreetmap.org/node/5183513583) | Line 1 name and position match |
| جوانمرد قصاب | [node 13380418873](https://www.openstreetmap.org/node/13380418873) | Line 1 name and position match |
| شهرری | [node 8907277818](https://www.openstreetmap.org/node/8907277818) | Line 1 name and position match |
| پالایشگاه | [node 11281445852](https://www.openstreetmap.org/node/11281445852) | First-map former-name and position match |
| شاهد–باقرشهر | [node 5162855462](https://www.openstreetmap.org/node/5162855462) | Line 1 name and position match |
| حرم مطهر امام خمینی | [node 5194776019](https://www.openstreetmap.org/node/5194776019) | Line 1 name and position match |
| کهریزک | [node 5162855457](https://www.openstreetmap.org/node/5162855457) | Line 1 name and position match |
| شهر آفتاب | [node 5212515304](https://www.openstreetmap.org/node/5212515304) | Line 1 name and position match |
| فرودگاه امام خمینی | [node 5162855464](https://www.openstreetmap.org/node/5162855464) | Line 1 station name and position match |
| شهر پرند | [node 7934844452](https://www.openstreetmap.org/node/7934844452) | Schematic name only; location unresolved |

## Line 2 station-by-station name comparison

The selected OSM line 2 route stops reference the 22 station objects below. Their names appear on the user-supplied schematic, and all 22 also have a line 2 name-and-position match in the separate first-map screening. The table follows the schematic from Farhangsara to Sadeghiyeh; the extract associates track stops with station candidates using mapped stop areas. The schematic is not geographic evidence, the two map sources' independence is unknown, and the first-map proximity match is not an entrance or walking route. This comparison does not establish current operation, service patterns, transfer access or complete network coverage.

| Station name | Candidate OSM station object |
| --- | --- |
| فرهنگسرا | [5163103600](https://www.openstreetmap.org/node/5163103600) |
| تهرانپارس | [5163103601](https://www.openstreetmap.org/node/5163103601) |
| شهیدان باقری | [5163103599](https://www.openstreetmap.org/node/5163103599) |
| دانشگاه علم و صنعت | [14058409032](https://www.openstreetmap.org/node/14058409032) |
| سرسبز | [14058409031](https://www.openstreetmap.org/node/14058409031) |
| جانبازان | [14058409030](https://www.openstreetmap.org/node/14058409030) |
| فدک | [14058409029](https://www.openstreetmap.org/node/14058409029) |
| سبلان | [14058409028](https://www.openstreetmap.org/node/14058409028) |
| شهید مدنی | [14058409027](https://www.openstreetmap.org/node/14058409027) |
| امام حسین | [13426743990](https://www.openstreetmap.org/node/13426743990) |
| دروازه شمیران | [5188341403](https://www.openstreetmap.org/node/5188341403) |
| بهارستان | [14058409026](https://www.openstreetmap.org/node/14058409026) |
| ملت | [14058409025](https://www.openstreetmap.org/node/14058409025) |
| امام خمینی | [5186262276](https://www.openstreetmap.org/node/5186262276) |
| حسن‌آباد | [14058145515](https://www.openstreetmap.org/node/14058145515) |
| دانشگاه امام علی | [14058145514](https://www.openstreetmap.org/node/14058145514) |
| میدان حر | [14058146709](https://www.openstreetmap.org/node/14058146709) |
| شهید نواب صفوی | [5165422503](https://www.openstreetmap.org/node/5165422503) |
| شادمان | [5183625750](https://www.openstreetmap.org/node/5183625750) |
| دانشگاه شریف | [14058145512](https://www.openstreetmap.org/node/14058145512) |
| طرشت | [14058145513](https://www.openstreetmap.org/node/14058145513) |
| صادقیه | [5604727197](https://www.openstreetmap.org/node/5604727197) |

## Line 3 station-by-station name comparison

The selected OSM line 3 route stops reference the 25 station candidates below. Their names appear on the user-supplied schematic, and all 25 have a line 3 name-and-position match in the separate first-map screening. The table follows the schematic from Gha'em to Azadegan. Javadiyeh is represented by an OSM **way**; its route-stop association uses a mapped stop area, and its area vertices are not a station coordinate or entrance. Niavaran and Bahonar appear in the first map but not among these selected route-stop candidates; their entries remain on the follow-up list.

The schematic is not geographic evidence, and the independence of the two map sources is unknown. A name-and-position comparison does not establish present operation, full coverage, entrance access, directed service or a walking route.

| Station name | Candidate OSM station object |
| --- | --- |
| قائم | [node 5163103598](https://www.openstreetmap.org/node/5163103598) |
| شهید محلاتی | [node 5163103597](https://www.openstreetmap.org/node/5163103597) |
| اقدسیه | [node 8738914819](https://www.openstreetmap.org/node/8738914819) |
| نوبنیاد | [node 14061094940](https://www.openstreetmap.org/node/14061094940) |
| حسین آباد | [node 14072135591](https://www.openstreetmap.org/node/14072135591) |
| میدان هروی | [node 3778822187](https://www.openstreetmap.org/node/3778822187) |
| شهید زین الدین | [node 14072135590](https://www.openstreetmap.org/node/14072135590) |
| خواجه عبدالله انصاری | [node 3778861787](https://www.openstreetmap.org/node/3778861787) |
| شهید صیاد شیرازی | [node 14072135588](https://www.openstreetmap.org/node/14072135588) |
| شهید قدوسی | [node 3778821747](https://www.openstreetmap.org/node/3778821747) |
| سهروردی | [node 3778861785](https://www.openstreetmap.org/node/3778861785) |
| شهید بهشتی | [node 5540220849](https://www.openstreetmap.org/node/5540220849) |
| میرزای شیرازی | [node 8730248893](https://www.openstreetmap.org/node/8730248893) |
| میدان جهاد | [node 14060804178](https://www.openstreetmap.org/node/14060804178) |
| میدان حضرت ولی عصر | [node 10760685493](https://www.openstreetmap.org/node/10760685493) |
| تئاتر شهر | [node 5162910432](https://www.openstreetmap.org/node/5162910432) |
| منیریه | [node 14084275563](https://www.openstreetmap.org/node/14084275563) |
| مهدیه | [node 11417020371](https://www.openstreetmap.org/node/11417020371) |
| راه آهن | [node 3635251445](https://www.openstreetmap.org/node/3635251445) |
| جوادیه | [way 1041344025](https://www.openstreetmap.org/way/1041344025) |
| زمزم | [node 14084275564](https://www.openstreetmap.org/node/14084275564) |
| شهرک شریعتی | [node 14084275565](https://www.openstreetmap.org/node/14084275565) |
| عبدل آباد | [node 14089610125](https://www.openstreetmap.org/node/14089610125) |
| نعمت آباد | [node 5165462147](https://www.openstreetmap.org/node/5165462147) |
| آزادگان | [node 5165462148](https://www.openstreetmap.org/node/5165462148) |

## Line 4 station-by-station name comparison

The selected OSM line 4 route stops reference the 22 station objects below, and their names appear on the user-supplied schematic. The first 18 rows have a line 4 name-and-position match in the separate first-map screening. The remaining four require separate treatment: the first map's line 4 Eram-e Sabz point has a location discrepancy even though its line 5 point matched; Allameh Jafari and the two airport stations have schematic name evidence only. The first-map airport points and line 4 Eram-e Sabz point remain on the follow-up list.

The schematic shows a main corridor and a Mehrabad airport branch around Bimeh. It also shows the planned extension toward Ayatollah Kashani and Chaharbagh with construction styling; those are not among the selected line 4 stop candidates below. This drawing does not establish current service, train patterns, connection paths or operational status. The two way objects are station-area candidates; their boundary vertices are not entrance coordinates. Source independence and exact locations remain unverified.

| Station name | Candidate OSM station object | First-map comparison |
| --- | --- | --- |
| شهید کلاهدوز | [node 5162910442](https://www.openstreetmap.org/node/5162910442) | Line 4 name and position match |
| نیرو هوایی | [node 5162910441](https://www.openstreetmap.org/node/5162910441) | Line 4 name and position match |
| نبرد | [node 5162910430](https://www.openstreetmap.org/node/5162910430) | Line 4 name and position match |
| پیروزی | [node 14075125227](https://www.openstreetmap.org/node/14075125227) | Line 4 name and position match |
| ابن سینا | [node 2169732971](https://www.openstreetmap.org/node/2169732971) | Line 4 name and position match |
| میدان شهدا | [node 6390530109](https://www.openstreetmap.org/node/6390530109) | Line 4 name and position match |
| دروازه شمیران | [node 5188341403](https://www.openstreetmap.org/node/5188341403) | Line 4 name and position match |
| دروازه دولت | [node 5188247275](https://www.openstreetmap.org/node/5188247275) | Line 4 name and position match |
| فردوسی | [node 13202066659](https://www.openstreetmap.org/node/13202066659) | Line 4 name and position match |
| تئاتر شهر | [node 5162910432](https://www.openstreetmap.org/node/5162910432) | Line 4 name and position match |
| میدان انقلاب اسلامی | [node 5162910431](https://www.openstreetmap.org/node/5162910431) | Line 4 name and position match |
| توحید | [way 671794339](https://www.openstreetmap.org/way/671794339) | Line 4 name and stop-position match |
| شادمان | [node 5183625750](https://www.openstreetmap.org/node/5183625750) | Line 4 name and position match |
| دکتر حبیب اله | [node 14065977511](https://www.openstreetmap.org/node/14065977511) | Line 4 name and position match |
| استاد معین | [way 1314615868](https://www.openstreetmap.org/way/1314615868) | Line 4 name and stop-position match |
| میدان آزادی | [node 5186234550](https://www.openstreetmap.org/node/5186234550) | Line 4 name and position match |
| بیمه | [node 5183520307](https://www.openstreetmap.org/node/5183520307) | Line 4 name and position match |
| شهرک اکباتان | [node 13230313218](https://www.openstreetmap.org/node/13230313218) | Line 4 name and position match |
| ارم سبز | [node 5602579936](https://www.openstreetmap.org/node/5602579936) | First-map line 5 match; line 4 position unresolved |
| علامه جعفری | [node 10861347776](https://www.openstreetmap.org/node/10861347776) | Schematic name only; location unresolved |
| فرودگاه مهرآباد، پایانه ۱ و ۲ | [node 11417054161](https://www.openstreetmap.org/node/11417054161) | Schematic name only; location unresolved |
| فرودگاه مهرآباد، پایانه ۴ و ۶ | [node 11417054143](https://www.openstreetmap.org/node/11417054143) | Schematic name only; location unresolved |

## Line 5 station-by-station name comparison

The user-supplied schematic labels each of the following 13 station names on line 5. IDs are candidate OSM station objects, not coordinates extracted from the schematic. The first 11 also have name-and-position matches against the separate Google My Maps screening. The last two are labeled `schematic_name_only` in the station review: that map has no points for them, and the schematic has no geographic coordinates. Names and schematic order do not establish current operation, stop patterns, through service or entrance access; those remain open for every row. The schematic's publication date and source independence remain unknown.

A further comparison with [Metto’s line 5 station list](https://metto.ir/tehran/lines/5), checked on 2026-12-25, found the same 13 names in the same order, including both stations beyond Golshahr. The list uses the longer name شهید سپهبد قاسم سلیمانی for the last candidate. It cites the [Tehran Metro Graph Data project](https://github.com/mostafa-kheibary/tehran-metro-data); its independence from the other sources is unknown. Metto explicitly says the ordering does not establish direct trains or live service. This is additional name and line-list evidence, not location or operational verification; the two extension candidates retain their existing follow-up status.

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

## Line 6 station-by-station name comparison

The selected OSM line 6 route stops reference the 26 station candidates below, and their names appear on the user-supplied schematic. Seventeen have a line 6 name-and-position match in the first-map screening; nine have schematic name evidence only. Several first-map points for the latter have substantial location discrepancies and remain in the follow-up list. An OSM way, Boostan-e Laleh, is a mapped area rather than a representative coordinate or entrance.

The table follows the schematic from Kohsar toward Shohada-ye Dowlat Abad. The schematic also depicts a construction-marked line 6 interchange at Shohada-ye Hefdah-e Shahrivar and a construction-marked southern extension; these are not among the selected line 6 route-stop candidates below. Its Sarbaz symbol is construction-marked, while a later opening report is recorded below. No conclusion about current status, train service or transfer access follows from the schematic alone; map-source independence and station-to-stop associations also remain unverified.

| Station name | Candidate OSM station object | First-map comparison |
| --- | --- | --- |
| شهید آرمان علی وردی (کوهسار) | [node 13230283736](https://www.openstreetmap.org/node/13230283736) | Schematic name only; location unresolved |
| شهدای کن | [node 14064708967](https://www.openstreetmap.org/node/14064708967) | Line 6 name and position match |
| شهران | [node 14064708968](https://www.openstreetmap.org/node/14064708968) | Line 6 name and position match |
| شهر زیبا | [node 14072135587](https://www.openstreetmap.org/node/14072135587) | Schematic name only; location unresolved |
| آیت الله کاشانی | [node 14064336782](https://www.openstreetmap.org/node/14064336782) | Line 6 name and position match |
| شهید ستاری | [node 14065945232](https://www.openstreetmap.org/node/14065945232) | Schematic name only; location unresolved |
| شهید اشرفی اصفهانی | [node 14072135586](https://www.openstreetmap.org/node/14072135586) | Schematic name only; location unresolved |
| یادگار امام | [node 14072135585](https://www.openstreetmap.org/node/14072135585) | Line 6 name and position match |
| مرزداران | [node 8890549263](https://www.openstreetmap.org/node/8890549263) | Schematic name only; location unresolved |
| شهرک آزمایش | [node 14072135584](https://www.openstreetmap.org/node/14072135584) | Schematic name only; location unresolved |
| دانشگاه تربیت مدرس | [node 5190423568](https://www.openstreetmap.org/node/5190423568) | Line 6 name and position match |
| کارگر | [node 10746895093](https://www.openstreetmap.org/node/10746895093) | Line 6 name and position match |
| بوستان لاله | [way 1169531671](https://www.openstreetmap.org/way/1169531671) | Schematic name only; location unresolved |
| میدان حضرت ولی عصر | [node 10760685493](https://www.openstreetmap.org/node/10760685493) | Line 6 name and position match |
| مریم مقدس (نجات اللهی) | [node 13279314257](https://www.openstreetmap.org/node/13279314257) | Line 6 name and position match |
| شهدای هفتم تیر | [node 5183508081](https://www.openstreetmap.org/node/5183508081) | Line 6 name and position match |
| بهار شیراز | [node 14071125009](https://www.openstreetmap.org/node/14071125009) | Line 6 name and position match |
| سرباز وطن | [node 14060820580](https://www.openstreetmap.org/node/14060820580) | Schematic name only; location unresolved |
| امام حسین | [node 13426743990](https://www.openstreetmap.org/node/13426743990) | Line 6 name and position match |
| میدان شهدا | [node 6390530109](https://www.openstreetmap.org/node/6390530109) | Line 6 name and position match |
| امیرکبیر | [node 8243426038](https://www.openstreetmap.org/node/8243426038) | Line 6 name and position match |
| میدان خراسان | [node 12659430599](https://www.openstreetmap.org/node/12659430599) | Line 6 name and position match |
| شهید رضایی | [node 9149513248](https://www.openstreetmap.org/node/9149513248) | Line 6 name and position match |
| بعثت | [node 6444462277](https://www.openstreetmap.org/node/6444462277) | Line 6 name and position match |
| کیان شهر | [node 8273593826](https://www.openstreetmap.org/node/8273593826) | Line 6 name and position match |
| شهدای دولت آباد | [node 6390530105](https://www.openstreetmap.org/node/6390530105) | Schematic name only; location unresolved |

## Line 7 station-by-station name comparison

The selected OSM line 7 route stops reference the 22 station candidates below, and their names appear on the user-supplied schematic. Fourteen have a line 7 name-and-position match in the first-map screening; eight have schematic name evidence only. The first-map location discrepancies for those eight remain on the follow-up list. The mapped ways for Towhid and Beryanak represent station areas; their boundary vertices are not station entrances or representative coordinates.

The table follows the schematic from Meydan-e Ketab toward Varzeshgah-e Takhti. The schematic marks Takhti as under construction, while a later opening report is recorded below. It also depicts the line 6 side of the Shohada-ye Hefdah-e Shahrivar interchange with construction styling. Neither the schematic nor historical opening reports establish current operation, transfer access or train service. The two maps' source independence and the OSM stop-to-station associations remain unverified.

| Station name | Candidate OSM station object | First-map comparison |
| --- | --- | --- |
| میدان کتاب | [node 14075284477](https://www.openstreetmap.org/node/14075284477) | Line 7 name and position match |
| شهید دادمان | [node 14075284476](https://www.openstreetmap.org/node/14075284476) | Line 7 name and position match |
| میدان صنعت | [node 14075284475](https://www.openstreetmap.org/node/14075284475) | Line 7 name and position match |
| برج میلاد تهران | [node 12157511978](https://www.openstreetmap.org/node/12157511978) | Line 7 name and position match |
| بوستان گفتگو | [node 14075284474](https://www.openstreetmap.org/node/14075284474) | Schematic name only; location unresolved |
| دانشگاه تربیت مدرس | [node 5190423568](https://www.openstreetmap.org/node/5190423568) | Line 7 name and position match |
| مدافعان سلامت | [node 14075053790](https://www.openstreetmap.org/node/14075053790) | Schematic name only; first-map old-name location unresolved |
| توحید | [way 671794339](https://www.openstreetmap.org/way/671794339) | Line 7 name and stop-position match |
| شهید نواب صفوی | [node 5165422503](https://www.openstreetmap.org/node/5165422503) | Line 7 name and position match |
| رودکی | [node 5165422504](https://www.openstreetmap.org/node/5165422504) | Line 7 name and position match |
| کمیل | [node 5190423570](https://www.openstreetmap.org/node/5190423570) | Line 7 name and position match |
| بریانک | [way 678594658](https://www.openstreetmap.org/way/678594658) | Schematic name only; location unresolved |
| هلال احمر | [node 3784645954](https://www.openstreetmap.org/node/3784645954) | Schematic name only; location unresolved |
| مهدیه | [node 11417020371](https://www.openstreetmap.org/node/11417020371) | Line 7 name and position match |
| میدان محمدیه | [node 6737096941](https://www.openstreetmap.org/node/6737096941) | Line 7 name and position match |
| مولوی | [node 14071125007](https://www.openstreetmap.org/node/14071125007) | Line 7 name and position match |
| میدان قیام | [node 14059862414](https://www.openstreetmap.org/node/14059862414) | Line 7 name and position match |
| شهدای هفده شهریور | [node 13284688255](https://www.openstreetmap.org/node/13284688255) | Line 7 name and position match |
| چهل تن دولاب | [node 14059828792](https://www.openstreetmap.org/node/14059828792) | Schematic name only; first-map name and location unresolved |
| آهنگ | [node 14075125225](https://www.openstreetmap.org/node/14075125225) | Schematic name only; location unresolved |
| بسیج | [node 11750922029](https://www.openstreetmap.org/node/11750922029) | Schematic name only; location unresolved |
| ورزشگاه تختی | [node 13817588094](https://www.openstreetmap.org/node/13817588094) | Schematic name only; location unresolved |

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
