#!/usr/bin/env python3
"""Bind core userdev fixture results to actual classes/resources/dependencies, not a staged-JAR claim."""
import hashlib
import json
from pathlib import Path
import re
import sys
from source_identity import fingerprint


def sha(path):
    digest = hashlib.sha256()
    with path.open('rb') as stream:
        for block in iter(lambda: stream.read(65536), b''):
            digest.update(block)
    return digest.hexdigest()


def tree(path):
    if not path.is_dir(): raise ValueError('Missing compiled input: ' + str(path))
    digest = hashlib.sha256()
    for file in sorted(p for p in path.rglob('*') if p.is_file()):
        digest.update(file.relative_to(path).as_posix().encode()); digest.update(b'\0')
        digest.update(bytes.fromhex(sha(file)))
    return digest.hexdigest()


PROFILES = {'core', 'create', 'create_bumblezone', 'create_powergrid', 'catalogue', 'fluids', 'pneu'}


def require_profile_manifests(fixture, profile):
    if profile not in PROFILES:
        raise ValueError('Unknown native fixture profile: ' + profile)
    filenames = [] if profile == 'core' else ['production-scripts.txt', 'production-pack-inputs.txt']
    if profile == 'fluids':
        filenames.append('native-owner-inputs.txt')
    for name in filenames:
        manifest = fixture / name
        if not manifest.is_file() or not manifest.read_text().strip():
            raise ValueError(f'{profile} native fixture requires nonempty {name}')


def pack_entries(pack_root, fixture):
    entries = {}
    for line in (fixture / 'production-pack-inputs.txt').read_text().splitlines():
        relative, expected_hash = line.split('\t', 1)
        path = Path(relative)
        if path.is_absolute() or '..' in path.parts or relative in entries:
            raise ValueError('Invalid production pack data entry: ' + relative)
        for label, base in (('Production', pack_root), ('Staged', fixture / 'kubejs')):
            candidate = base / relative
            if not candidate.is_file() or sha(candidate) != expected_hash:
                raise ValueError(f'{label} pack data changed during native run: {relative}')
        entries[relative] = expected_hash
    if not entries:
        raise ValueError('Empty positive-profile pack data selection')
    return entries


def assert_roster(text, expected, expected_ids):
    if len(set(expected_ids)) != expected or len(expected_ids) != expected or any(not name for name in expected_ids):
        raise ValueError('Invalid reviewed native test IDs')
    matches = re.findall(r'(?m)MANUFACTURING_NATIVE_ROSTER ([a-z0-9_.,]+)$', text)
    if matches != [','.join(sorted(expected_ids))]:
        raise ValueError('Discovered native test IDs differ from reviewed roster')


def receipt(root, fixture, expected, profile, expected_ids):
    require_profile_manifests(fixture, profile)
    log = fixture / 'logs/latest.log'
    text = log.read_text()
    if re.findall(r'(\d+) GAME TESTS COMPLETE', text) != [str(expected)]: raise ValueError('Wrong completed population')
    if re.findall(r'All (\d+) required tests passed', text) != [str(expected)]: raise ValueError('Not all required tests passed')
    if 'Game test server shutting down' not in text: raise ValueError('No normal shutdown')
    assert_roster(text, expected, expected_ids)
    identity = dict(line.split('=', 1) for line in (root / 'build/resources/main/META-INF/better-content-source.properties').read_text().splitlines())
    current = fingerprint(root)
    if current != identity['production_fingerprint']: raise ValueError('Source changed after resource compilation')
    dependencies = []
    for name in (fixture / 'runtime-classpath.txt').read_text().splitlines():
        path = Path(name)
        if not path.is_file(): raise ValueError('Missing runtime dependency: ' + name)
        dependencies.append({'artifact': path.name, 'sha256': sha(path)})
    inputs = {Path(name).relative_to(root).as_posix(): tree(Path(name))
              for name in (fixture / 'fixture-inputs.txt').read_text().splitlines()}
    with_create = 'build/classes/java/createFixture' in inputs
    if with_create != (fixture / 'create-fixture-identity.json').is_file(): raise ValueError('Create fixture input/identity mismatch')
    with_sifter = any(dep['artifact'].startswith('createsifter-') for dep in dependencies)
    if with_sifter != (fixture / 'sifter-fixture-identity.json').is_file(): raise ValueError('Sifter fixture dependency/identity mismatch')
    pack_scripts = {}
    owner_outputs = {}
    pack_root = root.parent.parent / 'good-content-modpack' / 'kubejs'
    pack_data = pack_entries(pack_root, fixture) if profile != 'core' else {}
    dev_adpother = None
    if profile == 'fluids':
        native_owners = fixture / 'native-owner-inputs.txt'
        for name in native_owners.read_text().splitlines():
            owner = Path(name)
            owner_outputs[owner.relative_to(root.parent.parent).as_posix()] = tree(owner)
        raw_receipt = fixture / 'dev-adpother-provenance.json'
        mapped_receipt = fixture / 'dev-adpother-mapped-provenance.txt'
        if not raw_receipt.is_file() or not mapped_receipt.is_file():
            raise ValueError('Fluids native fixture is missing dev AdPother provenance')
        raw = json.loads(raw_receipt.read_text())
        mapped = dict(line.split('=', 1) for line in mapped_receipt.read_text().splitlines())
        if raw.get('schema') != 'machine_parts.dev_adpother_fieldmap.v1' or raw.get('entry_byte_changes') != [
                'coremods/create/block_breaking_kinetic_tile_hook.js']:
            raise ValueError('Wrong one-site dev AdPother raw provenance')
        if mapped.get('coordinate') != raw.get('coordinate') or mapped.get('field_transform_and_pollution_callback') != 'PENDING_SEPARATE_NATIVE_AUTHORIZATION':
            raise ValueError('Wrong dev AdPother mapped provenance')
        if sha(Path(raw['original_raw'])) != raw['original_raw_sha256'] or sha(Path(raw['original_fg_mapped_cache'])) != raw['original_fg_mapped_cache_sha256']:
            raise ValueError('Pinned original AdPother was changed')
        if sha(Path(raw['derived_raw_artifact'])) != raw['derived_raw_sha256'] or sha(Path(mapped['artifact'])) != mapped['sha256']:
            raise ValueError('Derived AdPother artifact changed after provenance')
        selected = [dep for dep in dependencies if dep['artifact'].lower().startswith('adpother')]
        if len(selected) != 1 or selected[0]['artifact'] != Path(mapped['artifact']).name or selected[0]['sha256'] != mapped['sha256']:
            raise ValueError('Native classpath does not contain exactly the verified dev AdPother')
        dev_adpother = {'raw_provenance': raw, 'mapped_provenance': mapped,
                        'scope': 'LOCAL_ONLY_DEV_FIELD_MAPPING; NOT PRODUCTION_OR_REDISTRIBUTION'}
    if profile != 'core':
        script_list = fixture / 'production-scripts.txt'
        for relative in script_list.read_text().splitlines():
            original, copied = pack_root / relative, fixture / 'kubejs' / relative
            if not original.is_file() or not copied.is_file() or sha(original) != sha(copied):
                raise ValueError('Production KubeJS script changed during native run: ' + relative)
            pack_scripts[relative] = sha(original)
        if not pack_scripts: raise ValueError('Empty positive-profile KubeJS script selection')
        if not any(dep['artifact'].startswith('kubejs-forge-') for dep in dependencies):
            raise ValueError('Positive profile is missing real KubeJS runtime')
    scope = 'selected_family_production_kubejs_userdev' if pack_scripts else ('core_create_drill_sifter_userdev' if with_sifter else ('core_and_create_drill_userdev' if with_create else 'core_contracts_and_tinkers_crafting_only'))
    return {'schema': 'machine_parts.core_fixture.v1', 'status': 'passed',
            'launch_mode': 'forge_userdev', 'scope': scope, 'profile': profile,
            'compiled_inputs': inputs, 'production_kubejs_scripts': pack_scripts,
            'production_pack_data': pack_data, 'native_owner_outputs': owner_outputs,
            'dev_adpother_provenance': dev_adpother,
            'create_fixture_identity': json.loads((fixture / 'create-fixture-identity.json').read_text()) if with_create else None,
            'sifter_fixture_identity': json.loads((fixture / 'sifter-fixture-identity.json').read_text()) if with_sifter else None,
            'full_roster_accepted': False, 'test_count': expected, 'test_ids': sorted(expected_ids), 'fixture_id': fixture.name,
            'production_fingerprint': current, 'log_sha256': sha(log), 'runtime_dependencies': dependencies,
            'compiled_classes_sha256': tree(root / 'build/classes/java/main'),
            'resources_sha256': tree(root / 'build/resources/main')}


if __name__ == '__main__':
    root, fixture, expected, profile = Path(sys.argv[1]).resolve(), Path(sys.argv[2]).resolve(), int(sys.argv[3]), sys.argv[4]
    output = fixture / 'execution.json'
    if output.exists(): raise SystemExit('Refusing to replace existing fixture evidence')
    result = receipt(root, fixture, expected, profile, sys.argv[5].split(','))
    with output.open('x') as stream:
        stream.write(json.dumps(result, indent=2) + '\n')
    print(output)
