"""Extract cached station times from the supplied Line 6 workbook."""
import json
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from zipfile import ZipFile

ROOT = Path(__file__).resolve().parents[1]
NS = {"x": "http://schemas.openxmlformats.org/spreadsheetml/2006/main"}
IDS = """kouhsar shohada-ye-kan shahran shahr-e-ziba ayatollah-kashani shahid-sattari shahid-ashrafi-esfahani yadegar-e-imam marzdaran shahrak-e-azmayesh daneshgah-e-tarbiat-modarres karagar bustan-e-laleh meydan-e-hazrat-vali-asr maryam-e-moghaddas shohada-ye-haftom-e-tir bahar-shiraz-khanevadeh-hospital sarbaz imam-hossein meydan-e-shohada amirkabir meydan-e-khorasan shahid-rezaei besat kiyan-shahr shohada-ye-dowlat-abad""".split()
NAMES = ["شهيد آرمان", "شهدای کن", "شهران", "شهرزيبا", "آیت اله کاشانی", "شهيد ستاري", "اشرفي اصفهاني", "يادگار امام", "مرزداران", "شهرك آزمايش", "دانشگاه تربيت مدرس", "كارگر", "بوستان لاله", "ميدان وليعصر (عج)", "مریم مقدس(س)", "شهداي هفتم تير", "بهار شیراز", "سربازوطن", "امام حسين(ع)", "ميدان شهدا", "اميركبير", "میدان خراسان", "شهيد رضايي", "بعثت", "كيانشهر", "دولت آباد"]


def column(index):
    result = ""
    index += 1
    while index:
        index, remainder = divmod(index - 1, 26)
        result = chr(65 + remainder) + result
    return result


def extract(source):
    with ZipFile(source) as book:
        strings = ["".join(t.text or "" for t in si.findall(".//x:t", NS)) for si in ET.fromstring(book.read("xl/sharedStrings.xml"))]
        schedules = []
        for sheet in range(1, 7):
            root = ET.fromstring(book.read(f"xl/worksheets/sheet{sheet}.xml"))
            rows = root.findall(".//x:sheetData/x:row", NS)
            header = 4 if sheet == 1 else 3
            start = 2 if sheet == 1 else 3
            columns = [column(start + 2 * i) for i in range(len(IDS))]

            def cells(row):
                return {re.match(r"[A-Z]+", c.get("r")).group(): c for c in row.findall("x:c", NS)}

            header_cells = cells(next(row for row in rows if int(row.get("r")) == header))
            names = [strings[int(header_cells[col].find("x:v", NS).text)] for col in columns]
            expected = NAMES if sheet <= 3 else NAMES[::-1]
            if [name.replace(" ", "") for name in names] != [name.replace(" ", "") for name in expected]:
                raise ValueError(f"Unexpected station names or order on sheet {sheet}")
            ids = IDS if sheet <= 3 else IDS[::-1]
            trips = []
            for row in rows:
                if int(row.get("r")) <= header:
                    continue
                values = cells(row)
                number = values.get("A" if sheet == 1 else "B")
                if number is None or number.find("x:v", NS) is None:
                    continue
                times = []
                for col in columns:
                    cell = values.get(col)
                    value = cell.find("x:v", NS) if cell is not None else None
                    if cell is None or cell.get("t") in ("s", "e") or value is None or value.text is None:
                        raise ValueError(f"Missing time on sheet {sheet}, row {row.get('r')}, column {col}")
                    times.append(round(float(value.text) * 86400))
                if any(a > b for a, b in zip(times, times[1:])):
                    raise ValueError(f"Non-monotonic trip on sheet {sheet}, row {row.get('r')}")
                trips.append(times)
            schedules.append({"routeId": "tehran:route:line-6-main", "dayType": ["WEEKDAY", "THURSDAY", "HOLIDAY"][(sheet - 1) % 3],
                              "stations": ["tehran:station:" + station for station in ids], "sourceNames": names, "trips": trips})
        return {"source": "User-supplied Line 6 workbook", "schedules": schedules}


if __name__ == "__main__":
    result = extract(Path(sys.argv[1]))
    target = ROOT / "app/src/main/assets/metro/timetables/line-6.json"
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(json.dumps(result, ensure_ascii=False, separators=(",", ":")) + "\n", encoding="utf-8")
    print("Trips:", [len(schedule["trips"]) for schedule in result["schedules"]])
