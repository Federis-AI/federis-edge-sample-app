#!/usr/bin/env python3
"""Inspect default build packaging; this does not establish device behavior."""
import os, subprocess, zipfile
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
sdk = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
assert sdk, 'Set ANDROID_HOME or ANDROID_SDK_ROOT'
aapt = Path(sdk) / 'build-tools/36.0.0/aapt'
for variant,filename in [('debug','app-debug.apk'),('release','app-release-unsigned.apk')]:
    apk = ROOT / 'app/build/outputs/apk' / variant / filename
    with zipfile.ZipFile(apk) as bundle:
        names = bundle.namelist()
        assert not any(name.startswith('lib/') for name in names), 'Native binary unexpectedly packaged'
        assert not any(name.lower().endswith(('.gguf','.litertlm','.safetensors','.onnx','.tflite')) for name in names), 'Model payload unexpectedly packaged'
    permissions = subprocess.check_output([str(aapt),'dump','permissions',str(apk)],text=True)
    for name in ['android.permission.INTERNET','android.permission.READ_SMS','android.permission.RECEIVE_SMS','android.permission.RECORD_AUDIO','android.permission.READ_MEDIA_IMAGES','android.permission.READ_EXTERNAL_STORAGE']:
        assert name not in permissions, 'Forbidden default permission: ' + name
print('PASS debug/release APKs contain no native libraries, weights or sensitive/network permissions')
