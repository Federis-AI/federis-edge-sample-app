#!/usr/bin/env python3
"""Fail closed on unresolved release gates; never publishes or changes visibility."""
import json, subprocess
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
subprocess.run(['python3',str(ROOT/'scripts/verify_source.py')],check=True)
policy = json.loads((ROOT/'release-policy.json').read_text())
exception = policy['kotlin_bsl_exception']
assert policy['scope'] == 'sample-app-source-only'
assert policy['sdk_distribution'] is False and policy['dependency_binary_distribution'] is False and policy['apk_distribution'] is False
assert exception['status'] == 'not-granted-external-dependencies-not-redistributed', 'No new dependency redistribution exception may be assumed'
assert exception['coordinate'] == 'org.jetbrains.kotlin:kotlin-stdlib:2.4.0'
assert exception['sha256'] == 'ccb14ff83fabcb11458b798dbc9824748ccdffeec79c9aba789e6ed1cda86b1c'
assert policy['native_runtime_distribution'] is False and policy['model_distribution'] is False
assert policy['publication_authorized'] is False, 'Preparation must not silently authorize publication'
print('PASS source-only release boundary; no SDK/dependency/APK distribution approval, publication remains a separate owner action')
