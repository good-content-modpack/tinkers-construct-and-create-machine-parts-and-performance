#!/usr/bin/env python3
"""Bind the isolated real-client witness to the input bytes recorded before launch."""
import argparse
import json
from pathlib import Path
from native_receipt import sha, tree
from screenshot_png import decode_capture
from source_identity import fingerprint


def checked_fixture(root, fixture):
    if fixture.parent != root / 'build/client-fixture':
        raise ValueError('Not an isolated client fixture')


def input_snapshot(root, fixture):
    checked_fixture(root, fixture)
    metadata = dict(line.split('=', 1) for line in
                    (root / 'build/resources/main/META-INF/better-content-source.properties').read_text().splitlines())
    current = fingerprint(root)
    if metadata['production_fingerprint'] != current:
        raise ValueError('Source changed after compilation')
    inputs = {Path(name).relative_to(root).as_posix(): tree(Path(name))
              for name in (fixture / 'fixture-inputs.txt').read_text().splitlines()}
    deps = [{'path': name, 'artifact': Path(name).name, 'sha256': sha(Path(name))}
            for name in (fixture / 'runtime-classpath.txt').read_text().splitlines()]
    return {'production_fingerprint': current, 'compiled_inputs': inputs, 'runtime_dependencies': deps,
            'world_input_sha256': sha(fixture / 'client-input.json')}


def write_new(path, record):
    with path.open('x') as output:
        output.write(json.dumps(record, indent=2) + '\n')


def capture(root, fixture):
    snapshot = input_snapshot(root, fixture)
    write_new(fixture / 'launch-inputs.json', snapshot)


def finish(root, fixture):
    checked_fixture(root, fixture)
    witness_path = fixture / 'client-witness.json'
    witness = json.loads(witness_path.read_text())
    if witness.get('status') != 'passed' or witness.get('pack_runtime_accepted') is not False or witness.get('scope') != 'isolated_userdev_v2_drill_sifter_client':
        raise ValueError('Missing or invalid local-client witness')
    snapshot_path = fixture / 'launch-inputs.json'
    tested = json.loads(snapshot_path.read_text())
    if tested != input_snapshot(root, fixture):
        raise ValueError('Client launch inputs changed after the prelaunch snapshot')
    images = {}
    for name in witness['screenshots']:
        path = fixture / 'screenshots' / name
        if not path.resolve().is_relative_to(fixture / 'screenshots'):
            raise ValueError('Missing/invalid image')
        decode_capture(path)
        images[name] = sha(path)
    output = fixture / 'execution.json'
    write_new(output, {'schema': 'machine_parts.client_fixture.v1', 'status': 'passed',
        'scope': 'isolated_userdev_v2_drill_sifter_client', 'full_roster_accepted': False, 'pack_runtime_accepted': False,
        'visual_review_required': True, 'production_fingerprint': tested['production_fingerprint'],
        'compiled_inputs': tested['compiled_inputs'], 'launch_inputs_sha256': sha(snapshot_path),
        'runtime_dependencies': [{k: row[k] for k in ('artifact', 'sha256')} for row in tested['runtime_dependencies']],
        'screenshots': images, 'witness_sha256': sha(witness_path), 'log_sha256': sha(fixture / 'logs/latest.log'),
        'world_input_sha256': tested['world_input_sha256'],
        'sifter_fixture_identity': json.loads((fixture / 'sifter-fixture-identity.json').read_text()),
        'create_fixture_identity': json.loads((fixture / 'create-fixture-identity.json').read_text())})
    return output


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('root', type=Path)
    parser.add_argument('fixture', type=Path)
    parser.add_argument('--snapshot', action='store_true')
    args = parser.parse_args()
    try:
        if args.snapshot:
            capture(args.root.resolve(), args.fixture.resolve())
        else:
            print(finish(args.root.resolve(), args.fixture.resolve()))
    except (ValueError, OSError) as error:
        raise SystemExit(str(error)) from error
