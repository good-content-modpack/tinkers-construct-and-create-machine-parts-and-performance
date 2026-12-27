#!/usr/bin/env python3
"""Validate selection data separately from full-roster acceptance. Pending never means done."""
import argparse
import hashlib
import json
from pathlib import Path
import re

from build_coverage_manifest import CLOSED_DEFERRED_IDS, DEFERRED_IDS, GROUPS, NEW_DEFERRED_IDS, ORIGINAL_DEFERRED_IDS

ID = re.compile(r'[a-z0-9_.-]+:[a-z0-9/._-]+\Z')
DISPOSITIONS = {'material_dependent', 'recipe_only', 'excluded'}
USER_DEFERRED = DEFERRED_IDS
USER_DEFERRED_CLOSED = CLOSED_DEFERRED_IDS
PLANNED_ROSTER = frozenset(f'{ns}:{item}' for ns, _, items, *_ in GROUPS for item in items)
APPROVED_FINDINGS = {
    'missing_asset_evidence': (ORIGINAL_DEFERRED_IDS, 'user_deferred_unconfirmed_identity'),
    'user_deferred_unconfirmed_identity': (NEW_DEFERRED_IDS, 'user_deferred_unconfirmed_identity'),
    'user_deferred_closed_acquisition': (CLOSED_DEFERRED_IDS, 'user_deferred_closed_acquisition'),
}
SHA256 = re.compile(r'[a-f0-9]{64}\Z')
REQUIRED_NATIVE = {'two_reachable_builds', 'craft_install_operate', 'save_reload', 'recover_retool',
                   'inventory_safety', 'client_sync', 'data_reload', 'native_accounting', 'performance'}

def finding_errors(data, index):
    errors = []
    if any(finding.get('status') not in {'resolved', 'user_deferred'} for finding in data.get('selection_findings', [])):
        errors.append('selection discrepancies remain unresolved')
    for finding in data.get('selection_findings', []):
        if finding.get('status') != 'user_deferred': continue
        approved = APPROVED_FINDINGS.get(finding.get('kind'))
        ids = finding.get('ids')
        if (approved is None or not isinstance(ids, list) or not ids or
                not all(isinstance(i, str) and i in approved[0] for i in ids) or len(set(ids)) != len(ids)):
            errors.append('unauthorized selection finding deferral: ' + str(finding.get('kind')))
            continue
        for identity in ids:
            entry = index.get(identity, {})
            if entry.get('disposition') != 'excluded' or entry.get('exclusion_reason') != approved[1]:
                errors.append('deferred finding still affects active or missing entry: ' + identity)
    return errors


def receipt_cases(identity, records, evidence_root, upstream_hash, candidate_hash):
    evidence = set()
    errors = []
    if not evidence_root: return evidence, ['missing evidence root']
    if not isinstance(records, list): return evidence, ['invalid receipt bindings: ' + identity]
    root = evidence_root.resolve()
    for record in records:
        if not isinstance(record, dict) or not isinstance(record.get('path'), str):
            errors.append('invalid receipt binding: ' + identity); continue
        path = (root / record['path']).resolve()
        if not path.is_relative_to(root) or not path.is_file():
            errors.append('missing/escaped evidence: ' + identity); continue
        try:
            payload = path.read_bytes()
            if hashlib.sha256(payload).hexdigest() != record.get('sha256'):
                errors.append('evidence hash mismatch: ' + identity); continue
            receipt = json.loads(payload)
        except (OSError, ValueError) as failure:
            errors.append(f'malformed evidence for {identity}: {record["path"]}: {failure}'); continue
        if not isinstance(receipt, dict):
            errors.append('invalid evidence object: ' + identity); continue
        if receipt.get('subject') != identity or receipt.get('status') != 'passed' or receipt.get('upstream_sha256') != upstream_hash:
            errors.append('unbound/failed evidence: ' + identity); continue
        runtime = receipt.get('runtime_artifact_sha256')
        if not isinstance(runtime, str) or not SHA256.fullmatch(runtime) or runtime != candidate_hash:
            errors.append('evidence does not match nominated runtime artifact: ' + identity); continue
        cases = receipt.get('cases')
        if not isinstance(cases, list) or not all(isinstance(case, str) and case for case in cases):
            errors.append('invalid verification case list: ' + identity); continue
        evidence.update(cases)
    return evidence, errors


def validate(data, complete=False, evidence_root=None, candidate_hash=None, *,
             require_resolved_findings=False, require_planned_roster=False):
    errors = []
    if data.get('schema') != 'machine_parts.coverage.v1': errors.append('unsupported schema')
    if data.get('completion_requires_full_roster') is not True: errors.append('full roster must remain mandatory')
    if complete and (not isinstance(candidate_hash, str) or not SHA256.fullmatch(candidate_hash)):
        errors.append('complete verification requires a nominated runtime artifact digest')
    components = data.get('planned_component_ids', [])
    if len(components) != 7 or len(set(components)) != len(components): errors.append('expected seven distinct planned component IDs')
    if data.get('new_component_ceiling') != 12 or len(components) > 12: errors.append('component budget violation')
    if not all(isinstance(i, str) and ID.fullmatch(i) for i in components): errors.append('invalid component identity')
    seen = set()
    entries = data.get('entries', [])
    if not entries: errors.append('empty coverage manifest')
    for entry in entries:
        identity = entry.get('id', '')
        if not ID.fullmatch(identity) or identity in seen: errors.append('invalid/duplicate identity: ' + identity)
        seen.add(identity)
        disposition = entry.get('disposition')
        if disposition not in DISPOSITIONS: errors.append('invalid disposition: ' + identity)
        if disposition == 'excluded':
            reason = entry.get('exclusion_reason')
            if not reason: errors.append('unexplained exclusion: ' + identity)
            elif reason == 'user_deferred_unconfirmed_identity':
                if identity not in USER_DEFERRED: errors.append('outside authorized deferral: ' + identity)
            elif reason == 'user_deferred_closed_acquisition':
                if identity not in USER_DEFERRED_CLOSED: errors.append('outside authorized deferral: ' + identity)
            elif complete: errors.append('exclusion needs source-audit support: ' + identity)
        if not isinstance(entry.get('roles'), dict) or not entry['roles']: errors.append('missing roles: ' + identity)
        else:
            for role, parts in entry['roles'].items():
                if not re.fullmatch(r'[a-z][a-z0-9_]{0,47}', role): errors.append('invalid role: ' + identity)
                if not parts or not all(isinstance(p, str) and ID.fullmatch(p) for p in parts): errors.append('invalid parts: ' + identity)
        if disposition == 'material_dependent' and (not entry.get('adapter') or not entry.get('derived_properties')):
            errors.append('missing runtime contract: ' + identity)
        if disposition == 'recipe_only' and (entry.get('adapter') or entry.get('derived_properties')):
            errors.append('recipe-only item has runtime performance: ' + identity)
        if entry.get('status') not in {'pending', 'implemented', 'verified'}: errors.append('invalid status: ' + identity)
        for key in ['native_recipe_ids', 'pack_recipe_ids']:
            if not isinstance(entry.get(key), list) or not all(ID.fullmatch(i) for i in entry[key]): errors.append('invalid recipe IDs: ' + identity)
        source = data.get('sources', {}).get(identity.split(':')[0])
        if not source or not re.fullmatch(r'[a-f0-9]{64}', source.get('sha256', '')): errors.append('missing pinned source: ' + identity)
        if complete and disposition != 'excluded':
            if entry.get('status') != 'verified' or entry.get('acquisition_audit') != 'verified' or entry.get('native_reference_audit') != 'verified':
                errors.append('incomplete: ' + identity)
                continue
            required = REQUIRED_NATIVE if disposition == 'material_dependent' else {'craft_acquisition', 'preserved_function'}
            if not source or not SHA256.fullmatch(source.get('sha256', '')): continue
            found, receipt_errors = receipt_cases(identity, entry.get('verification', []), evidence_root, source['sha256'], candidate_hash)
            errors.extend(receipt_errors)
            if not required <= found: errors.append('missing verification cases: ' + identity)
    if complete or require_planned_roster:
        missing = PLANNED_ROSTER - seen
        unplanned = seen - PLANNED_ROSTER
        if missing: errors.append('missing planned roster identities: ' + ', '.join(sorted(missing)))
        if unplanned: errors.append('unexpected roster identities: ' + ', '.join(sorted(unplanned)))
    if complete or require_resolved_findings:
        errors.extend(finding_errors(data, {entry['id']: entry for entry in entries if 'id' in entry}))
    if complete and data.get('unexpanded_recipe_only_families'): errors.append('recipe-only families still unexpanded')
    return errors

def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--pack', type=Path, required=True)
    parser.add_argument('--require-complete', action='store_true')
    parser.add_argument('--runtime-artifact', type=Path, help='exact runtime candidate required for full roster verification')
    args = parser.parse_args()
    if args.require_complete and (args.runtime_artifact is None or not args.runtime_artifact.is_file()):
        parser.error('--require-complete requires an existing --runtime-artifact')
    candidate_hash = hashlib.sha256(args.runtime_artifact.read_bytes()).hexdigest() if args.require_complete else None
    data = json.loads((args.pack / 'kubejs/data/machine_parts/coverage.json').read_text())
    errors = validate(data, args.require_complete, Path('build/evidence'), candidate_hash)
    active = [e for e in data['entries'] if e['disposition'] != 'excluded']
    counts = {s: sum(e['status'] == s for e in active) for s in ['pending', 'implemented', 'verified']}
    print(json.dumps({'coverage_entries':len(data['entries']), 'selected_entries':len(active),
                      'user_deferred_entries':sum(e.get('exclusion_reason') in {
                          'user_deferred_unconfirmed_identity', 'user_deferred_closed_acquisition'} for e in data['entries']),
                      'status_counts':counts,
                      'full_roster_accepted':args.require_complete and not errors,
                      'errors':errors}, indent=2))
    return 1 if errors else 0

if __name__ == '__main__':
    raise SystemExit(main())
