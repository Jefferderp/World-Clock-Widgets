"""Read-only audit for Jefferderp/World-Clock-Widgets (GitHub-hosted Linux)."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import time

REPO = 'Jefferderp/World-Clock-Widgets'
REPORT = '.github/release-audit.md'


def due(last, now):
    return last == '' or now // 86400 - int(last) // 86400 >= 30


def pages(endpoint):
    data = subprocess.check_output(['gh', 'api', '--paginate', '--slurp',
                                    f'repos/{REPO}/{endpoint}?per_page=100'])
    result = json.loads(data)
    if not isinstance(result, list) or not result:
        raise ValueError('Missing API page')
    return result


def pending():
    # build.yml publishes on tag pushes only. A tag run may have a null head_branch.
    return any(run['status'] != 'completed' and run['event'] == 'push'
               and run['head_branch'] != 'main'
               for page in pages('actions/workflows/build.yml/runs')
               for run in page['workflow_runs'])


def stable(releases):
    versions = {}
    for item in releases:
        tag = re.fullmatch(r'v([0-9]+)\.([0-9]+)\.([0-9]+)', item['tag_name'])
        if (tag and item['draft'] is False and item['prerelease'] is False
                and item['published_at'] and not re.search(
                    r'alpha|beta|rc|preview|nightly|snapshot|canary|dev|pre[- ]?release|early access',
                    item['name'] or '', re.I)):
            versions[tuple(map(int, tag.groups()))] = item
    return versions[max(versions)] if versions else None


def plan():
    if pending():
        return 'skip'
    releases = []
    for page in pages('releases'):
        if not isinstance(page, list):
            raise ValueError('Invalid releases response')
        releases.extend(page)
    if not releases:
        return 'source'
    if any(item['draft'] for item in releases):
        return 'skip'
    selected = stable(releases)
    if not selected:
        raise ValueError('Releases exist but none is a published stable vX.Y.Z')
    return verify(selected)


def download(asset_id):
    return subprocess.check_output(['gh', 'api', '-H', 'Accept: application/octet-stream',
                                    f'repos/{REPO}/releases/assets/{int(asset_id)}'])


def match_signer(output, pin):
    digests = re.findall(r'^(?:Signer #\d+|V[\d.]+ Signer):? certificate SHA-256 digest: (\S+)$',
                         output, re.MULTILINE)
    if not re.fullmatch('[a-f0-9]{64}', pin) or {d.lower() for d in digests} != {pin}:
        raise ValueError('Missing or unexpected APK signing certificate')


def check_signature(apk):
    pin = Path('.github/signer.sha256').read_text().strip()
    signer = Path(os.environ['ANDROID_HOME']) / 'build-tools/35.0.0/apksigner'
    with tempfile.TemporaryDirectory() as tmp:
        path = Path(tmp) / 'release.apk'
        path.write_bytes(apk)
        output = subprocess.check_output([signer, 'verify', '--verbose', '--print-certs', path],
                                         text=True)
    match_signer(output, pin)
    return pin


def verify(item):
    tag = item['tag_name']
    name = f'WorldClockWidgets-{tag[1:]}.apk'
    if sorted(a['name'] for a in item['assets']) != ['SHA256SUMS', name]:
        raise ValueError(f'Expected exactly two assets: SHA256SUMS and {name}')
    files = {}
    for asset in item['assets']:
        data = download(asset['id'])
        if asset.get('digest') is not None and asset['digest'] != 'sha256:' + hashlib.sha256(data).hexdigest():
            raise ValueError('GitHub asset digest mismatch')
        files[asset['name']] = data
    apk = files[name]
    sha = hashlib.sha256(apk).hexdigest()
    if files['SHA256SUMS'] != f'{sha}  {name}\n'.encode():
        raise ValueError('SHA256SUMS mismatch')
    pin = check_signature(apk)
    return (f'`{tag}` / `{name}`: SHA256SUMS matched `{sha}`; '
            f'apksigner verified pinned certificate SHA-256 `{pin}`.')


def main():
    last = subprocess.check_output(['git', 'log', '-1', '--format=%ct', '--', REPORT], text=True).strip()
    if not due(last, int(time.time())) and os.environ.get('VERIFY_ONLY') != 'true':
        print('Not due yet.')
        return
    result = plan()
    if result == 'skip':
        print('Release pending; deferring until the next daily check.')
        return
    print(result)
    with open(os.environ['GITHUB_OUTPUT'], 'a') as out:
        print(f'result={result}', file=out)


if __name__ == '__main__':
    main()
