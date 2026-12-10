#!/usr/bin/env python3
"""Check the candidate's publishable Git tree, never machine-local build state."""
import hashlib, json, re, subprocess, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
required = ['LICENSE','LICENSING.md','ADDITIONAL_PERMISSIONS.md','NOTICE','THIRD_PARTY.md','SECURITY.md','CONTRIBUTING.md','CODE_OF_CONDUCT.md','community-sdk.lock.json','release-policy.json','.github/workflows/verify.yml']
for name in required:
    assert (ROOT / name).is_file(), 'Missing ' + name
files = subprocess.check_output(['git','ls-files','-z'],cwd=ROOT).decode().split('\0')
assert any(files), 'No tracked public candidate'
for name in filter(None,files):
    path = Path(name)
    assert not any(part in {'.sdk','models','native','sdk','checkpoint.md','memory.md','node_modules','.env'} for part in path.parts), 'Excluded path: ' + name
    assert path.suffix.lower() not in {'.so','.aar','.apk','.gguf','.litertlm','.safetensors','.onnx','.tflite','.pem','.key','.jks','.keystore','.p12','.pfx','.sqlite','.zip'}, 'Excluded payload: ' + name
    if path.suffix == '.jar': assert name == 'gradle/wrapper/gradle-wrapper.jar', 'Only official wrapper binary allowed'
    data = (ROOT / name).read_bytes()
    if path.suffix != '.jar':
        text = data.decode('utf-8')
        if path.suffix == '.kt':
            assert re.search(r'^package com\.federis\.edge\.sample(?:[.\s]|$)', text, re.M), 'SDK implementation namespace is not sample code: ' + name
        # Generic detection; do not embed private local paths or device identifiers in this scanner.
        assert not re.search(r'/(?:Users|home)/[A-Za-z][^\s/]+/',text), 'Machine-local path: ' + name
        assert not re.search(r'(?i)(?:password|api_key|access_token)\s*=\s*["\'][^"\']{16,}',text), 'Review secret-like assignment: ' + name
lock = json.loads((ROOT / 'community-sdk.lock.json').read_text())
assert lock['version'] == '0.1.0-preview.5' and lock['commit'] == '9f417bbd287338a9fcf87b5ec9a144e3542e37f4'
assert lock['sha256'] == 'a2e011f26d0e8fcfb9931966dd2cf35c6f9b7ba5bb7a5ee38a91e98cedd9a8e5'
assert lock['modules'] == ['core','platform','cloud','catalog','rag','vector','assistant']
assert lock['url'].startswith('https://github.com/Federis-AI/federis-edge-community/releases/download/0.1.0-preview.5/')
assert 'litert' not in (ROOT/'app/build.gradle.kts').read_text().lower()
assert 'mlkit' not in (ROOT/'app/build.gradle.kts').read_text().lower()
assert 'ScriptedShowcaseRuntime' not in ''.join(p.read_text() for p in (ROOT/'app/src').rglob('*.kt'))
assert hashlib.sha256((ROOT/'gradle/wrapper/gradle-wrapper.jar').read_bytes()).hexdigest() == '7d3a4ac4de1c32b59bc6a4eb8ecb8e612ccd0cf1ae1e99f66902da64df296172', 'Unreviewed wrapper binary'
assert 'distributionSha256Sum=' in (ROOT/'gradle/wrapper/gradle-wrapper.properties').read_text()
print('PASS public Git-tree source boundary, required files and pinned SDK lock')
