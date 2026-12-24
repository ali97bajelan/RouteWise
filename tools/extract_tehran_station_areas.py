#!/usr/bin/env python3
"""Export mapped subway station ways for review, never as verified station locations."""
import csv
import datetime
import hashlib
import json
import sys
from pathlib import Path

import osmium

from extract_tehran_osm import BOUNDS, distance_meters, write_csv


def is_station(tags):
    return tags.get('railway') in ('station', 'halt') and (
        tags.get('station') == 'subway' or tags.get('subway') == 'yes' or 'مترو' in tags.get('network', '')
    )


def in_bounds(lat, lon):
    return BOUNDS[0] <= lat <= BOUNDS[2] and BOUNDS[1] <= lon <= BOUNDS[3]


class TaggedStations(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.ways = []
        self.relations = []
        self.nodes = []

    def node(self, obj):
        tags = dict(obj.tags)
        if is_station(tags) and obj.location.valid() and in_bounds(obj.location.lat, obj.location.lon):
            self.nodes.append({'id': obj.id, 'lat': obj.location.lat, 'lon': obj.location.lon, 'tags': tags})

    def way(self, obj):
        tags = dict(obj.tags)
        if is_station(tags):
            self.ways.append({'id': obj.id, 'version': obj.version, 'timestamp': str(obj.timestamp),
                              'nodes': [node.ref for node in obj.nodes], 'tags': tags})

    def relation(self, obj):
        tags = dict(obj.tags)
        if is_station(tags):
            self.relations.append({'id': obj.id, 'version': obj.version, 'timestamp': str(obj.timestamp),
                                   'members': [(member.type, member.ref, member.role) for member in obj.members], 'tags': tags})


class StopAreas(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.memberships = []

    def relation(self, obj):
        if obj.tags.get('public_transport') == 'stop_area':
            self.memberships.append((obj.id, [(m.type, m.ref) for m in obj.members]))


class WayVertices(osmium.SimpleHandler):
    def __init__(self):
        super().__init__()
        self.locations = {}

    def node(self, obj):
        if obj.location.valid():
            self.locations[obj.id] = {'lat': obj.location.lat, 'lon': obj.location.lon}


def checksum(path):
    digest = hashlib.sha256()
    with path.open('rb') as f:
        for block in iter(lambda: f.read(1024 * 1024), b''):
            digest.update(block)
    return digest.hexdigest()


def main(pbf, output):
    metadata = json.loads((output / 'metadata.json').read_text(encoding='utf-8'))
    digest = checksum(pbf)
    if digest != metadata['source_sha256']:
        raise ValueError('Input extract differs from node inventory; regenerate that inventory first')
    reader = osmium.io.Reader(str(pbf), osmium.osm.NODE | osmium.osm.WAY | osmium.osm.RELATION)
    tagged = TaggedStations()
    osmium.apply(reader, osmium.filter.TagFilter(('railway', 'station'), ('railway', 'halt')), tagged)
    reader.close()
    vertex_ids = {node_id for way in tagged.ways for node_id in way['nodes']}
    vertices = WayVertices()
    reader = osmium.io.Reader(str(pbf), osmium.osm.NODE)
    osmium.apply(reader, osmium.filter.IdFilter(vertex_ids), vertices)
    reader.close()
    missing = vertex_ids - vertices.locations.keys()
    if missing:
        raise ValueError('Missing way vertices: ' + str(sorted(missing)))

    # Include ways having at least one actual OSM vertex inside the existing bounds.
    ways = [way for way in tagged.ways if any(in_bounds(vertices.locations[node]['lat'], vertices.locations[node]['lon']) for node in way['nodes'])]
    ways.sort(key=lambda item: item['id'])
    way_rows, vertex_rows, candidates = [], [], []
    for way in ways:
        t = way['tags']
        way_rows.append({'osm_way_id': way['id'], 'name_fa': t.get('name:fa', t.get('name', '')),
                         'name_en': t.get('name:en', ''), 'wikidata': t.get('wikidata', ''),
                         'network': t.get('network', ''), 'osm_version': way['version'],
                         'osm_timestamp': way['timestamp'], 'osm_url': f"https://www.openstreetmap.org/way/{way['id']}"})
        for position, node_id in enumerate(way['nodes']):
            point = vertices.locations[node_id]
            vertex_rows.append({'osm_way_id': way['id'], 'vertex_index': position, 'osm_node_id': node_id,
                                'latitude': point['lat'], 'longitude': point['lon']})
        for node in tagged.nodes:
            node_wikidata = node['tags'].get('wikidata')
            shared = bool(node_wikidata and t.get('wikidata') == node_wikidata)
            distance = min(distance_meters(node, vertices.locations[vertex]) for vertex in way['nodes'])
            if shared or distance <= 200:
                candidates.append({'osm_way_id': way['id'], 'station_node_id': node['id'],
                                   'nearest_vertex_meters': round(distance, 1),
                                   'evidence': ';'.join((["shared_wikidata_unverified"] if shared else []) +
                                                        (["vertex_within_200m_unverified"] if distance <= 200 else []))})
    write_csv(output / 'station-ways.csv', ['osm_way_id', 'name_fa', 'name_en', 'wikidata', 'network', 'osm_version', 'osm_timestamp', 'osm_url'], way_rows)
    write_csv(output / 'station-way-vertices.csv', ['osm_way_id', 'vertex_index', 'osm_node_id', 'latitude', 'longitude'], vertex_rows)
    write_csv(output / 'station-way-node-candidates.csv', ['osm_way_id', 'station_node_id', 'nearest_vertex_meters', 'evidence'], candidates)

    def read_points(filename):
        with (output / filename).open(encoding='utf-8-sig', newline='') as f:
            return list(csv.DictReader(f))

    areas = StopAreas()
    reader = osmium.io.Reader(str(pbf), osmium.osm.RELATION)
    osmium.apply(reader, osmium.filter.TagFilter(('public_transport', 'stop_area')), areas)
    reader.close()
    shared = {}
    way_ids = {way['id'] for way in ways}
    for area_id, members in areas.memberships:
        related_ways = {ref for kind, ref in members if kind == 'w'} & way_ids
        related_nodes = {ref for kind, ref in members if kind == 'n'}
        for way_id in related_ways:
            for node_id in related_nodes:
                shared.setdefault((way_id, node_id), set()).add(area_id)

    def point_candidates(filename):
        results = []
        for way in ways:
            for point in read_points(filename):
                node_id = int(point['osm_id'])
                location = {'lat': float(point['latitude']), 'lon': float(point['longitude'])}
                distance = min(distance_meters(location, vertices.locations[vertex]) for vertex in way['nodes'])
                area_ids = shared.get((way['id'], node_id), set())
                if area_ids or distance <= 200:
                    results.append({
                        'osm_way_id': way['id'], 'node_osm_id': node_id,
                        'node_name_fa': point['name_fa'], 'node_name_en': point['name_en'],
                        'latitude': point['latitude'], 'longitude': point['longitude'],
                        'nearest_vertex_meters': round(distance, 1),
                        'stop_area_ids': ';'.join(str(value) for value in sorted(area_ids)),
                        'evidence': ';'.join((['shared_stop_area_unverified'] if area_ids else []) +
                                             (['vertex_within_200m_unverified'] if distance <= 200 else [])),
                    })
        return results

    point_fields = ['osm_way_id', 'node_osm_id', 'node_name_fa', 'node_name_en', 'latitude', 'longitude',
                    'nearest_vertex_meters', 'stop_area_ids', 'evidence']
    entrance_candidates = point_candidates('entrance-nodes.csv')
    stop_candidates = point_candidates('route-stop-nodes.csv')
    write_csv(output / 'station-way-entrance-candidates.csv', point_fields, entrance_candidates)
    write_csv(output / 'station-way-stop-candidates.csv', point_fields, stop_candidates)
    relation_rows, relation_members = [], []
    for relation in tagged.relations:
        t = relation['tags']
        relation_rows.append({'osm_relation_id': relation['id'], 'name_fa': t.get('name:fa', t.get('name', '')),
                              'name_en': t.get('name:en', ''), 'wikidata': t.get('wikidata', ''),
                              'network': t.get('network', ''), 'osm_version': relation['version'],
                              'osm_timestamp': relation['timestamp'],
                              'osm_url': f"https://www.openstreetmap.org/relation/{relation['id']}"})
        for index, (kind, ref, role) in enumerate(relation['members']):
            relation_members.append({'osm_relation_id': relation['id'], 'member_index': index,
                                     'member_type': kind, 'member_osm_id': ref, 'role': role})
    write_csv(output / 'station-tagged-relations-iran.csv',
              ['osm_relation_id', 'name_fa', 'name_en', 'wikidata', 'network', 'osm_version', 'osm_timestamp', 'osm_url'], relation_rows)
    write_csv(output / 'station-tagged-relation-members-iran.csv',
              ['osm_relation_id', 'member_index', 'member_type', 'member_osm_id', 'role'], relation_members)
    report = {'generated_at_utc': datetime.datetime.now(datetime.timezone.utc).isoformat(),
              'source_sha256': digest, 'bounds': BOUNDS, 'station_ways_in_bounds': len(ways),
              'station_way_vertices': len(vertex_rows), 'way_node_candidate_pairs': len(candidates),
              'way_entrance_candidate_pairs': len(entrance_candidates), 'way_stop_candidate_pairs': len(stop_candidates),
              'matching_station_tag_relations_in_iran': len(tagged.relations),
              'warning': 'Way vertices are geometry, not entrance coordinates; candidate identity and operational status are unverified.'}
    (output / 'station-area-metadata.json').write_text(json.dumps(report, ensure_ascii=False, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(report, ensure_ascii=False, indent=2))


if __name__ == '__main__':
    if len(sys.argv) != 3:
        raise SystemExit('usage: extract_tehran_station_areas.py INPUT.osm.pbf OUTPUT_DIRECTORY')
    main(Path(sys.argv[1]), Path(sys.argv[2]))
