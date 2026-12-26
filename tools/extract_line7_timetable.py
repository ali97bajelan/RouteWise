"""Extract the supplied Line 7 workbook's cached station times, without recalculation."""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
NS = {"x": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
IDS = """varzeshgah-e-takhti basij ahang chehel-tan-e-doulab shohada-ye-hefdah-e-shahrivar meydan-e-giyam mowlavi meydan-e-mohammadiyeh mahdiyeh helal-ahmar beryanak komeyl roudaki shahid-navab-e-safavi towhid modafean-e-salamat daneshgah-e-tarbiat-modarres boostan-e-goftegou milad-tower meydan-e-sanat shahid-dadman meydan-e-ketab""".split()
SOURCE_NAMES = ["ورزشگاه تختی", "بسيج", "آهنگ", "چهل‌تن دولاب", "شهداي 17شهريور", "ميدان قيام", "مولوي", "ميدان محمديه", "مهديه", "هلال احمر", "بریانک", "كميل", "رودکی", "شهيد نواب صفوي", "توحید", "مدافعان سلامت", "تربيت مدرس", "بوستان گفتگو", "برج ميلاد", "ميدان صنعت", "شهيد دادمان", "ميدان كتاب"]


def extract(source):
    with ZipFile(source) as z:
        strings = ["".join(t.text or "" for t in si.findall(".//x:t", NS)) for si in ET.fromstring(z.read("xl/sharedStrings.xml"))]
        schedules = []
        for sheet in range(1, 7):
            root = ET.fromstring(z.read(f"xl/worksheets/sheet{sheet}.xml"))
            rows = root.findall(".//x:sheetData/x:row", NS)
            header = 2 if sheet == 6 else 3
            cols = [chr(65 + i) if i < 26 else "A" + chr(65 + i - 26) for i in range(3, 46, 2)]
            def cells(row):
                return {re.match(r"[A-Z]+", c.get("r")).group(): c for c in row.findall("x:c", NS)}
            h = cells(next(row for row in rows if int(row.get("r")) == header))
            names = [strings[int(h[c].find("x:v", NS).text)] for c in cols]
            expected_names = SOURCE_NAMES[::-1] if sheet <= 3 else SOURCE_NAMES
            if names != expected_names:
                raise ValueError(f"Unexpected station names or order on sheet {sheet}; review the mapping")
            station_ids = IDS[::-1] if sheet <= 3 else IDS
            trips = []
            for row in rows:
                if int(row.get("r")) <= header:
                    continue
                c = cells(row)
                if "B" not in c or c["B"].find("x:v", NS) is None:
                    continue
                times = []
                for col in cols:
                    cell = c.get(col)
                    value = cell.find("x:v", NS) if cell is not None else None
                    if cell is None or cell.get("t") in ("s", "e") or value is None or value.text is None:
                        raise ValueError(f"Missing time on sheet {sheet}, row {row.get('r')}, column {col}")
                    times.append(round(float(value.text) * 86400))
                if any(a > b for a, b in zip(times, times[1:])):
                    raise ValueError(f"Non-monotonic trip on sheet {sheet}, row {row.get('r')}")
                trips.append(times)
            schedules.append({"routeId": "tehran:route:line-7-main", "dayType": ["WEEKDAY", "THURSDAY", "HOLIDAY"][(sheet - 1) % 3],
                              "stations": ["tehran:station:" + s for s in station_ids],
                              "sourceNames": names, "trips": trips})
        return {"source": "Tehran Metro Bale bot, supplied workbook", "schedules": schedules}


if __name__ == "__main__":
    result = extract(Path(sys.argv[1]))
    target = ROOT / "app/src/main/assets/metro/timetables/line-7.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print("Trips:", [len(s["trips"]) for s in result["schedules"]])
