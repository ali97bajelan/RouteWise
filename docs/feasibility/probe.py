#!/usr/bin/env python3
"""Exploratory Valhalla probe. Coordinates are not verified entrances or barriers."""
import datetime, json, pathlib, time, urllib.parse, urllib.request

BASE = 'https://valhalla1.openstreetmap.de'
CASES = {
    'central_short': [(35.7000, 51.4000), (35.7010, 51.4010)],
    'central_candidate_station': [(35.6990, 51.3880), (35.7005, 51.3895)],
    'expressway_candidate': [(35.7310, 51.4020), (35.7310, 51.4080)],
}

def request(action, payload):
    url = BASE + '/' + action + '?' + urllib.parse.urlencode({'json': json.dumps(payload, separators=(',', ':'))})
    req = urllib.request.Request(url, headers={'User-Agent': 'RouteWise-feasibility-research/0.1', 'X-Client-Id': 'RouteWise-feasibility-research'})
    try:
        with urllib.request.urlopen(req, timeout=30) as response:
            return {'url': url, 'http_status': response.status, 'body': json.loads(response.read())}
    except Exception as error:
        return {'url': url, 'error': str(error)}

out = {'probed_at_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(), 'cases': {}}
for name, (start, end) in CASES.items():
    payload = {'locations': [{'lat': start[0], 'lon': start[1]}, {'lat': end[0], 'lon': end[1]}], 'costing': 'pedestrian', 'units': 'kilometers'}
    out['cases'][name] = request('route', payload)
    time.sleep(1.2)
start, end = CASES['central_short']
out['matrix'] = request('sources_to_targets', {'sources': [{'lat': start[0], 'lon': start[1]}], 'targets': [{'lat': end[0], 'lon': end[1]}], 'costing': 'pedestrian', 'units': 'kilometers'})
path = pathlib.Path(__file__).with_name('valhalla-responses.json')
path.write_text(json.dumps(out, ensure_ascii=False, indent=2) + '\n')
for name, result in out['cases'].items():
    print(name, result.get('http_status', result.get('error')), result.get('body', {}).get('trip', {}).get('summary'))
print('matrix', out['matrix'].get('http_status', out['matrix'].get('error')), out['matrix'].get('body'))
print('saved', path)
