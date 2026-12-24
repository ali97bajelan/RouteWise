#!/usr/bin/env python3
"""Probe an OSM-tagged entrance, documented bridge crossing, and short walk."""
import datetime
import json
import pathlib
import time
import urllib.parse
import urllib.request

CASES = {
    'saadi_entrance': [(35.6940, 51.4228), (35.6934074, 51.4243224)],
    'tabiat_bridge': [(35.7541002, 51.4186978), (35.7543086, 51.4216967)],
    'short_walk': [(35.7000, 51.4000), (35.7010, 51.4010)],
}
results = {'probed_at_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(), 'cases': {}}
for name, points in CASES.items():
    payload = {'locations': [{'lat': lat, 'lon': lon} for lat, lon in points], 'costing': 'pedestrian', 'units': 'kilometers'}
    url = 'https://valhalla1.openstreetmap.de/route?' + urllib.parse.urlencode({'json': json.dumps(payload, separators=(',', ':'))})
    req = urllib.request.Request(url, headers={'User-Agent': 'RouteWise-feasibility-research/0.1', 'X-Client-Id': 'RouteWise-feasibility-research'})
    try:
        with urllib.request.urlopen(req, timeout=30) as response:
            result = {'url': url, 'http_status': response.status, 'body': json.loads(response.read())}
    except Exception as error:
        result = {'url': url, 'error': str(error)}
    results['cases'][name] = result
    trip = result.get('body', {}).get('trip', {})
    print(name, result.get('http_status', result.get('error')), trip.get('summary'), [m.get('instruction') for leg in trip.get('legs', []) for m in leg.get('maneuvers', [])])
    time.sleep(1.2)
path = pathlib.Path(__file__).with_name('verified-cases-responses.json')
path.write_text(json.dumps(results, ensure_ascii=False, indent=2) + '\n')
print('saved', path)
