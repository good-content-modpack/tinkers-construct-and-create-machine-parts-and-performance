import copy
import importlib.util
from pathlib import Path
import tempfile
import unittest
from unittest.mock import patch
from io import BytesIO
import sys
import hashlib
import json
import subprocess
from zipfile import ZipFile

SCRIPTS = Path(__file__).resolve().parents[1]
def load(name):
    spec = importlib.util.spec_from_file_location(name, SCRIPTS / (name + '.py'))
    module = importlib.util.module_from_spec(spec); sys.modules[name] = module; spec.loader.exec_module(module)
    return module
identity = load('source_identity')
build_coverage = load('build_coverage_manifest')
coverage = load('coverage')
native = load('native_receipt')
create_identity = load('create_fixture_identity')
client_prepare = load('prepare_client_fixture')
load('screenshot_png')
client_receipt = load('client_receipt')
adpother = load('prepare_adpother_fieldmap')
bumblezone = load('prepare_bumblezone_userdev')

class ArchiveBoundaryTests(unittest.TestCase):
    def test_only_datapack_recipes_contribute_output_ids(self):
        content = BytesIO()
        with ZipFile(content, 'w') as jar:
            jar.writestr('data/create/recipes/nested/real.json', '{"result": {"item": "test:output"}}')
            jar.writestr('data/create/advancements/recipes/invalid.json', 'not JSON')
            jar.writestr('data/create/loot_tables/recipes/not_a_recipe.json', '{"result": "test:output"}')
        output = {}
        with ZipFile(content) as jar:
            build_coverage.collect_recipe_outputs(jar, output)
        self.assertEqual({'test:output': {'create:nested/real'}}, output)

    def test_provenance_counts_partition_verified_entries(self):
        original = {'a.class': b'one', adpother.HOOK: b'old', 'keep': b'still here'}
        revised = original | {adpother.HOOK: b'new'}
        counts = adpother.entry_counts(original, revised)
        self.assertEqual([adpother.HOOK], counts['entry_byte_changes'])
        self.assertEqual(counts['entry_count'], counts['preserved_entry_count'] + len(counts['entry_byte_changes']))
        self.assertEqual(2, counts['preserved_entry_count'])

    def test_interrupted_immutable_write_is_retryable_and_no_clobber(self):
        with tempfile.TemporaryDirectory() as root:
            dest = Path(root) / 'output.jar'
            with patch.object(bumblezone.os, 'fsync', side_effect=OSError('disk full')):
                with self.assertRaisesRegex(OSError, 'disk full'):
                    bumblezone.publish(dest, b'first')
            self.assertEqual([], list(dest.parent.iterdir()))
            bumblezone.publish(dest, b'complete')
            bumblezone.publish(dest, b'complete')
            with self.assertRaisesRegex(ValueError, 'different existing'):
                bumblezone.publish(dest, b'other')
            self.assertEqual(b'complete', dest.read_bytes())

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

    def test_ignored_production_resources_and_wrapper_still_bind(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            subprocess.run(['git', 'init', '-q'], cwd=root, check=True)
            (root / '.gitignore').write_text('run/\n*.jar\n')
            resource = root / 'src/main/resources/data/machine_parts/run/override.json'
            wrapper = root / 'gradle/wrapper/gradle-wrapper.jar'
            for path in (resource, wrapper):
                path.parent.mkdir(parents=True)
                path.write_bytes(b'original')
                subprocess.run(['git', 'check-ignore', '-q', str(path)], cwd=root, check=True)
            for path in (resource, wrapper):
                before = identity.fingerprint(root)
                path.write_bytes(b'new')
                self.assertNotEqual(before, identity.fingerprint(root))

class NativeReceiptTests(unittest.TestCase):
    def test_wrong_population_and_source_drift_fail(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); fixture = root / 'build/gametest/fresh'; fixture.mkdir(parents=True)
            (root / 'build/classes/java/main').mkdir(parents=True)
            (root / 'build/resources/main/META-INF').mkdir(parents=True)
            (fixture / 'logs').mkdir(); log = fixture / 'logs/latest.log'
            roster = [f'test_{i}' for i in range(9)]
            log.write_text('MANUFACTURING_NATIVE_ROSTER ' + ','.join(roster) +
                           '\n9 GAME TESTS COMPLETE\nAll 9 required tests passed\nGame test server shutting down')
            (fixture / 'runtime-classpath.txt').write_text('')
            (fixture / 'fixture-inputs.txt').write_text(str(root / 'build/classes/java/main'))
            (root / 'build/resources/main/META-INF/better-content-source.properties').write_text(identity.metadata(root))
            with self.assertRaises(ValueError): native.receipt(root, fixture, 8, 'core', roster)
            result = native.receipt(root, fixture, 9, 'core', roster)
            self.assertEqual(roster, result['test_ids'])
            self.assertFalse(result['full_roster_accepted'])
            self.assertEqual('forge_userdev', result['launch_mode'])
            (root / 'changed.java').write_text('production changed')
            with self.assertRaises(ValueError): native.receipt(root, fixture, 9, 'core', roster)
    def test_failed_or_missing_shutdown_is_not_a_pass(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); (root / 'logs').mkdir()
            for text in ['9 GAME TESTS COMPLETE\n1 required tests failed',
                         '9 GAME TESTS COMPLETE\nAll 9 required tests passed']:
                (root / 'logs/latest.log').write_text(text)
                with self.assertRaises(ValueError): native.receipt(root, root, 9, 'core', [])

    def test_same_count_roster_substitution_and_missing_declaration_fail(self):
        with self.assertRaisesRegex(ValueError, 'Discovered native test IDs'):
            native.assert_roster('MANUFACTURING_NATIVE_ROSTER alpha,gamma\n', 2, ['alpha', 'beta'])
        with self.assertRaisesRegex(ValueError, 'Discovered native test IDs'):
            native.assert_roster('All 2 required tests passed\n', 2, ['alpha', 'beta'])
        native.assert_roster('[test/INFO] MANUFACTURING_NATIVE_ROSTER alpha,beta\n', 2, ['beta', 'alpha'])

    def test_positive_profiles_require_nonempty_explicit_manifests(self):
        with tempfile.TemporaryDirectory() as d:
            fixture = Path(d)
            native.require_profile_manifests(fixture, 'core')
            for name in ['production-scripts.txt', 'production-pack-inputs.txt', 'native-owner-inputs.txt']:
                profile = 'fluids' if name.startswith('native-owner') else 'create'
                with self.assertRaisesRegex(ValueError, name):
                    native.require_profile_manifests(fixture, profile)
                (fixture / name).write_text('\n')
                with self.assertRaisesRegex(ValueError, name):
                    native.require_profile_manifests(fixture, profile)
                (fixture / name).write_text('bound fixture value\n')
            native.require_profile_manifests(fixture, 'fluids')

    def test_receipt_checks_copied_pack_input_against_staging_digest(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            fixture, pack = root / 'fixture', root / 'pack'
            relative = 'data/example/recipes/test.json'
            staged, source = fixture / 'kubejs' / relative, pack / relative
            for path in (staged, source):
                path.parent.mkdir(parents=True)
                path.write_text('original')
            expected = native.sha(source)
            (fixture / 'production-pack-inputs.txt').write_text(f'{relative}\t{expected}\n')
            self.assertEqual({relative: expected}, native.pack_entries(pack, fixture))
            staged.write_text('not what was staged')
            with self.assertRaisesRegex(ValueError, 'Staged pack data'):
                native.pack_entries(pack, fixture)
            staged.write_text('original')
            source.write_text('changed after staging')
            with self.assertRaisesRegex(ValueError, 'Production pack data'):
                native.pack_entries(pack, fixture)

class ClientFixtureInputTests(unittest.TestCase):
    def fixture(self, root):
        source, target = root / 'build/gametest/input', root / 'build/client-fixture/new'
        world, log = source / 'world', source / 'logs/latest.log'
        world.mkdir(parents=True)
        log.parent.mkdir()
        log.write_text('original execution')
        (world / 'level.dat').write_bytes(b'synthetic world bytes')
        receipt = {'status':'passed', 'scope':'core_create_drill_sifter_userdev',
                   'fixture_id':source.name, 'log_sha256':native.sha(log)}
        (source / 'execution.json').write_text(json.dumps(receipt))
        return source, target, world, log, receipt

    def test_receipt_must_match_fixture_and_log(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d)
            source, target, _, log, receipt = self.fixture(root)
            (source / 'execution.json').write_text(json.dumps(dict(receipt, fixture_id='different-run')))
            with self.assertRaisesRegex(ValueError, 'selected fixture and log'):
                client_prepare.prepare(root, source, target)
            (source / 'execution.json').write_text(json.dumps(receipt))
            log.write_text('another run')
            with self.assertRaisesRegex(ValueError, 'selected fixture and log'):
                client_prepare.prepare(root, source, target)
            self.assertFalse(target.exists())
            log.write_text('original execution')
            client_prepare.prepare(root, source, target)
            self.assertTrue((target / 'saves/manufacturing/level.dat').is_file())

    def test_world_root_and_child_symlinks_fail_without_creating_target(self):
        for root_link in (True, False):
            with self.subTest(root_link=root_link), tempfile.TemporaryDirectory() as d:
                root = Path(d)
                source, target, world, _, _ = self.fixture(root)
                other = root / 'outside'
                if root_link:
                    world.rename(other)
                    world.symlink_to(other, target_is_directory=True)
                else:
                    other.mkdir()
                    (world / 'region').symlink_to(other, target_is_directory=True)
                with self.assertRaises(ValueError):
                    client_prepare.prepare(root, source, target)
                self.assertFalse(target.exists())

class ClientReceiptTests(unittest.TestCase):
    def test_client_cannot_credit_recompiled_fixture_bytecode(self):
        with tempfile.TemporaryDirectory() as d:
            root = Path(d); fixture = root / 'build/client-fixture/input'; fixture.mkdir(parents=True)
            classes = root / 'build/classes/java/clientFixture'; classes.mkdir(parents=True)
            resources = root / 'build/resources/main/META-INF'; resources.mkdir(parents=True)
            artifact = classes / 'Witness.class'; artifact.write_bytes(b'loaded class')
            (resources / 'better-content-source.properties').write_text(identity.metadata(root))
            (fixture / 'fixture-inputs.txt').write_text(str(classes))
            (fixture / 'runtime-classpath.txt').write_text('')
            (fixture / 'client-input.json').write_text('{}')
            (fixture / 'client-witness.json').write_text(json.dumps({'status':'passed', 'pack_runtime_accepted':False,
                'scope':'isolated_userdev_v2_drill_sifter_client'}))
            client_receipt.capture(root, fixture)
            artifact.write_bytes(b'recompiled while the client was running')
            with self.assertRaisesRegex(ValueError, 'changed after the prelaunch snapshot'):
                client_receipt.finish(root, fixture)
            self.assertFalse((fixture / 'execution.json').exists())

class CreateFixtureIdentityTests(unittest.TestCase):
    def test_only_main_manifest_section_can_supply_revision(self):
        entry = b'Name: test.class\r\nGit-Hash: correct\r\n'
        self.assertEqual('other', create_identity.main_revision(b'Git-Hash: other\r\n\r\n' + entry))
        self.assertIsNone(create_identity.main_revision(b'Manifest-Version: 1.0\r\n\r\n' + entry))
        self.assertEqual('correct', create_identity.main_revision(b'Git-Hash: cor\r\n rect\r\n\r\n' + entry))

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

class AdpotherMappedTests(unittest.TestCase):
    def test_patched_raw_classes_cannot_claim_mapped_provenance(self):
        raw = {adpother.HOOK: adpother.BEFORE, adpother.RESOURCE:b'coremods', 'META-INF/mods.toml':b'mods',
               'example/Hook.class':b'raw classes'}
        pinned = dict(raw); pinned['example/Hook.class'] = b'mapped classes'
        candidate = dict(pinned); candidate[adpother.HOOK] = adpother.AFTER
        adpother.check_mapped_entries(raw, pinned, candidate)
        raw_candidate = dict(raw); raw_candidate[adpother.HOOK] = adpother.AFTER
        with self.assertRaisesRegex(ValueError, 'pinned mapped inventory'):
            adpother.check_mapped_entries(raw, pinned, raw_candidate)
        candidate['example/Other.class'] = candidate.pop('example/Hook.class')
        with self.assertRaisesRegex(ValueError, 'pinned mapped inventory'):
            adpother.check_mapped_entries(raw, pinned, candidate)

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
