# Metro coordinate verification checklist

Generated 2026-12-26 from the [map follow-up list](map-station-follow-up.csv) and the OSM research extract. The 32 numbered entries below are **map points**, not necessarily 32 distinct stations. All coordinates are WGS84 decimal degrees in **latitude, longitude** order. OSM references are unverified mapped candidates, not navigation instructions. The extract snapshot is 2026-12-23; see [README](README.md) for source and ODbL attribution.

For each case, retain the **station or platform location** as reference data where identifiable, and record every usable **public entrance coordinate** separately. Use entrances for access-distance calculations and walking routes; station coordinates are not required for those calculations. Missing station coordinates do not block entrance review. If the feature is a planned station, airport terminal, bus stop, or unidentifiable point, describe what exists instead of assigning a metro coordinate. Confirm the name and line from signs or an authoritative source; preserve any former names for search. For interchange cases, identify each line and entrance and confirm whether passengers can transfer. A location alone does not verify current service or entrance access.

Provide each observation as `latitude, longitude`; add the observation date, source or map link, estimated GPS accuracy, and whether the entrance is currently accessible. Use separate entries for each entrance; mark unavailable information `unknown`. No station opening dates are required. Keep any personal location information out of notes.

## Map follow-up cases

On 2026-12-26 the user confirmed verification of all mapped entrances, including those in the linked entrance candidate files and the four Karaj entrances below. The user subsequently explained that this verification was based on their searches and asked that it be used. Individual search sources, observation dates, accuracy, and current public accessibility were not specified and remain unknown unless separately recorded. Unchecked cases remain pending for station identity, service, access, and other unresolved details. Station candidate coordinates remain OSM references. If a case has no identified candidate, the nearest station in the CSV is not an accepted match. For station-area ways, the position below is an associated mapped stop, not an area centroid or entrance. Duplicate airport points are retained to preserve their individual identities.

### 1. خط 1 — ایستگاه مترو واوان

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Status: developing (planned, not yet ready), as reported by the user. Exclude from operational routes until opening is confirmed.
- Issue: 2026 project report describes incomplete construction; nearest Shahr-e Aftab stop is not Vavan. Station and entrance coordinates remain unverified.
- OSM reference: no matching station candidate established; do not use the nearest unrelated stop.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 2. خط 1 — فرودگاه بین المللی امام خمینی

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: airport label may identify airport rather than metro station; separate station-labeled map point matched at 11 m; retain as unresolved map point.
- Candidate: [OSM node 5162855464](https://www.openstreetmap.org/node/5162855464) فرودگاه امام خمینی(ره): `35.4078348, 51.1544783`.
- Entrances accepted by the user (2026-12-26), coordinates from OSM: [7747402610](https://www.openstreetmap.org/node/7747402610) جنوبی `35.4069602, 51.154393`; [13203385610](https://www.openstreetmap.org/node/13203385610) شمالی `35.4085517, 51.1547094`. Observation date, accuracy, and current accessibility: unknown.
- Station observation: `____, ____`; observed on ____; source/accuracy: ____. Airport-label identity remains unresolved.

### 3. خط 3 — ایستگاه مترو نیاوران

- [x] Remove this candidate from the station dataset and operational routes; the user reports it is not developing (2026-12-26).
- Historical context: a past report discussed a proposed line 3 branch. No matching station candidate was established; the nearest Aghdasiyeh stop is a different station.

### 4. خط 3 — ایستگاه مترو باهنر

- [x] Exclude this candidate from the station dataset and operational routes; the user reports the project is stopped (2026-12-26).
- Historical context: a past report identified Shahid Bahonar as a proposed line 3 branch terminus. No matching station candidate was established; the nearest Aghdasiyeh stop is a different station.

### 5. خط 4 — ایستگاه مترو ارم سبز

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: name and line 4 membership supported; map point 183 m from station node and 177 m from line 5 stop but 517 m from line 4 stop; retain line 4 positional discrepancy.
- Candidate: [OSM node 5602579936](https://www.openstreetmap.org/node/5602579936) ارم سبز: `35.7175582, 51.3020416`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 12330887623](https://www.openstreetmap.org/node/12330887623): شقایق جنوبی `35.7184975, 51.3019367`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Line 4 station position remains unresolved and is not required for entrance routing.

### 6. خط 4 — ایستگاه مترو پایانه 1 و 2 فرودگاه مهرآباد‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: terminal 1 and 2 station name supported on line 4; map point 503 m from nearest selected stop; retain location discrepancy.
- Candidate: [OSM node 11417054161](https://www.openstreetmap.org/node/11417054161) فرودگاه مهرآباد ترمینال‌های ۱ و ۲: `35.69316, 51.3251037`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 4558200196](https://www.openstreetmap.org/node/4558200196): فرودگاه مهرآباد ترمینال‌های ۱ و ۲ `35.692142, 51.3225685`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point identity and location remain unresolved; station coordinates are not required for entrance routing.

### 7. خط 4 — ایستگاه مترو پایانه 4 و 6 فرودگاه مهرآباد

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: terminal 4 and 6 is a distinct station; nearest stop is terminal 1 and 2; named candidate node/11417054143 stop 846 m away; retain discrepancy.
- Candidate: [OSM node 11417054143](https://www.openstreetmap.org/node/11417054143) فرودگاه مهرآباد ترمینال‌های ۴ و ۶: `35.6890644, 51.3304485`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 11417054142](https://www.openstreetmap.org/node/11417054142): فرودگاه مهرآباد ترمینال‌های ۴ و ۶ `35.6885293, 51.3312333`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point identity and location remain unresolved; station coordinates are not required for entrance routing.

### 8. خط 4 — ترمینال 1 و 2 فرودگاه مهراباد

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: terminal 1 and 2 label may be airport feature rather than metro station; nearest selected stop 529 m away; retain identity and location discrepancy.
- Candidate: [OSM node 11417054161](https://www.openstreetmap.org/node/11417054161) فرودگاه مهرآباد ترمینال‌های ۱ و ۲: `35.69316, 51.3251037`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 4558200196](https://www.openstreetmap.org/node/4558200196): فرودگاه مهرآباد ترمینال‌های ۱ و ۲ `35.692142, 51.3225685`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point identity and location remain unresolved; station coordinates are not required for entrance routing.

### 9. خط 4 — ترمینال 4 و 6 فرودگاه مهراباد

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: label may be airport feature; nearest stop is terminal 1 and 2; named terminal 4 and 6 candidate node/11417054143 stop 868 m away; retain discrepancy.
- Candidate: [OSM node 11417054143](https://www.openstreetmap.org/node/11417054143) فرودگاه مهرآباد ترمینال‌های ۴ و ۶: `35.6890644, 51.3304485`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 11417054142](https://www.openstreetmap.org/node/11417054142): فرودگاه مهرآباد ترمینال‌های ۴ و ۶ `35.6885293, 51.3312333`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point identity and location remain unresolved; station coordinates are not required for entrance routing.

### 10. خط 6 — ایستگاه مترو حضرت عبدالعظیم

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Status: developing, as reported by the user (2026-12-26); exclude from operational routes until opening is confirmed.
- Issue: line 6 southern extension station project; nearest Shohada-ye Dowlat Abad stop is a different station; exact map identity and entrance coordinates remain unconfirmed.
- OSM reference: no matching station candidate established; do not use the nearest unrelated stop.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 11. خط 6 — ایستگاه مترو ابن بابویه

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Status: developing, as reported by the user (2026-12-26); exclude from operational routes until opening is confirmed.
- Issue: southern extension project station; nearest selected Dowlat Abad stop is a different station; map identity and entrance coordinates remain unconfirmed.
- OSM reference: no matching station candidate established; do not use the nearest unrelated stop.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 12. خط 6 — ایستگاه مترو دولت آباد

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: name corresponds to Shohada-ye Dowlat Abad candidate; map point is 1573 m from its selected stop; retain location discrepancy.
- Candidate: [OSM node 6390530105](https://www.openstreetmap.org/node/6390530105) شهدای دولت آباد: `35.6188159, 51.4641433`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 13229844901](https://www.openstreetmap.org/node/13229844901): شهدای دولت آباد `35.6186035, 51.4640768`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point location remains unresolved.

### 13. خط 6 — ایستگاه مترو شهدای هفده شهریور

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Correction from the user (2026-12-26): line 6 access is still developing. Do not model a passenger transfer between lines 6 and 7 here until its opening is confirmed. The line 7 station is a separate operational-status question; the exact line 6 stop position remains unresolved.
- Candidate: [OSM node 13284688255](https://www.openstreetmap.org/node/13284688255) شهدای هفده شهریور: `35.6684763, 51.44578`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 13207638758](https://www.openstreetmap.org/node/13207638758): شمال غربی `35.6685845, 51.4456098`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____.

### 14. خط 6 — ایستگاه مترو چشمه علی

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Status: developing, as reported by the user (2026-12-26); exclude from operational routes until opening is confirmed.
- Issue: southern extension project station; nearest selected Dowlat Abad stop is a different station; map identity and entrance coordinates remain unconfirmed.
- OSM reference: no matching station candidate established; do not use the nearest unrelated stop.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 15. خط 6 — ایستگاه مترو سرباز‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: Sarbaz is shortened name of Sarbaz-e Vatan line 6 station; 300 m to its selected stop exceeds matching threshold; retain location discrepancy.
- Candidate: [OSM node 14060820580](https://www.openstreetmap.org/node/14060820580) سرباز وطن: `35.7090614, 51.4429982`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 13474982012](https://www.openstreetmap.org/node/13474982012): ورودی ایستگاه متروی سرباز وطن `35.7090054, 51.4431244`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point location remains unresolved.

### 16. خط 6 — ایستگاه مترو بوستان لاله‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 6 name supported; map point 363 m from mapped entrance node/10746895092; station way is an area; retain location discrepancy.
- Candidate: [OSM way 1169531671](https://www.openstreetmap.org/way/1169531671) بوستان لاله; associated stop 3853324397: `35.708284, 51.3952006`.
- Entrance accepted by the user (2026-12-26), coordinate from [OSM node 10746895092](https://www.openstreetmap.org/node/10746895092): بوستان لاله `35.7085883, 51.3950759`. Observation date, accuracy, and current accessibility: unknown.
- Station reference: `____, ____`; observed on ____; source/accuracy: ____. Map-point location remains unresolved.

### 17. خط 6 — ایستگاه مترو شهرک آزمایش

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 6 name supported; map point 400 m from mapped entrance node/13229504955; retain location discrepancy.
- Candidate: [OSM node 14072135584](https://www.openstreetmap.org/node/14072135584) شهرک آزمایش: `35.731696, 51.3705445`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [13229504955](https://www.openstreetmap.org/node/13229504955) شهرک آزمایش `35.7316404, 51.3715661`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 18. خط 6 — ایستگاه مترو مرزداران

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 6 name supported; nearest of two mapped entrance candidates node/13229146928 is 206 m from map point; retain location discrepancy.
- Candidate: [OSM node 8890549263](https://www.openstreetmap.org/node/8890549263) مرزداران: `35.7344246, 51.3594728`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [8906980008](https://www.openstreetmap.org/node/8906980008) سرسبز شمالی `35.7345863, 51.3593647`; [13229146928](https://www.openstreetmap.org/node/13229146928) تات `35.7341389, 51.3597724`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 19. خط 6 — ایستگاه مترو اشرفی اصفهانی

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 6 name supported; nearest of two mapped entrance candidates node/6694194498 is 214 m from map point; retain location discrepancy.
- Candidate: [OSM node 14072135586](https://www.openstreetmap.org/node/14072135586) شهید اشرفی اصفهانی: `35.7362612, 51.3310699`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [6694194498](https://www.openstreetmap.org/node/6694194498) جنوبی `35.7359473, 51.3317671`; [13228373011](https://www.openstreetmap.org/node/13228373011) شمالی `35.7363912, 51.3302265`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 20. خط 6 — ایستگاه مترو شهید ستاری

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 6 name supported; nearest of two mapped entrance candidates node/13208293349 is 591 m from map point; retain location discrepancy.
- Candidate: [OSM node 14065945232](https://www.openstreetmap.org/node/14065945232) شهید ستاری: `35.7369035, 51.3199597`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [12167854848](https://www.openstreetmap.org/node/12167854848) حکیم شرق `35.7367364, 51.3199844`; [13208293349](https://www.openstreetmap.org/node/13208293349) حکیم غرب `35.7375777, 51.3199027`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 21. خط 6 — ایستگاه مترو شهرزیبا

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: nearest stop is different station Shahran; named candidate node/14072135587 stop 744 m and mapped entrance node/11263536541 693 m from map point; retain discrepancy.
- Candidate: [OSM node 14072135587](https://www.openstreetmap.org/node/14072135587) شهر زیبا: `35.7457, 51.2947953`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [11263536541](https://www.openstreetmap.org/node/11263536541) شهر زیبا `35.7459092, 51.2942485`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 22. خط 6 — پایانه مترو شهدای کن (سولقان)‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- The user confirmed on 2026-12-26 that Shohada-ye Kan and Shahid Arman Alivardi are two separate stations; do not merge them.
- Issue: label names Shohada-ye Kan and Solqan but nearest stop is Kohsar; named Shohada-ye Kan stop is 1333 m away. The original map point's identity remains unresolved.
- Candidate: [OSM node 14064708967](https://www.openstreetmap.org/node/14064708967) شهدای کن: `35.7632069, 51.2839263`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [11468172630](https://www.openstreetmap.org/node/11468172630) غربی `35.7633075, 51.2838086`; [11932470420](https://www.openstreetmap.org/node/11932470420) شرقی `35.7634208, 51.2842503`.
- Candidate: [OSM node 13230283736](https://www.openstreetmap.org/node/13230283736) شهید آرمان علی وردی: `35.7705521, 51.2790018`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [11263536546](https://www.openstreetmap.org/node/11263536546) آرمان علی وردی `35.7707049, 51.2791997`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 23. خط 7 — پایانه مترو ورزشگاه تختی‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: name corresponds to line 7 station; map point 98 m from mapped entrance node/13817588095 but 389 m from selected stop; retain for entrance and location review.
- Candidate: [OSM node 13817588094](https://www.openstreetmap.org/node/13817588094) ورزشگاه تختی: `35.6645811, 51.5106479`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [13817588095](https://www.openstreetmap.org/node/13817588095) ایستگاه مترو ورزشگاه تختی `35.6664427, 51.5079978`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 24. خط 7 — ایستگاه مترو بسیج

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 7 name supported; closest mapped entrance node/5183499958 is 236 m from map point; retain discrepancy.
- Candidate: [OSM node 11750922029](https://www.openstreetmap.org/node/11750922029) بسیج: `35.6665024, 51.4900285`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [5183499958](https://www.openstreetmap.org/node/5183499958) بسیج `35.6665645, 51.4899239`; [8479037611](https://www.openstreetmap.org/node/8479037611) پارک بسیج `35.6674121, 51.4895605`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 25. خط 7 — ایستگاه مترو میدان شهید محلاتی‎

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- The user confirmed on 2026-12-26 that Meydan-e Shahid Mahallati and Chehel Tan Doulab refer to the same station; retain both names for search.
- Issue: mapped entrance node/13207646161 is 347 m from the original map point; the map-point location remains unresolved.
- Candidate: [OSM node 14059828792](https://www.openstreetmap.org/node/14059828792) چهل تن دولاب: `35.6680357, 51.4624707`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [13207646161](https://www.openstreetmap.org/node/13207646161) آل آقا `35.6678686, 51.462454`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 26. خط 7 — ایستگاه مترو مخبر

- [x] Exclude this metro station candidate; the user reports there is no station with this name (2026-12-26).
- Context: the name also appears as a BRT line 2 stop. The nearest metro stop, Shohada-ye Hefdah-e Shahrivar, is a different station and must not be substituted.

### 27. خط 7 — ایستگاه مترو آهنگ

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 7 name supported; map point 575 m from mapped entrance node/9266851430; retain location discrepancy.
- Candidate: [OSM node 14075125225](https://www.openstreetmap.org/node/14075125225) آهنگ: `35.6692338, 51.47217`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [9266851430](https://www.openstreetmap.org/node/9266851430) آهنگ `35.6693123, 51.4737026`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 28. خط 7 — ایستگاه مترو وحدت اسلامی

- [x] Exclude this metro station candidate; the user reports there is no metro station with this name (2026-12-26).
- Context: the name also appears as a BRT line 2 stop. The nearest metro stop, Mahdiyeh, is a different station and must not be substituted.

### 29. خط 7 — ایستگاه مترو هلال احمر

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: nearest stop is different station Beryanak; named candidate node/3784645954 stop 552 m and closest mapped entrance node/13423300360 528 m from map point; retain discrepancy.
- Candidate: [OSM node 3784645954](https://www.openstreetmap.org/node/3784645954) هلال احمر: `35.6677664, 51.3871142`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [6326965069](https://www.openstreetmap.org/node/6326965069) شمالی `35.6679998, 51.3875746`; [13423300360](https://www.openstreetmap.org/node/13423300360) جنوبی `35.6678232, 51.3867689`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 30. خط 7 — ایستگاه مترو بریانک

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 7 name supported; map point 442 m from mapped entrance node/5156504221; station way is an area; retain location discrepancy.
- Candidate: [OSM way 678594658](https://www.openstreetmap.org/way/678594658) بریانک; associated stop 4981028494: `35.673067, 51.3808527`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [5156504221](https://www.openstreetmap.org/node/5156504221) unnamed `35.6732062, 51.3808062`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 31. خط 7 — ایستگاه مترو باقرخان

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: Baqerkhan is former name of Modafean-e Salamat; retain searchable alias; nearest mapped entrance node/9366193868 is 388 m from map point; location unresolved.
- Candidate: [OSM node 14075053790](https://www.openstreetmap.org/node/14075053790) مدافعان سلامت: `35.7061376, 51.3776661`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [9025939362](https://www.openstreetmap.org/node/9025939362) دانشکده پرستاری و مامایی `35.7063508, 51.3778845`; [9366193868](https://www.openstreetmap.org/node/9366193868) ستارخان `35.706461, 51.3773313`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

### 32. خط 7 — ایستگاه مترو بوستان گفتگو

- [ ] Identify the actual feature and verify its public entrance coordinates and access.
- Issue: line 7 name supported; map point 314 m from mapped entrance node/9025939361; retain location discrepancy.
- Candidate: [OSM node 14075284474](https://www.openstreetmap.org/node/14075284474) بوستان گفتگو: `35.7319611, 51.383031`.
- Mapped entrances accepted by the user (2026-12-26; OSM coordinates): [9025939361](https://www.openstreetmap.org/node/9025939361) نمایشگاه شهرداری تهران `35.7326789, 51.3827152`.
- Verified observation: station `____, ____`; entrance(s) `____, ____`; observed on ____; source/accuracy/access: ____.

## Source and table checks — 2026-12-26

These checks supplement the user's searched entrance verification. They concern station or project status and do not independently verify entrance coordinates, GPS accuracy, present access, schedules, or redistribution rights. Reports describe their stated dates, not necessarily conditions today; keep the remaining checkboxes open.

- **Internal entrance-table consistency:** grouped the entrance IDs and WGS84 coordinates in [station-entrance-review.csv](station-entrance-review.csv), [additional-station-entrance-review.csv](additional-station-entrance-review.csv), and [station-way-entrance-candidates.csv](station-way-entrance-candidates.csv). All 264 distinct IDs had finite, in-range coordinates and no conflicting coordinate across those files. One ID, [14118531905](https://www.openstreetmap.org/node/14118531905), appeared against both station nodes [13127975089](https://www.openstreetmap.org/node/13127975089) (Shahid Soltani) and [5607263132](https://www.openstreetmap.org/node/5607263132) (Karaj); the user identified these as the same interchange. This check does not validate their real-world position, access, or every possible station-to-entrance link and does not cover entrances absent from these three files.
- **Karaj line 2:** a [report dated 1404/06/15](https://taranews.ir/26804/%D8%A2%D8%BA%D8%A7%D8%B2-%D8%A8%D9%87%D8%B1%D9%87%D8%A8%D8%B1%D8%AF%D8%A7%D8%B1%DB%8C-%D8%A2%D8%B2%D9%85%D8%A7%DB%8C%D8%B4%DB%8C-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D8%B4%D9%87%DB%8C/) quotes the Karaj rail authority head identifying Karaj (Shahid Soltani), Chaharrah Taleghani, Rajaei Shahr and 45 Metri Golshahr in initial service, with limited trial operation at the time. A [1405/02/07 report](https://www.tasnimnews.ir/fa/news/1405/02/07/3576425/%D9%BE%DB%8C%D8%B4%D8%B1%D9%81%D8%AA-70-%D8%AF%D8%B1%D8%B5%D8%AF%DB%8C-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%DB%8C%D8%A7%D9%86%D8%AC%D8%A7%D8%AF%D9%87-%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%DA%A9%D8%B1%D8%AC) quotes a council spokesperson describing the Soltani extension in operation but full commercial service as incomplete. A [1404/06/16 report](https://ravaj24.ir/%D9%85%D8%AA%D8%B1%D9%88%DB%8C-%DA%A9%D8%B1%D8%AC-%D9%88-%D8%AA%D9%87%D8%B1%D8%A7%D9%86-%D8%A8%D9%87-%D9%87%D9%85-%D9%85%D8%AA%D8%B5%D9%84-%D8%B4%D8%AF/) identifies Soltani as the line 5 connection. These support the user's station and interchange reports, not present headways, entrance access, exact stop order, transfer times, or geometry.
- **Vavan (case 1):** [Tasnim, 1405/08/19](https://www.tasnimnews.ir/fa/news/1405/08/19/3744718/%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AA%D8%B1%D9%88-%D9%88%D8%A7%D9%88%D8%A7%D9%86-15-%D8%B3%D8%A7%D9%84-%D8%A7%D9%86%D8%AA%D8%B8%D8%A7%D8%B1-10-%D8%AF%D8%B1%D8%B5%D8%AF-%D9%BE%DB%8C%D8%B4%D8%B1%D9%81%D8%AA) describes an unfinished station and unresolved access infrastructure. This supports exclusion pending opening confirmation; no entrance coordinate follows from the report.
- **Chahardangeh:** [Tasnim, 1405/09/04](https://www.tasnimnews.ir/fa/news/1405/09/04/3757432/%D9%BE%DB%8C%D8%B4%D8%B1%D9%81%D8%AA-65-%D8%AF%D8%B1%D8%B5%D8%AF%DB%8C-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D9%85%D8%AA%D8%B1%D9%88-%DA%86%D9%87%D8%A7%D8%B1%D8%AF%D8%A7%D9%86%DA%AF%D9%87) reports the station project as incomplete. This supports exclusion pending opening confirmation; it does not locate a public entrance.
- **Shohada-ye Hefdah-e Shahrivar (case 13):** the user corrected their earlier transfer confirmation on 2026-12-26 and reports line 6 access still developing. A [1405/08/17 report quoting the project lead](https://iraniannew.com/news/%D9%85%D8%AD%D9%85%D8%AF-%DB%8C%D8%A7%D8%B4%D8%A7%D8%B1-%D9%84%D8%B7%D9%81%DB%8C-%D9%81%D8%A7%D8%B2-%D9%86%D8%AE%D8%B3%D8%AA-%D8%A7%DB%8C%D8%B3%D8%AA%DA%AF%D8%A7%D9%87-%D8%AA%D9%82%D8%A7%D8%B7%D8%B9%DB%8C-%DB%B1%DB%B7-%D8%B4%D9%87%D8%B1%DB%8C%D9%88%D8%B1-%D8%AA%D8%A7-%D9%BE%D8%A7%DB%8C%D8%A7%D9%86-%D8%B3%D8%A7%D9%84-%D8%A2%D9%85%D8%A7%D8%AF%D9%87-%D8%A8%D9%87%D8%B1%D9%87%D8%A8%D8%B1%D8%AF%D8%A7%D8%B1%DB%8C-%D9%85%DB%8C%D8%B4%D9%88%D8%AF) describes the connection as incomplete, while an [undated third-party listing](https://irangaah.ir/places/transport/tehran/aystgae-mtrv-shohadaye-hfde-shhrivr) describes a transfer. The latter does not establish when that claim was checked. Do not create a line 6–7 transfer from a schematic or listing alone.

## Separately deferred station objects

These five candidates are separate from the 32 map entries above. The user confirmed on 2026-12-26 that Karaj's metro network is in scope, including the four Karaj line 2 candidates below. The user reported all four stations open on 2026-12-26. The entrances below come from the 2026-12-23 OSM extract and were verified by the user on 2026-12-26. The user reports checking entrances through searches; individual sources, observation dates, accuracy, present access, and service patterns remain unknown. Chahardangeh is a separate extension project. Verify present status and entrances before including any in an operational network. A way is an area; use its linked OSM view as a reference rather than treating a boundary vertex as a station coordinate.

- [ ] رجایی‌شهر — [OSM node 11528229167](https://www.openstreetmap.org/node/11528229167) — OSM station node `35.828859, 50.9685367`; open, as reported by the user (2026-12-26); service patterns remain unresolved. Mapped entrance: [OSM node 14114542447](https://www.openstreetmap.org/node/14114542447) `35.8299115, 50.9656888`, linked by the OSM stop area; observation date, accuracy, and current access unknown.
- [ ] شهید سلطانی — [OSM node 13127975089](https://www.openstreetmap.org/node/13127975089) — OSM station node `35.7858826, 51.0059834`; open, as reported by the user (2026-12-26); the user confirmed Shahid Soltani and Tehran line 5 Karaj are the same interchange station; passengers change lines there. Internal transfer details and duration, and service patterns, remain unresolved. Mapped entrance: [OSM node 14118531905](https://www.openstreetmap.org/node/14118531905) `35.787222, 51.0035026`, linked by the OSM stop area; observation date, accuracy, and current access unknown.
- [ ] چهارراه طالقانی — [OSM node 10701601168](https://www.openstreetmap.org/node/10701601168) — OSM station node `35.8221608, 50.9883267`; open, as reported by the user (2026-12-26); service patterns remain unresolved. Mapped entrance: [OSM node 14114428289](https://www.openstreetmap.org/node/14114428289) `35.8225098, 50.9879793`, linked by the OSM stop area; observation date, accuracy, and current access unknown.
- [ ] ۴۵ متری گلشهر — [OSM node 10701601167](https://www.openstreetmap.org/node/10701601167) — OSM station node `35.8367939, 50.9429933`; open, as reported by the user (2026-12-26); service patterns remain unresolved. Mapped entrance: [OSM node 14114242261](https://www.openstreetmap.org/node/14114242261) `35.8372831, 50.9423348`, linked by the OSM stop area; observation date, accuracy, and current access unknown.
- [ ] ایستگاه مترو چهاردانگه — [OSM way 1574727404](https://www.openstreetmap.org/way/1574727404) — developing, as reported by the user (2026-12-26); exclude from operational routes until opening is confirmed. No representative point in the extract; entrance details and network scope remain unresolved. Observation: `____, ____`; entrance `____, ____`; source/date/accuracy: ____.

## Other station and entrance coordinates

The checklist above covers the deferred map points and five unmatched candidates, not all 150 candidate station objects. The remaining mapped station coordinates lack independent verification; the user has verified the mapped entrances as recorded above. Use [station identity review](station-identity-review.csv), [station entrance candidates](station-entrance-review.csv), [additional line 5 entrance candidates](additional-station-entrance-review.csv), and [station-area entrance candidates](station-way-entrance-candidates.csv) to record the same observations for every remaining in-scope station. Do not mark the dataset ready for directions solely because names or coordinates match.

