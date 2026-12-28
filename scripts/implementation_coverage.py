#!/usr/bin/env python3
"""Source/local qualification only. This gate can never grant combined-pack acceptance."""
import argparse
import hashlib
import json
from pathlib import Path
import re
import sys
import os
import tomllib
from coverage import validate as validate_selection
from source_identity import fingerprint, production_paths
from screenshot_png import decode_capture

SCHEMA = 'machine_parts.implementation.v1'
SHA = re.compile(r'[a-f0-9]{64}\Z')
AUDITS = {'registration', 'native_behavior', 'acquisition', 'policy', 'reference'}
NATIVE = {'two_fixture_builds', 'craft_install_operate', 'save_reload', 'recover_retool',
          'inventory_safety', 'client_sync', 'changed_data_reload', 'native_accounting', 'performance', 'teaching',
          'stock_invalid_data', 'partial_batches', 'wear_affix_preservation', 'optional_absence'}
RECIPE = {'craft_acquisition', 'preserved_function', 'metadata_safety', 'teaching'}
LIFECYCLES = {'placement_drops', 'wrench_removal', 'conversion', 'multiblock', 'contraption', 'vehicle_module'}
CONTRACT_FIELDS = {'roles', 'quantities', 'reference', 'properties', 'accounting_hook', 'lifecycle'}
FEATURE_CASES = {
    'profiles': {'server_authority', 'atomic_reload', 'client_sync', 'unknown_properties', 'bounded_cache'},
    'transfers': {'explicit_source_roles', 'all_native_transfers', 'conservation', 'metadata_safety'},
    'process_transactions': {'catalyst_retention', 'output_reservation', 'vacuum_loss', 'containment_loss', 'interruption_reload'},
    'pla': {'fermentation', 'lactide_water_recovery', 'ring_opening', 'native_accounting'},
    'pp': {'petroleum_root', 'fractionation', 'dehydrogenation_hydrogen', 'solid_polymerisation', 'native_accounting'},
    'shaping': {'part_builder', 'casting', 'shape_eligibility', 'stock_melt_part_conservation'},
    'recovery': {'clean_remelt', 'composite_disassembly', 'no_monomer_regeneration', 'no_cross_polymer_conversion'},
    'plastic_retirement': {'no_generic_production', 'consumer_routes', 'hardcoded_consumers', 'decorative_pp'},
    'bootstrap': {'acyclic_bootstrap', 'two_material_routes'},
    'gas_identity': {'propylene_identity', 'stored_state', 'escape', 'native_units', 'chemlib_regression'},
    **{'ponder_' + name: {'teaching'} for name in ['pla', 'pp', 'shaping', 'assembly', 'compatibility', 'recovery']},
}


def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()


def object_record(value, label):
    if not isinstance(value, dict): raise ValueError('invalid ' + label + ': expected object')
    return value


def list_record(value, label):
    if not isinstance(value, list): raise ValueError('invalid ' + label + ': expected list')
    return value


def string_set(value, label):
    rows = list_record(value, label)
    if any(not isinstance(row, str) or not row for row in rows): raise ValueError('invalid strings in ' + label)
    return set(rows)


def hex_digest(value):
    return isinstance(value, str) and SHA.fullmatch(value) is not None


def bound_file(reference, root):
    if not isinstance(reference, dict) or not isinstance(reference.get('path'), str) or not hex_digest(reference.get('sha256')):
        raise ValueError('invalid file binding')
    relative = Path(reference['path'])
    path = (root / relative).resolve()
    if relative.is_absolute() or not path.is_relative_to(root.resolve()) or not path.is_file():
        raise ValueError('missing/escaped file binding')
    if digest(path) != reference['sha256']: raise ValueError('file binding changed')
    return path


def validate(selection, ledger, workspace):
    try:
        object_record(selection, 'coverage selection')
        for entry in list_record(selection.get('entries'), 'selected entries'):
            object_record(entry, 'selected entry')
        errors = validate_selection(selection, require_resolved_findings=True, require_planned_roster=True)
    except (AttributeError, KeyError, TypeError, ValueError) as failure:
        return ['invalid coverage selection: ' + str(failure)]
    if not isinstance(ledger, dict): return errors + ['invalid implementation ledger: expected object']
    if ledger.get('schema') != SCHEMA: errors.append('unsupported implementation ledger')
    if ledger.get('full_pack_accepted') is not False: errors.append('source ledger cannot claim full-pack acceptance')
    records = ledger.get('entries', {})
    if not isinstance(records, dict): return errors + ['invalid implementation entries']
    selected = {e['id']: e for e in selection['entries'] if e['disposition'] != 'excluded'}
    for entry in selection['entries']:
        if entry['disposition'] != 'excluded' or entry.get('exclusion_reason') in {
                'user_deferred_unconfirmed_identity', 'user_deferred_closed_acquisition'}: continue
        try:
            if entry.get('exclusion_reason') not in selection.get('excluded_families', []): raise ValueError('not an approved exclusion')
            for kind in ['source_evidence', 'policy_evidence']:
                audit = object_record(entry.get('exclusion_audit', {}), 'exclusion audit')
                references = list_record(audit.get(kind, []), kind)
                if not references: raise ValueError('missing exclusion audit')
                for reference in references: bound_file(reference, workspace)
        except (ValueError, TypeError, OSError) as failure: errors.append(entry['id'] + ': ' + str(failure))
    feature_digest = hashlib.sha256(json.dumps(selection['sources'], sort_keys=True).encode()).hexdigest()
    features = ledger.get('features', {})
    if not isinstance(features, dict): features = {}; errors.append('invalid feature ledger')
    for name, required in FEATURE_CASES.items():
        feature = features.get(name, {})
        if not isinstance(feature, dict):
            errors.append(name + ': invalid feature object'); continue
        if feature.get('implementation') != 'complete' or feature.get('owner_local') != 'passed':
            errors.append('feature incomplete: ' + name); continue
        try:
            if feature.get('pack_acceptance') != 'pending': raise ValueError('source feature cannot promote pack acceptance')
            if not feature.get('implementation_files'): raise ValueError('missing feature implementation')
            bound_paths(feature['implementation_files'], workspace)
            verify_receipts('machine_parts:feature/' + name, feature, required, workspace, feature_digest)
        except (ValueError, KeyError, TypeError, OSError) as failure: errors.append(name + ': ' + str(failure))
    for identity in records.keys() - selected.keys(): errors.append('unselected implementation entry: ' + identity)
    if selection.get('unexpanded_recipe_only_families'): errors.append('recipe-only families still unexpanded')
    for identity, entry in selected.items():
        record = records.get(identity, {})
        if not isinstance(record, dict):
            errors.append(identity + ': invalid implementation entry object'); continue
        if record.get('implementation') != 'complete' or record.get('owner_local') != 'passed':
            errors.append('source/local incomplete: ' + identity)
            continue
        if record.get('pack_acceptance') != 'pending': errors.append('source gate cannot promote pack acceptance: ' + identity)
        try:
            contract = object_record(record.get('contract', {}), 'mechanism contract')
            if not CONTRACT_FIELDS <= contract.keys(): raise ValueError('incomplete mechanism contract')
            if contract['roles'] != entry['roles'] or string_set(contract['properties'], 'contract properties') != set(entry['derived_properties']):
                raise ValueError('mechanism differs from selected scope')
            quantities = object_record(contract['quantities'], 'contract quantities')
            if set(quantities) != set(entry['roles']) or any(type(q) is not int or q <= 0 for q in quantities.values()):
                raise ValueError('missing exact role quantities')
            if not contract['reference'] or not contract['accounting_hook']: raise ValueError('missing reference/accounting hook')
            lifecycle = object_record(contract['lifecycle'], 'contract lifecycle')
            if set(lifecycle) != LIFECYCLES: raise ValueError('unreviewed lifecycle paths')
            for key, decision in lifecycle.items():
                if not isinstance(decision, dict) or type(decision.get('applicable')) is not bool or not decision.get('reason'):
                    raise ValueError('unexplained lifecycle applicability: ' + key)
            audits = object_record(record.get('source_audit', {}), 'source audit')
            if set(audits) != AUDITS: raise ValueError('incomplete source audit')
            for category, references in audits.items():
                if not isinstance(references, list) or not references: raise ValueError('missing audit source: ' + category)
                for reference in references: bound_file(reference, workspace)
            for kind in ['implementation_files', 'teaching_files']:
                if not record.get(kind): raise ValueError('missing ' + kind)
                bound_paths(record[kind], workspace)
            required = set(NATIVE if entry['disposition'] == 'material_dependent' else RECIPE)
            required.update(key for key, value in lifecycle.items() if value['applicable'])
            verify_receipts(identity, record, required, workspace, selection['sources'][identity.split(':')[0]]['sha256'])
        except (ValueError, KeyError, TypeError, OSError) as failure:
            errors.append(identity + ': ' + str(failure))
    return errors


def bound_paths(bindings, workspace):
    return {bound_file(binding, workspace) for binding in list_record(bindings, 'file bindings')}


def verify_receipts(identity, record, required, workspace, upstream_hash):
    found = set()
    implementation = bound_paths(record['implementation_files'], workspace)
    if not implementation:
        raise ValueError('missing implementation inputs')
    if not record.get('evidence'): raise ValueError('missing owner-local evidence')
    for reference in list_record(record['evidence'], 'owner-local evidence'):
        receipt = object_record(json.loads(bound_file(reference, workspace).read_text()), 'owner-local receipt')
        if (receipt.get('schema') != 'machine_parts.owner_local.v1' or receipt.get('status') != 'passed'
            or receipt.get('full_pack_accepted') is not False or receipt.get('subject') != identity
            or receipt.get('upstream_sha256') != upstream_hash):
            raise ValueError('unbound owner-local receipt')
        owners = object_record(receipt.get('production_sources', {}), 'production sources')
        if not owners: raise ValueError('missing production source bindings')
        fingerprinted = set()
        for name, owner in owners.items():
            object_record(owner, 'production source ' + name)
            relative = Path(owner['path']); root = (workspace / relative).resolve()
            if relative.is_absolute() or not root.is_relative_to((workspace / 'mod_source').resolve()) or not root.is_dir():
                raise ValueError('invalid source root: ' + name)
            if not hex_digest(owner.get('fingerprint')) or fingerprint(root) != owner['fingerprint']:
                raise ValueError('production source changed: ' + name)
            fingerprinted.update((root / name).resolve() for name in production_paths(root) if (root / name).is_file())
        execution_path = bound_file(receipt['execution'], workspace)
        execution = object_record(json.loads(execution_path.read_text()), 'execution receipt')
        if execution.get('status') != 'passed' or execution.get('launch_mode') not in {'forge_userdev', 'owner_local_runtime_jar'}:
            raise ValueError('not a native owner-local execution')
        if execution.get('full_pack_accepted') is not False: raise ValueError('execution scope is not owner-local')
        if execution.get('production_sources') != owners: raise ValueError('execution/source binding mismatch')
        explicit = bound_paths(execution.get('implementation_inputs', []), workspace)
        if not implementation <= fingerprinted | explicit:
            raise ValueError('execution does not bind all implementation inputs')
        for kind in ['compiled_inputs', 'runtime_dependencies']:
            bindings = execution.get(kind)
            if not isinstance(bindings, list) or not bindings: raise ValueError('missing executed ' + kind)
            bound_paths(bindings, workspace)
        logs = execution.get('logs')
        if not isinstance(logs, list) or len(logs) != 1:
            raise ValueError('execution must bind one complete run log')
        log = bound_file(logs[0], workspace).read_text()
        kind = execution.get('fixture_kind')
        if kind == 'gametest':
            completed = list(re.finditer(r'(\d+) GAME TESTS COMPLETE', log))
            passed = list(re.finditer(r'All (\d+) required tests passed', log))
            shutdown = log.find('Game test server shutting down')
            if (len(completed) != 1 or len(passed) != 1 or completed[0][1] != passed[0][1]
                or int(completed[0][1]) < 1 or shutdown < max(completed[0].end(), passed[0].end())
                or log.count('Game test server shutting down') != 1):
                raise ValueError('incomplete native test run')
            terminal = min(completed[0].start(), passed[0].start())
        elif kind == 'client':
            marker = 'MANUFACTURING_CLIENT_COMPLETE'
            terminal = log.find(marker)
            if log.count(marker) != 1 or log.find('Stopping!') < terminal or log.count('Stopping!') != 1:
                raise ValueError('incomplete client run')
        else: raise ValueError('unsupported fixture kind')
        if 'MANUFACTURING_CASE_PASS ' in log[terminal:]:
            raise ValueError('case marker appears after run completion')
        observed = {}
        for line in log[:terminal].splitlines():
            if 'MANUFACTURING_CASE_PASS ' not in line: continue
            event = object_record(json.loads(line.split('MANUFACTURING_CASE_PASS ', 1)[1]), 'case event')
            subject, case = event.get('subject'), event.get('case')
            if not isinstance(subject, str) or not subject or not isinstance(case, str) or not case:
                raise ValueError('invalid case event subject or case')
            observed.setdefault(subject, set()).add(case)
        declared = {subject: string_set(cases, 'execution cases for ' + subject)
                    for subject, cases in object_record(execution.get('subject_cases', {}), 'execution subject cases').items()}
        if not observed or observed != declared: raise ValueError('subject cases differ from execution log')
        cases = string_set(receipt.get('cases'), 'receipt cases')
        if not cases or not cases <= declared.get(identity, set()): raise ValueError('unexecuted subject cases')
        if 'teaching' in cases:
            if execution.get('fixture_kind') != 'client': raise ValueError('teaching requires real-client execution')
            review = object_record(json.loads(bound_file(receipt['visual_review'], workspace).read_text()), 'visual review')
            if review.get('subject') != identity or review.get('status') != 'passed' or not review.get('images'):
                raise ValueError('missing bounded visual review')
            teaching = bound_paths(record.get('teaching_files', record['implementation_files']), workspace)
            executed_teaching = bound_paths(execution.get('teaching_inputs', []), workspace)
            reviewed_teaching = bound_paths(review.get('teaching_inputs', []), workspace)
            if (review.get('execution_sha256') != receipt['execution']['sha256'] or not teaching
                or teaching != reviewed_teaching or not teaching <= executed_teaching):
                raise ValueError('visual review does not bind the current client execution and teaching inputs')
            captures = bound_paths(execution.get('screenshots', []), workspace)
            for image in list_record(review['images'], 'visual review images'):
                capture = bound_file(image, workspace)
                if capture not in captures: raise ValueError('visual review image is not part of the client execution')
                decode_capture(capture)
        found.update(cases)
    if not required <= found: raise ValueError('missing cases: ' + ','.join(sorted(required - found)))


def validate_pinned_sources(selection, pack, cache):
    errors = []
    pins = {}
    for path in sorted((pack / 'mods').glob('*.pw.toml')):
        try:
            pin = tomllib.loads(path.read_text(encoding='utf-8'))
            filename = pin.get('filename')
            if not isinstance(filename, str) or not filename or Path(filename).name != filename:
                raise ValueError('invalid pin filename')
            if filename in pins: raise ValueError('duplicate pin filename: ' + filename)
            pins[filename] = pin
        except (OSError, ValueError) as failure:
            errors.append(str(path) + ': ' + str(failure))
    try:
        sources = object_record(object_record(selection, 'coverage selection').get('sources'), 'selected sources')
    except ValueError as failure:
        return errors + [str(failure)]
    for namespace, source in sources.items():
        try:
            object_record(source, 'pinned source')
            artifact = source['artifact']
            if Path(artifact).name != artifact: raise ValueError('invalid artifact filename')
            if namespace in {'rail_beetle', 'heat_pipes'}:
                archive = pack / 'mods' / artifact
            else:
                pin = pins.get(artifact)
                if pin is None: raise ValueError('artifact is no longer pinned')
                archive = cache / artifact
                expected = pin['download']
                if hashlib.new(expected['hash-format'], archive.read_bytes()).hexdigest() != expected['hash']:
                    raise ValueError('cached artifact differs from current pin')
            if digest(archive) != source['sha256']: raise ValueError('coverage source changed')
        except (KeyError, TypeError, ValueError, OSError) as failure: errors.append(namespace + ': ' + str(failure))
    return errors


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--pack', type=Path, required=True)
    parser.add_argument('--workspace', type=Path, required=True)
    parser.add_argument('--initialize', action='store_true', help='Create a pending ledger; refuse to overwrite one')
    args = parser.parse_args()
    directory = args.pack / 'kubejs/data/machine_parts'
    target = directory / 'implementation.json'
    if args.initialize:
        selection = json.loads((directory / 'coverage.json').read_text())
        ledger = {'schema': SCHEMA, 'full_pack_accepted': False,
            'features': {name: {'implementation': 'pending', 'owner_local': 'pending', 'pack_acceptance': 'pending'} for name in FEATURE_CASES}, 'entries': {
            e['id']: {'implementation': 'pending', 'owner_local': 'pending', 'pack_acceptance': 'pending'}
            for e in selection['entries'] if e['disposition'] != 'excluded'}}
        with target.open('x') as output: output.write(json.dumps(ledger, indent=2) + '\n')
        print('Initialized pending source ledger; no implementation or acceptance credit granted.')
        return 0
    cache = Path(os.environ.get('BC_UPSTREAM_MOD_DIR', str(args.workspace.resolve() / '.cache/bc/packwiz-downloads/mods')))
    errors = []
    documents = {}
    for path in (directory / 'coverage.json', target):
        try: documents[path] = json.loads(path.read_text(encoding='utf-8'))
        except (OSError, ValueError) as failure: errors.append(str(path) + ': ' + str(failure))
    selection_file = directory / 'coverage.json'
    if selection_file in documents:
        selection = documents[selection_file]
        errors.extend(validate_pinned_sources(selection, args.pack, cache))
        if target in documents: errors.extend(validate(selection, documents[target], args.workspace.resolve()))
    print(json.dumps({'source_implementation_complete': not errors, 'full_pack_accepted': False, 'errors': errors}, indent=2))
    return 1 if errors else 0

if __name__ == '__main__': sys.exit(main())
