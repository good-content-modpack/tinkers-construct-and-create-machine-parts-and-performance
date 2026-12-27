import copy
import importlib.util
from pathlib import Path
import tempfile
import unittest
import sys
import hashlib
import json
from zipfile import ZipFile

SCRIPTS = Path(__file__).resolve().parents[1]
def load(name):
    spec = importlib.util.spec_from_file_location(name, SCRIPTS / (name + '.py'))
    module = importlib.util.module_from_spec(spec); sys.modules[name] = module; spec.loader.exec_module(module)
    return module
identity = load('source_identity')
load('build_coverage_manifest')
coverage = load('coverage')
native = load('native_receipt')
create_identity = load('create_fixture_identity')

class SourceIdentityTests(unittest.TestCase):
    def test_dirty_production_changes_but_tests_and_build_do_not(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); (root / 'src/main').mkdir(parents=True)
            code = root / 'src/main/Test.java'; code.write_text('one')
            before = identity.fingerprint(root)
            (root / 'build').mkdir(); (root / 'build/output.jar').write_bytes(b'ignored')
            (root / 'src/test').mkdir(); (root / 'src/test/Test.java').write_text('test')
            self.assertEqual(before, identity.fingerprint(root))
            code.write_text('two')
            self.assertNotEqual(before, identity.fingerprint(root))
            self.assertIn('commit=source-snapshot-sha256:', identity.metadata(root))
    def test_runtime_markdown_is_a_production_input(self):
        self.assertTrue(identity.production('src/main/resources/guide.md'))
        self.assertFalse(identity.production('docs/guide.md'))
        self.assertFalse(identity.production('src/test/java/Test.java'))
        self.assertTrue(identity.production('gradle/wrapper/gradle-wrapper.jar'))

class NativeReceiptTests(unittest.TestCase):
    def test_wrong_population_and_source_drift_fail(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); fixture = root / 'build/gametest/fresh'; fixture.mkdir(parents=True)
            (root / 'build/classes/java/main').mkdir(parents=True)
            (root / 'build/resources/main/META-INF').mkdir(parents=True)
            (fixture / 'logs').mkdir(); log = fixture / 'logs/latest.log'
            log.write_text('9 GAME TESTS COMPLETE\nAll 9 required tests passed\nGame test server shutting down')
            (fixture / 'runtime-classpath.txt').write_text('')
            (fixture / 'fixture-inputs.txt').write_text(str(root / 'build/classes/java/main'))
            (root / 'build/resources/main/META-INF/better-content-source.properties').write_text(identity.metadata(root))
            with self.assertRaises(ValueError): native.receipt(root, fixture, 8)
            result = native.receipt(root, fixture, 9)
            self.assertFalse(result['full_roster_accepted'])
            self.assertEqual('forge_userdev', result['launch_mode'])
            (root / 'changed.java').write_text('production changed')
            with self.assertRaises(ValueError): native.receipt(root, fixture, 9)
    def test_failed_or_missing_shutdown_is_not_a_pass(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); (root / 'logs').mkdir()
            for text in ['9 GAME TESTS COMPLETE\n1 required tests failed',
                         '9 GAME TESTS COMPLETE\nAll 9 required tests passed']:
                (root / 'logs/latest.log').write_text(text)
                with self.assertRaises(ValueError): native.receipt(root, root, 9)

class CreateFixtureIdentityTests(unittest.TestCase):
    def test_source_and_hook_bytes_are_bound_to_public_pin(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); public = root / 'create.jar'; slim = root / 'slim.jar'; pin = root / 'create.pw.toml'
            def archive(path, altered=False):
                with ZipFile(path, 'w') as jar:
                    jar.writestr('META-INF/MANIFEST.MF', 'Git-Hash: fixture-revision\n')
                    for index, name in enumerate(create_identity.CLASSES):
                        jar.writestr('com/simibubi/create/' + name + '.class', b'changed' if altered and index == 0 else b'same')
            archive(public); archive(slim)
            pin.write_text('filename="create.jar"\n[download]\nhash-format="sha1"\nhash="' + hashlib.sha1(public.read_bytes()).hexdigest() + '"\n')
            result = create_identity.verify(pin, slim, root)
            self.assertEqual(13, len(result['matching_classes']))
            self.assertFalse(result['pack_runtime_accepted'])
            archive(slim, altered=True)
            with self.assertRaises(ValueError): create_identity.verify(pin, slim, root)
            public.write_bytes(b'not the pinned artifact')
            with self.assertRaises(ValueError): create_identity.verify(pin, slim, root)

class CoverageTests(unittest.TestCase):
    def fixture(self):
        return {'schema':'machine_parts.coverage.v1', 'completion_requires_full_roster':True,
            'new_component_ceiling':12, 'planned_component_ids':['test:component_' + str(i) for i in range(7)],
            'sources':{'test':{'sha256':'a'*64}}, 'unexpanded_recipe_only_families':[],
            'entries':[{'id':'test:drill', 'roles':{'head':['tconstruct:pick_head']},
                'disposition':'material_dependent', 'adapter':'test:cutting', 'derived_properties':['rate'],
                'status':'pending', 'acquisition_audit':'pending', 'native_reference_audit':'pending',
                'native_recipe_ids':['test:drill'], 'pack_recipe_ids':[], 'verification':[]}]}
    def test_selection_is_not_acceptance(self):
        data = self.fixture()
        self.assertEqual([], coverage.validate(data))
        self.assertTrue(coverage.validate(data, complete=True))
    def test_changing_a_completion_flag_does_not_create_evidence(self):
        data = self.fixture(); entry = data['entries'][0]
        entry.update(status='verified', acquisition_audit='verified', native_reference_audit='verified')
        self.assertTrue(coverage.validate(data, complete=True))
    def test_deferral_does_not_accept_or_hide_remaining_work(self):
        data = self.fixture(); data['selection_findings'] = [{'status':'user_deferred'}]
        errors = coverage.validate(data, complete=True)
        self.assertIn('incomplete: test:drill', errors)
        self.assertNotIn('selection discrepancies remain unresolved', errors)
        data['entries'][0].update(disposition='excluded', exclusion_reason='user_deferred_unconfirmed_identity')
        self.assertTrue(any('outside authorized deferral' in error for error in coverage.validate(data)))
    def test_planned_roster_requires_even_explicitly_excluded_entries(self):
        data = self.fixture()
        template = data['entries'][0]
        data['entries'] = [dict(template, id=identity) for identity in sorted(coverage.PLANNED_ROSTER)]
        excluded = sorted(coverage.USER_DEFERRED_CLOSED)[0]
        next(entry for entry in data['entries'] if entry['id'] == excluded).update(
            disposition='excluded', exclusion_reason='user_deferred_closed_acquisition')
        self.assertFalse(any('roster identities' in error for error in coverage.validate(data, complete=True)))
        data['entries'] = [entry for entry in data['entries'] if entry['id'] != excluded]
        self.assertIn('missing planned roster identities: ' + excluded, coverage.validate(data, complete=True))

    def test_active_acquisition_discrepancy_cannot_be_relabelled_as_deferred(self):
        data = self.fixture()
        data['selection_findings'] = [{'kind':'missing_asset_evidence', 'status':'user_deferred', 'ids':['test:drill']}]
        errors = coverage.validate(data, require_resolved_findings=True)
        self.assertIn('unauthorized selection finding deferral: missing_asset_evidence', errors)
        approved = 'vs_clockwork:gas_tank'
        data['selection_findings'][0]['ids'] = [approved]
        entry = data['entries'][0]
        entry['id'] = approved
        self.assertIn('deferred finding still affects active or missing entry: ' + approved,
                      coverage.validate(data, require_resolved_findings=True))
        entry.update(disposition='excluded', exclusion_reason='user_deferred_unconfirmed_identity')
        self.assertEqual([], coverage.finding_errors(data, {approved:entry}))

    def test_only_same_candidate_receipts_can_fill_required_cases(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            subject, upstream, candidate, alternate = 'test:drill', 'a'*64, 'b'*64, 'c'*64
            required = {'native_accounting', 'inventory_safety'}
            def record(name, cases, digest):
                payload = json.dumps({'subject':subject, 'status':'passed', 'upstream_sha256':upstream,
                                      'runtime_artifact_sha256':digest, 'cases':cases}).encode()
                (root / name).write_bytes(payload)
                return {'path':name, 'sha256':hashlib.sha256(payload).hexdigest()}
            first = record('first.json', ['native_accounting'], candidate)
            other = record('second.json', ['inventory_safety'], alternate)
            found, errors = coverage.receipt_cases(subject, [first, other], root, upstream, candidate)
            self.assertEqual({'native_accounting'}, found)
            self.assertTrue(errors)
            self.assertFalse(required <= found)
            second = record('second.json', ['inventory_safety'], candidate)
            found, errors = coverage.receipt_cases(subject, [first, second], root, upstream, candidate)
            self.assertEqual([], errors)
            self.assertEqual(required, found)

    def test_malformed_or_mapping_cases_are_not_counted(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            subject, upstream, candidate = 'test:drill', 'a'*64, 'b'*64
            mapping = {'subject':subject, 'status':'passed', 'upstream_sha256':upstream,
                       'runtime_artifact_sha256':candidate, 'cases':{'inventory_safety':False}}
            for payload in (b'bad json', b'[]', json.dumps(mapping).encode()):
                (root / 'invalid.json').write_bytes(payload)
                binding = {'path':'invalid.json', 'sha256':hashlib.sha256(payload).hexdigest()}
                found, errors = coverage.receipt_cases(subject, [binding], root, upstream, candidate)
                self.assertEqual(set(), found)
                self.assertTrue(all(subject in error for error in errors))
                self.assertTrue(errors)

    def test_duplicates_and_budget_rejected(self):
        data = self.fixture(); data['entries'].append(copy.deepcopy(data['entries'][0]))
        self.assertTrue(coverage.validate(data))
        data = self.fixture(); data['new_component_ceiling'] = 13
        self.assertTrue(coverage.validate(data))
    def test_recipe_only_cannot_claim_runtime_effects(self):
        data = self.fixture(); data['entries'][0]['disposition'] = 'recipe_only'
        self.assertTrue(coverage.validate(data))
    def test_unknown_registry_identity_rejected(self):
        data = self.fixture(); data['entries'][0]['id'] = 'not a registry id'
        self.assertTrue(coverage.validate(data))

if __name__ == '__main__': unittest.main()
