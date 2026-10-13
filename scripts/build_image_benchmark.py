#!/usr/bin/env python3
"""Build an isolated Android image benchmark after explicit license review.
Never changes SDK/app dependencies, never downloads models, never publishes.
"""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess

RUNTIME_COMMIT = 'd637cfb935feb2254898a8f1524046c958f3df80'
GGML_COMMIT = 'd25b121ce1d6ae0c7e62ad080460d9fc1e46dd93'
MODEL_BYTES = 4265146304
MODEL_SHA256 = '6ce0161689b3853acaa03779ec93eafe75a02f4ced659bee03f50797806fa2fa'

def call(*args):
    subprocess.run(args, check=True)

def revision(directory):
    return subprocess.check_output(['git', '-C', str(directory), 'rev-parse', 'HEAD'], text=True).strip()

def model_digest(path):
    if path.stat().st_size != MODEL_BYTES:
        raise ValueError('Incomplete or wrong SD 1.5 weight file; benchmark denied')
    digest = hashlib.sha256()
    with path.open('rb') as file:
        for block in iter(lambda: file.read(1024 * 1024), b''):
            digest.update(block)
    if digest.hexdigest() != MODEL_SHA256:
        raise ValueError('SD 1.5 checksum mismatch; benchmark denied')
    return digest.hexdigest()

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source', type=Path, required=True)
    parser.add_argument('--ndk', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--license-review', type=Path, required=True,
                        help='Reviewed JSON containing approved=true and both pinned commits; not an implicit exception')
    args = parser.parse_args()
    review = json.loads(args.license_review.read_text())
    if review.get('approved') is not True or review.get('runtime_commit') != RUNTIME_COMMIT or review.get('ggml_commit') != GGML_COMMIT:
        raise ValueError('Exact runtime/transitive license review is not approved; no build performed')
    if revision(args.source) != RUNTIME_COMMIT or revision(args.source / 'ggml') != GGML_COMMIT:
        raise ValueError('Runtime source revision differs from reviewed pin')
    toolchain = args.ndk / 'build/cmake/android.toolchain.cmake'
    if not toolchain.is_file():
        raise ValueError('Missing Android NDK toolchain')
    args.output.mkdir(parents=True, exist_ok=True)
    call('cmake', '-S', str(args.source), '-B', str(args.output),
         '-DCMAKE_BUILD_TYPE=Release', f'-DCMAKE_TOOLCHAIN_FILE={toolchain}',
         '-DANDROID_ABI=arm64-v8a', '-DANDROID_PLATFORM=android-26',
         '-DANDROID_STL=c++_static', '-DSD_BUILD_EXAMPLES=ON', '-DSD_WEBP=OFF',
         '-DSD_WEBM=OFF', '-DSD_VULKAN=OFF', '-DSD_METAL=OFF', '-DGGML_OPENMP=OFF',
         '-DGGML_NATIVE=OFF')
    call('cmake', '--build', str(args.output), '--target', 'sd-cli', '--parallel', '4')
    print('Built CPU benchmark only. Model generation and app governance remain unverified.')

if __name__ == '__main__':
    main()
