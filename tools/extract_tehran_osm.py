#!/usr/bin/env python3
"""Extract research-only OSM metro points; proximity is not entrance verification.

Run with pyosmium 4.4.0: python tools/extract_tehran_osm.py iran.osm.pbf docs/data/tehran-metro-osm
"""
import csv
import datetime
import hashlib
import json
import math
import sys
from pathlib import Path

import osmium

NETWORK = 21175029
BOUNDS = (34.8, 50.5, 36.3, 52.2)  # south, west, north, east; WGS84
RADIUS_METERS = 200


def tags(obj):
    return dict(obj.tags)


def distance_meters(a, b):
    lat1, lat2 = math.radians(a['lat']), math.radians(b['lat'])
    dlat = lat2 - lat1
    dlon = math.radians(b['lon'] - a['lon'])
    h = math.sin(dlat / 2) ** 2 + math.cos(lat1) * math.cos(lat2) * math.sin(dlon / 2) ** 2
    return 12_742_000 * math.asin(math.sqrt(min(1, max(0, h))))


class Relations(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.network = None
        self.masters = {}
        self.routes = {}
        self.stop_areas = []

    def relation(self, obj):
        t = tags(obj)
        members = None
        if obj.id == NETWORK or t.get('type') in ('route_master', 'route') or t.get('public_transport') == 'stop_area':
            members = [(m.type, m.ref, m.role) for m in obj.members]
        if obj.id == NETWORK:
            self.network = members
        elif t.get('type') == 'route_master':
            self.masters[obj.id] = (t, members)
        elif t.get('type') == 'route':
            self.routes[obj.id] = (t, members)
        elif t.get('public_transport') == 'stop_area':
            self.stop_areas.append((obj.id, members))


class Nodes(osmium.SimpleHandler):
    def __init__(self, stop_lines):
        super().__init__()
        self.stop_lines = stop_lines
        self.stations = []
        self.entrances = []
        self.stops = []

    def node(self, node):
        t = tags(node)
        if not node.location.valid():
            return
        lat, lon = node.location.lat, node.location.lon
        in_bounds = BOUNDS[0] <= lat <= BOUNDS[2] and BOUNDS[1] <= lon <= BOUNDS[3]
        record = {'id': node.id, 'lat': lat, 'lon': lon, 'version': node.version,
                  'timestamp': str(node.timestamp), 'tags': t}
        if node.id in self.stop_lines:
            record['lines'] = sorted(self.stop_lines[node.id])
            self.stops.append(record)
        if not in_bounds:
            return
        if t.get('railway') == 'subway_entrance':
            self.entrances.append(record)
        if t.get('railway') in ('station', 'halt') and (t.get('station') == 'subway' or t.get('subway') == 'yes' or 'مترو' in t.get('network', '')):
            self.stations.append(record)


def write_csv(path, fields, rows):
    with path.open('w', encoding='utf-8-sig', newline='') as f:
        writer = csv.DictWriter(f, fieldnames=fields, extrasaction='ignore')
        writer.writeheader()
        writer.writerows(rows)


def flat(node):
    t = node['tags']
    return {'osm_id': node['id'], 'name_fa': t.get('name:fa', t.get('name', '')),
            'name_en': t.get('name:en', ''), 'latitude': node['lat'], 'longitude': node['lon'],
            'osm_version': node['version'], 'osm_timestamp': node['timestamp'],
            'network': t.get('network', ''), 'wheelchair': t.get('wheelchair', ''),
            'lines': ';'.join(node.get('lines', [])), 'osm_url': 'https://www.openstreetmap.org/node/' + str(node['id'])}


def main(pbf, output):
    output.mkdir(parents=True, exist_ok=True)
    reader = osmium.io.Reader(str(pbf), osmium.osm.RELATION)
    relations = Relations()
    osmium.apply(reader, relations)
    reader.close()
    if not relations.network:
        raise RuntimeError('Tehran network relation missing from extract')
    master_ids = [ref for kind, ref, role in relations.network if kind == 'r']
    missing_masters = [ref for ref in master_ids if ref not in relations.masters]
    if missing_masters:
        raise RuntimeError('Missing route masters: ' + str(missing_masters))
    route_lines = {}
    for master_id in master_ids:
        t, members = relations.masters[master_id]
        for kind, ref, role in members:
            if kind == 'r':
                route_lines[ref] = t.get('ref', str(master_id))
    missing_routes = sorted(set(route_lines) - relations.routes.keys())
    if missing_routes:
        raise RuntimeError('Missing route relations: ' + str(missing_routes))
    stop_lines = {}
    for route_id, line in route_lines.items():
        for kind, ref, role in relations.routes[route_id][1]:
            if kind == 'n' and role.startswith('stop'):
                stop_lines.setdefault(ref, set()).add(line)
    node_reader = osmium.io.Reader(str(pbf), osmium.osm.NODE)
    nodes = Nodes(stop_lines)
    osmium.apply(node_reader, osmium.filter.KeyFilter('railway', 'public_transport'), nodes)
    node_reader.close()
    missing_stops = sorted(set(stop_lines) - {node['id'] for node in nodes.stops})
    if missing_stops:
        raise RuntimeError('Route stop nodes missing or without expected tags: ' + str(missing_stops))
    stations = sorted(nodes.stations, key=lambda x: (x['tags'].get('name:fa', x['tags'].get('name', '')), x['id']))
    entrances = sorted(nodes.entrances, key=lambda x: x['id'])
    stops = sorted(nodes.stops, key=lambda x: x['id'])
    fields = ['osm_id', 'name_fa', 'name_en', 'latitude', 'longitude', 'lines', 'network', 'wheelchair', 'osm_version', 'osm_timestamp', 'osm_url']
    write_csv(output / 'station-nodes.csv', fields, map(flat, stations))
    write_csv(output / 'route-stop-nodes.csv', fields, map(flat, stops))
    write_csv(output / 'entrance-nodes.csv', fields, map(flat, entrances))
    # Keep every nearby pairing, not only the nearest; none is a verified connection.
    candidates = []
    for entrance in entrances:
        for station in stations:
            distance = distance_meters(entrance, station)
            if distance <= RADIUS_METERS:
                candidates.append({'entrance_osm_id': entrance['id'], 'station_osm_id': station['id'],
                                   'distance_meters': round(distance, 1), 'association': 'proximity_only_unverified'})
    write_csv(output / 'entrance-station-candidates.csv', ['entrance_osm_id', 'station_osm_id', 'distance_meters', 'association'], candidates)
    # Relations are evidence of mapped grouping, not proof of real-world access.
    station_ids = {n['id'] for n in stations}
    entrance_ids = {n['id'] for n in entrances}
    memberships = []
    for relation_id, members in relations.stop_areas:
        node_ids = {ref for kind, ref, role in members if kind == 'n'}
        for station_id in sorted(node_ids & station_ids):
            for entrance_id in sorted(node_ids & entrance_ids):
                memberships.append({'stop_area_relation_id': relation_id, 'station_osm_id': station_id,
                                    'entrance_osm_id': entrance_id, 'association': 'shared_osm_stop_area_unverified'})
    write_csv(output / 'shared-stop-area-links.csv', ['stop_area_relation_id', 'station_osm_id', 'entrance_osm_id', 'association'], memberships)
    # A review table joins coordinates without declaring proximity or a mapped relation authoritative.
    entrance_by_id = {n['id']: n for n in entrances}
    evidence = {}
    for item in candidates:
        key = (item['station_osm_id'], item['entrance_osm_id'])
        evidence.setdefault(key, set()).add('within_200m_unverified')
    for item in memberships:
        key = (item['station_osm_id'], item['entrance_osm_id'])
        evidence.setdefault(key, set()).add('shared_stop_area_unverified')
    review_rows = []
    for station in stations:
        station_pairs = sorted((gate_id, labels) for (station_id, gate_id), labels in evidence.items() if station_id == station['id'])
        for gate_id, labels in station_pairs or [(None, set())]:
            gate = entrance_by_id.get(gate_id)
            review_rows.append({
                'station_osm_id': station['id'], 'station_name_fa': flat(station)['name_fa'],
                'station_name_en': flat(station)['name_en'], 'station_latitude': station['lat'],
                'station_longitude': station['lon'], 'entrance_osm_id': gate_id or '',
                'entrance_name_fa': flat(gate)['name_fa'] if gate else '',
                'entrance_name_en': flat(gate)['name_en'] if gate else '',
                'entrance_latitude': gate['lat'] if gate else '', 'entrance_longitude': gate['lon'] if gate else '',
                'distance_meters': round(distance_meters(station, gate), 1) if gate else '',
                'association_evidence': ';'.join(sorted(labels)) if gate else 'no_tagged_candidate_included',
            })
    review_fields = ['station_osm_id', 'station_name_fa', 'station_name_en', 'station_latitude', 'station_longitude',
                     'entrance_osm_id', 'entrance_name_fa', 'entrance_name_en', 'entrance_latitude',
                     'entrance_longitude', 'distance_meters', 'association_evidence']
    write_csv(output / 'station-entrance-review.csv', review_fields, review_rows)
    checksum = hashlib.sha256()
    with pbf.open('rb') as f:
        for block in iter(lambda: f.read(1024 * 1024), b''):
            checksum.update(block)
    reader = osmium.io.Reader(str(pbf))
    snapshot = reader.header().get('osmosis_replication_timestamp')
    reader.close()
    metadata = {'source': 'https://download.geofabrik.de/asia/iran/iran-latest.osm.pbf',
                'attribution': '© OpenStreetMap contributors', 'license': 'https://www.openstreetmap.org/copyright',
                'source_replication_timestamp_utc': snapshot, 'source_sha256': checksum.hexdigest(),
                'generated_at_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
                'network_relation_id': NETWORK, 'bounding_box_south_west_north_east': BOUNDS,
                'proximity_radius_meters': RADIUS_METERS, 'station_node_count': len(stations),
                'route_stop_node_count': len(stops), 'entrance_node_count': len(entrances),
                'proximity_candidate_count': len(candidates), 'shared_stop_area_link_count': len(memberships),
                'warnings': ['Research only: not a complete or verified operational station inventory.',
                             'Stop positions may represent platforms or tracks and can duplicate physical stations.',
                             'Station ways and relations are excluded; entrances without this tag are excluded.',
                             'Proximity and mapped stop-area membership do not establish verified access.']}
    (output / 'metadata.json').write_text(json.dumps(metadata, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(metadata, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('usage: extract_tehran_osm.py INPUT.osm.pbf OUTPUT_DIRECTORY')
    main(Path(sys.argv[1]), Path(sys.argv[2]))
