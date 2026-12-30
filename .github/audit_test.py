"""Offline checks: python3 -B .github/audit_test.py"""
import hashlib
import io
import unittest
from unittest.mock import mock_open, patch

import audit


def release(version='1.0.0', **changes) -> dict:
    return dict({'tag_name': 'v' + version, 'name': 'World Clock Widgets',
                 'draft': False, 'prerelease': False, 'published_at': '2026-01-01T00:00:00Z'},
                **changes)


class AuditTest(unittest.TestCase):
    def test_stable_only(self):
        early = [release('3.0.0', prerelease=True), release('3.0.0-beta'),
                 release('3.0.0', name='PreAlpha'), release('3.0.0', name='PreBeta'),
                 release('3.0.0', name='Widgets RC1'), release('3.0.0', name='nightly'),
                 release('3.0.0', name='Preview'), release('3.0.0', published_at=None)]
        self.assertIsNone(audit.stable(early))
        latest = release('1.10.0')
        self.assertEqual(audit.stable([latest, *early, release('1.9.0')]), latest)

    def test_defer_pending(self):
        run = {'status': 'queued', 'event': 'push', 'head_branch': 'v1.0.0'}
        with patch.object(audit, 'pages', return_value=[{'workflow_runs': [run]}]) as api:
            self.assertTrue(audit.pending())
            api.assert_called_with('actions/workflows/build.yml/runs')
            run['head_branch'] = 'main'
            self.assertFalse(audit.pending())
            run.update(head_branch='v1.0.0', status='completed')
            self.assertFalse(audit.pending())

    def test_empty_vs_draft_vs_error(self):
        with patch.object(audit, 'pending', return_value=False), patch.object(audit, 'pages') as api:
            api.return_value = [[]]
            self.assertEqual(audit.plan(), 'source')
            api.return_value = [[release(draft=True), release()]]
            self.assertEqual(audit.plan(), 'skip')
            api.side_effect = RuntimeError('API error')
            with self.assertRaises(RuntimeError):
                audit.plan()

    def test_published_apk(self):
        name = 'WorldClockWidgets-1.0.0.apk'
        apk = b'fixture'
        sha = hashlib.sha256(apk).hexdigest()
        sums = f'{sha}  {name}\n'.encode()
        target = release(assets=[{'name': name, 'id': 11, 'digest': 'sha256:' + sha},
                                 {'name': 'SHA256SUMS', 'id': 12}])
        with patch.object(audit, 'download', side_effect={11: apk, 12: sums}.__getitem__), \
                patch.object(audit, 'check_signature', return_value='a' * 64) as sign:
            result = audit.verify(target)
            for text in [sha, name, 'v1.0.0', 'a' * 64]:
                self.assertIn(text, result)
            sign.assert_called_once_with(apk)
            sign.side_effect = ValueError('bad signature')
            with self.assertRaisesRegex(ValueError, 'bad signature'):
                audit.verify(target)
            target['assets'][0]['digest'] = 'sha256:' + '0' * 64
            with self.assertRaisesRegex(ValueError, 'digest'):
                audit.verify(target)
        for wrong in (b'', sums + sums, sums.replace(b'1.0.0', b'2.0.0'), b'0' * 64 + sums[64:]):
            with patch.object(audit, 'download', side_effect={11: apk, 12: wrong}.__getitem__), \
                    self.assertRaisesRegex(ValueError, 'SHA256SUMS'):
                target['assets'][0].pop('digest', None)
                audit.verify(target)
        for assets in [[], target['assets'][:1], target['assets'][1:], target['assets'] * 2]:
            with self.assertRaisesRegex(ValueError, 'assets'):
                audit.verify(release(assets=assets))

    def test_pinned_signer(self):
        pin = 'a' * 64
        old = f'Signer #1 certificate SHA-256 digest: {pin}\n'
        new = f'V3.0 Signer: certificate SHA-256 digest: {pin}\n'
        for output in [old, new, old + new]:
            audit.match_signer(output, pin)
        for output in ['', old.replace(pin, 'b' * 64), old + new.replace(pin, 'b' * 64)]:
            with self.assertRaises(ValueError):
                audit.match_signer(output, pin)

    @patch.dict('os.environ', {'GITHUB_OUTPUT': 'output', 'VERIFY_ONLY': 'false'})
    @patch('builtins.open', new_callable=mock_open)
    @patch.object(audit, 'plan')
    @patch('sys.stdout', new_callable=io.StringIO)
    @patch('subprocess.check_output', return_value='')
    def test_only_success_enables_report(self, log, messages, plan, output):
        plan.side_effect = RuntimeError('bad release')
        with self.assertRaises(RuntimeError):
            audit.main()
        output.assert_not_called()
        plan.side_effect = None
        plan.return_value = 'skip'
        audit.main()
        output.assert_not_called()
        plan.return_value = 'verified'
        audit.main()
        output().write.assert_any_call('result=verified')
        output.reset_mock()
        log.return_value = str(int(audit.time.time()))
        audit.main()
        self.assertIn('Not due yet.', messages.getvalue())
        output.assert_not_called()
        log.assert_called_with(['git', 'log', '-1', '--format=%ct', '--',
                                '.github/release-audit.md'], text=True)

    def test_first_repeat_and_utc_boundary(self):
        last = 100 * 86400 + 86399
        self.assertTrue(audit.due('', last))
        self.assertFalse(audit.due(str(last), last))
        self.assertFalse(audit.due(str(last), 130 * 86400 - 1))
        self.assertTrue(audit.due(str(last), 130 * 86400))
        with self.assertRaises(ValueError):
            audit.due('invalid', last)


if __name__ == '__main__':
    unittest.main()
