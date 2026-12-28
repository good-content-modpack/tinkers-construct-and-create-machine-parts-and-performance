#!/usr/bin/env python3
"""Create an isolated local client fixture from a passed source GameTest world; never touch player worlds."""
import json
import os
from pathlib import Path
import shutil
import stat
import sys
from native_receipt import sha


def check_world_tree(world):
    if not stat.S_ISDIR(world.lstat().st_mode):
        raise ValueError('Native world root must be a real directory')
    def failed(error):
        raise error
    for directory, dirs, files in os.walk(world, followlinks=False, onerror=failed):
        for name in dirs + files:
            path = Path(directory) / name
            mode = path.lstat().st_mode
            if not (stat.S_ISREG(mode) or stat.S_ISDIR(mode)):
                raise ValueError(f'Refusing symlink or special file in native world: {path}')
    if not (world / 'level.dat').is_file():
        raise ValueError('Native world is missing level.dat')


def prepare(root, source, target):
    root, source, target = (value.resolve() for value in (root, source, target))
    if source.parent != root / 'build/gametest':
        raise ValueError('Source must be an owner-local GameTest fixture')
    if target.parent != root / 'build/client-fixture' or target.exists():
        raise ValueError('Client target must be fresh and owner-local')
    receipt_path = source / 'execution.json'
    log = source / 'logs/latest.log'
    receipt = json.loads(receipt_path.read_text())
    if receipt.get('status') != 'passed' or receipt.get('scope') != 'core_create_drill_sifter_userdev':
        raise ValueError('Need a passed Create/Sifter fixture')
    if receipt.get('fixture_id') != source.name or not log.is_file() or receipt.get('log_sha256') != sha(log):
        raise ValueError('Native receipt does not describe the selected fixture and log')
    world = source / 'world'
    check_world_tree(world)
    copied = target / 'saves/manufacturing'
    target.mkdir(parents=True)
    try:
        # A symlink appearing after preflight must not be followed by the copy.
        shutil.copytree(world, copied, symlinks=True)
        check_world_tree(copied)
        (target / 'options.txt').write_text('guiScale:2\nfullscreen:false\nrenderDistance:4\nsimulationDistance:4\nmaxFps:60\n')
        software = os.environ.get('MANUFACTURING_CLIENT_SOFTWARE_RENDER') == '1'
        if software:
            config = target / 'config/flywheel-client.toml'
            config.parent.mkdir(parents=True, exist_ok=True)
            config.write_text('backend = "flywheel:off"\n')
        (target / 'client-input.json').write_text(json.dumps({'source_fixture': source.name,
            'source_receipt_sha256': sha(receipt_path), 'source_level_sha256': sha(copied / 'level.dat'),
            'scope': 'isolated_userdev_client_not_deployed_pack', 'software_rendering': software}, indent=2) + '\n')
    except (ValueError, OSError):
        shutil.rmtree(target)
        raise


if __name__ == '__main__':
    root, source, target = map(Path, sys.argv[1:])
    try:
        prepare(root, source, target)
    except (ValueError, OSError) as error:
        raise SystemExit(str(error)) from error
    print(target.resolve())
