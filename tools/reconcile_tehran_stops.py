#!/usr/bin/env python3
"""Generate review candidates linking OSM route stops to station objects, not verified stations."""
import csv
import datetime
import hashlib
import json
import sys
from pathlib import Path

import osmium

from extract_tehran_osm import Relations, distance_meters, write_csv

RADIUS_METERS = 200


def read_csv(path):
    with path.open(encoding='utf-8-sig', newline='') as file:
        return list(csv.DictReader(file))


def checksum(path):
    result = hashlib.sha256()
    with path.open('rb') as file:
        for block in iter(lambda: file.read(1024 * 1024), b''):
            result.update(block)
    return result.hexdigest()


class SourceObjects(osmium.SimpleHandler):
    def __init__(self, node_ids, way_ids):
        super().__init__()
        self.node_ids = node_ids
        self.way_ids = way_ids
        self.nodes = {}
        self.ways = {}

    def node(self, obj):
        if obj.id in self.node_ids and obj.location.valid():
            self.nodes[obj.id] = (obj.location.lat, obj.location.lon, obj.version, dict(obj.tags))

    def way(self, obj):
        if obj.id in self.way_ids:
            self.ways[obj.id] = (obj.version, [node.ref for node in obj.nodes], dict(obj.tags))


class AdditionalStationNodes(osmium.SimpleHandler):
    def __init__(self, ids):
        super().__init__()
        self.ids = ids
        self.nodes = []

    def node(self, obj):
        if obj.id not in self.ids or not obj.location.valid():
            return
        t = dict(obj.tags)
        if t.get('railway') not in ('station', 'halt'):
            return
        self.nodes.append({
            'osm_id': str(obj.id), 'name_fa': t.get('name:fa', t.get('name', '')),
            'name_en': t.get('name:en', ''), 'latitude': str(obj.location.lat),
            'longitude': str(obj.location.lon), 'osm_version': str(obj.version),
            'osm_timestamp': str(obj.timestamp), 'station_tag': t.get('station', ''),
            'network': t.get('network', ''), 'osm_url': f'https://www.openstreetmap.org/node/{obj.id}',
        })


class StopAreas(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.areas = []

    def relation(self, obj):
        if obj.tags.get('public_transport') == 'stop_area':
            self.areas.append((obj.id, [(m.type, m.ref) for m in obj.members]))


def main(pbf, data):
    metadata = json.loads((data / 'metadata.json').read_text(encoding='utf-8'))
    area_metadata = json.loads((data / 'station-area-metadata.json').read_text(encoding='utf-8'))
    digest = checksum(pbf)
    if digest != metadata['source_sha256'] or digest != area_metadata['source_sha256']:
        raise ValueError('Source PBF does not match the existing station and area inventories')
    stops = read_csv(data / 'route-stop-nodes.csv')
    nodes = read_csv(data / 'station-nodes.csv')
    entrances = read_csv(data / 'entrance-nodes.csv')
    ways = read_csv(data / 'station-ways.csv')
    vertices = read_csv(data / 'station-way-vertices.csv')
    for label, objects, key in [('stop', stops, 'osm_id'), ('station node', nodes, 'osm_id'), ('entrance', entrances, 'osm_id'), ('station way', ways, 'osm_way_id')]:
        if len({item[key] for item in objects}) != len(objects):
            raise ValueError('Duplicate ' + label + ' ID')
    way_vertices = {}
    for row in vertices:
        way_vertices.setdefault(int(row['osm_way_id']), []).append(row)
    way_ids = {int(row['osm_way_id']) for row in ways}
    if set(way_vertices) != way_ids:
        raise ValueError('Station ways and vertex references do not match')
    node_ids = {int(row['osm_id']) for row in stops + nodes + entrances} | {int(row['osm_node_id']) for row in vertices}
    source = SourceObjects(node_ids, way_ids)
    reader = osmium.io.Reader(str(pbf), osmium.osm.NODE | osmium.osm.WAY)
    osmium.apply(reader, osmium.filter.IdFilter(node_ids | way_ids), source)
    reader.close()
    if set(source.nodes) != node_ids or set(source.ways) != way_ids:
        raise ValueError('Missing source nodes or ways in PBF')
    for row in stops + nodes + entrances:
        lat, lon, version, tags = source.nodes[int(row['osm_id'])]
        if ((lat, lon, version) != (float(row['latitude']), float(row['longitude']), int(row['osm_version']))
                or row['name_fa'] != tags.get('name:fa', tags.get('name', ''))
                or row['name_en'] != tags.get('name:en', '')):
            raise ValueError('Node inventory differs from PBF: ' + row['osm_id'])
    for way in ways:
        way_id = int(way['osm_way_id'])
        rows = way_vertices[way_id]
        if [int(row['vertex_index']) for row in rows] != list(range(len(rows))):
            raise ValueError('Way vertices are out of order: ' + str(way_id))
        version, source_ids, tags = source.ways[way_id]
        if (version != int(way['osm_version']) or source_ids != [int(row['osm_node_id']) for row in rows]
                or way['name_fa'] != tags.get('name:fa', tags.get('name', ''))
                or way['name_en'] != tags.get('name:en', '')):
            raise ValueError('Way geometry differs from PBF: ' + str(way_id))
        for row in rows:
            lat, lon, _, _ = source.nodes[int(row['osm_node_id'])]
            if (lat, lon) != (float(row['latitude']), float(row['longitude'])):
                raise ValueError('Way vertex differs from PBF: ' + row['osm_node_id'])

    areas = StopAreas()
    relations = Relations()
    reader = osmium.io.Reader(str(pbf), osmium.osm.RELATION)
    osmium.apply(reader, areas, relations)
    reader.close()
    if not relations.network:
        raise ValueError('Network relation missing from PBF')
    route_lines = {}
    for kind, master_id, _ in relations.network:
        if kind != 'r':
            continue
        if master_id not in relations.masters:
            raise ValueError('Network route master missing from PBF')
        tags, members = relations.masters[master_id]
        for member_kind, route_id, _ in members:
            if member_kind == 'r':
                route_lines[route_id] = tags.get('ref', str(master_id))
    expected_lines = {}
    for route_id, line in route_lines.items():
        if route_id not in relations.routes:
            raise ValueError('Network route missing from PBF')
        for kind, ref, role in relations.routes[route_id][1]:
            if kind == 'n' and role.startswith('stop'):
                expected_lines.setdefault(ref, set()).add(line)
    stop_ids = {int(item['osm_id']) for item in stops}
    if stop_ids != expected_lines.keys():
        raise ValueError('Route stop IDs differ from PBF network membership')
    for stop in stops:
        if stop['lines'] != ';'.join(sorted(expected_lines[int(stop['osm_id'])])):
            raise ValueError('Route stop line references differ from PBF: ' + stop['osm_id'])
    original_station_ids = {int(item['osm_id']) for item in nodes}
    extra_ids = set()
    for _, members in areas.areas:
        area_nodes = {ref for kind, ref in members if kind == 'n'}
        if area_nodes & stop_ids:
            extra_ids.update(area_nodes - original_station_ids - stop_ids)
    extras = AdditionalStationNodes(extra_ids)
    if extra_ids:
        reader = osmium.io.Reader(str(pbf), osmium.osm.NODE)
        osmium.apply(reader, osmium.filter.IdFilter(extra_ids), extras)
        reader.close()
    extras.nodes.sort(key=lambda node: int(node['osm_id']))
    nodes.extend(extras.nodes)
    station_node_ids = {int(item['osm_id']) for item in nodes}
    shared = {}
    for area_id, members in areas.areas:
        node_members = {ref for kind, ref in members if kind == 'n'}
        area_stops = node_members & stop_ids
        targets = [('node', ref) for ref in node_members & station_node_ids]
        targets += [('way', ref) for kind, ref in members if kind == 'w' and ref in way_ids]
        for stop_id in area_stops:
            for target_kind, target_id in targets:
                shared.setdefault((stop_id, target_kind, target_id), set()).add(area_id)

    candidates, summary = [], []
    for stop in stops:
        stop_id = int(stop['osm_id'])
        stop_location = {'lat': float(stop['latitude']), 'lon': float(stop['longitude'])}
        stop_candidates = []
        targets = [('node', node) for node in nodes] + [('way', way) for way in ways]
        for kind, target in targets:
            target_id = int(target['osm_id'] if kind == 'node' else target['osm_way_id'])
            if kind == 'node':
                distance = distance_meters(stop_location, {'lat': float(target['latitude']), 'lon': float(target['longitude'])})
                station_lat, station_lon = target['latitude'], target['longitude']
            else:
                distance = min(distance_meters(stop_location, {'lat': float(vertex['latitude']), 'lon': float(vertex['longitude'])}) for vertex in way_vertices[target_id])
                station_lat, station_lon = '', ''
            area_ids = shared.get((stop_id, kind, target_id), set())
            if not area_ids and distance > RADIUS_METERS:
                continue
            evidence = (['shared_stop_area_unverified'] if area_ids else [])
            if distance <= RADIUS_METERS:
                evidence.append('within_200m_unverified' if kind == 'node' else 'vertex_within_200m_unverified')
            stop_candidates.append({
                'stop_osm_id': stop_id, 'stop_name_fa': stop['name_fa'], 'stop_name_en': stop['name_en'],
                'stop_latitude': stop['latitude'], 'stop_longitude': stop['longitude'], 'mapped_lines': stop['lines'],
                'station_type': kind, 'station_osm_id': target_id, 'station_name_fa': target['name_fa'],
                'station_name_en': target['name_en'], 'station_latitude': station_lat, 'station_longitude': station_lon,
                'distance_meters': round(distance, 1), 'distance_basis': 'station_node' if kind == 'node' else 'nearest_way_vertex',
                'stop_area_ids': ';'.join(str(area_id) for area_id in sorted(area_ids)), 'evidence': ';'.join(evidence),
            })
        stop_candidates.sort(key=lambda row: (0 if row['stop_area_ids'] else 1, row['distance_meters'], row['station_type'], row['station_osm_id']))
        candidates.extend(stop_candidates)
        shared_count = sum(bool(row['stop_area_ids']) for row in stop_candidates)
        summary.append({'stop_osm_id': stop_id, 'stop_name_fa': stop['name_fa'], 'stop_name_en': stop['name_en'],
                        'stop_latitude': stop['latitude'], 'stop_longitude': stop['longitude'], 'mapped_lines': stop['lines'],
                        'candidate_count': len(stop_candidates), 'shared_area_candidate_count': shared_count,
                        'review_status': 'unmatched' if not stop_candidates else 'multiple_candidates' if len(stop_candidates) > 1 else 'single_unverified_candidate'})
    candidate_fields = ['stop_osm_id', 'stop_name_fa', 'stop_name_en', 'stop_latitude', 'stop_longitude', 'mapped_lines',
                        'station_type', 'station_osm_id', 'station_name_fa', 'station_name_en', 'station_latitude', 'station_longitude',
                        'distance_meters', 'distance_basis', 'stop_area_ids', 'evidence']
    summary_fields = ['stop_osm_id', 'stop_name_fa', 'stop_name_en', 'stop_latitude', 'stop_longitude', 'mapped_lines',
                      'candidate_count', 'shared_area_candidate_count', 'review_status']
    extra_fields = ['osm_id', 'name_fa', 'name_en', 'latitude', 'longitude', 'station_tag',
                    'network', 'osm_version', 'osm_timestamp', 'osm_url']
    write_csv(data / 'additional-stop-area-station-nodes.csv', extra_fields, extras.nodes)

    entrance_ids = {int(item['osm_id']) for item in entrances}
    extra_station_ids = {int(item['osm_id']) for item in extras.nodes}
    station_entrance_areas = {}
    for area_id, members in areas.areas:
        area_nodes = {ref for kind, ref in members if kind == 'n'}
        for station_id in area_nodes & extra_station_ids:
            for entrance_id in area_nodes & entrance_ids:
                station_entrance_areas.setdefault((station_id, entrance_id), set()).add(area_id)
    extra_entrance_rows = []
    for station in extras.nodes:
        station_id = int(station['osm_id'])
        station_point = {'lat': float(station['latitude']), 'lon': float(station['longitude'])}
        matches = []
        for entrance in entrances:
            entrance_id = int(entrance['osm_id'])
            location = {'lat': float(entrance['latitude']), 'lon': float(entrance['longitude'])}
            distance = distance_meters(station_point, location)
            area_ids = station_entrance_areas.get((station_id, entrance_id), set())
            if not area_ids and distance > RADIUS_METERS:
                continue
            matches.append({
                'station_osm_id': station_id, 'station_name_fa': station['name_fa'], 'station_name_en': station['name_en'],
                'station_latitude': station['latitude'], 'station_longitude': station['longitude'],
                'entrance_osm_id': entrance_id, 'entrance_name_fa': entrance['name_fa'], 'entrance_name_en': entrance['name_en'],
                'entrance_latitude': entrance['latitude'], 'entrance_longitude': entrance['longitude'],
                'distance_meters': round(distance, 1), 'stop_area_ids': ';'.join(str(a) for a in sorted(area_ids)),
                'evidence': ';'.join((['shared_stop_area_unverified'] if area_ids else []) +
                                     (['within_200m_unverified'] if distance <= RADIUS_METERS else [])),
            })
        if not matches:
            matches.append({
                'station_osm_id': station_id, 'station_name_fa': station['name_fa'], 'station_name_en': station['name_en'],
                'station_latitude': station['latitude'], 'station_longitude': station['longitude'],
                'evidence': 'no_tagged_candidate_included',
            })
        extra_entrance_rows.extend(matches)
    extra_entrance_fields = ['station_osm_id', 'station_name_fa', 'station_name_en', 'station_latitude', 'station_longitude',
                             'entrance_osm_id', 'entrance_name_fa', 'entrance_name_en', 'entrance_latitude', 'entrance_longitude',
                             'distance_meters', 'stop_area_ids', 'evidence']
    write_csv(data / 'additional-station-entrance-review.csv', extra_entrance_fields, extra_entrance_rows)
    write_csv(data / 'route-stop-station-candidates.csv', candidate_fields, candidates)
    write_csv(data / 'route-stop-reconciliation-review.csv', summary_fields, summary)
    report = {'source_sha256': digest, 'generated_at_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'radius_meters': RADIUS_METERS, 'route_stops': len(stops), 'additional_station_nodes': len(extras.nodes),
              'candidate_pairs': len(candidates),
              'unmatched_stops': sum(item['review_status'] == 'unmatched' for item in summary),
              'multiple_candidate_stops': sum(item['review_status'] == 'multiple_candidates' for item in summary),
              'single_candidate_stops': sum(item['review_status'] == 'single_unverified_candidate' for item in summary),
              'stops_with_shared_stop_area': sum(item['shared_area_candidate_count'] > 0 for item in summary),
              'warning': 'All associations are unverified; stop positions are not necessarily physical stations or entrances.'}
    (data / 'route-stop-reconciliation-metadata.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('usage: reconcile_tehran_stops.py INPUT.osm.pbf DATA_DIRECTORY')
    main(Path(sys.argv[1]), Path(sys.argv[2]))
