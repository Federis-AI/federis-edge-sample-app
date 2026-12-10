#!/usr/bin/env python3
"""Validate user-supplied external SDK artifacts; never downloads or copies SDK code."""
import argparse, json, os, zipfile, xml.etree.ElementTree as ET
from pathlib import Path
ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser()
parser.add_argument('--maven-repo', type=Path, default=os.environ.get('FEDERIS_SDK_MAVEN_REPO'))
args = parser.parse_args()
assert args.maven_repo, 'Obtain SDK separately and set FEDERIS_SDK_MAVEN_REPO; see docs/SDK_SETUP.md'
repo = args.maven_repo.resolve()
assert repo.is_dir() and not repo.is_relative_to(ROOT), 'SDK must exist outside sample tree'
lock = json.loads((ROOT/'community-sdk.lock.json').read_text())
ns = {'m': 'http://maven.apache.org/POM/4.0.0'}
for module in lock['modules']:
    directory = repo / 'com/federis/edge' / module / lock['version']
    prefix = module + '-' + lock['version']
    pom = ET.parse(directory / (prefix+'.pom')).getroot()
    assert pom.findtext('m:groupId',namespaces=ns) == 'com.federis.edge'
    assert pom.findtext('m:artifactId',namespaces=ns) == module
    assert pom.findtext('m:version',namespaces=ns) == lock['version']
    assert 'PolyForm' in ''.join(pom.itertext()), 'Unexpected SDK grant metadata'
    ext = '.aar' if module in ['platform','vector'] else '.jar'
    with zipfile.ZipFile(directory/(prefix+ext)) as bundle:
        names = bundle.namelist()
        assert not any(n.startswith('jni/') or n.endswith(('.so','.gguf','.litertlm')) for n in names)
        assert any(n.endswith('/LICENSE') and 'federis-edge' in n for n in names), 'Missing embedded SDK LICENSE'
        assert any(n.endswith('/ADDITIONAL_PERMISSIONS.md') for n in names)
    metadata = json.loads((directory/(prefix+'.module')).read_text())
    assert metadata['component']['version'] == lock['version']
print('PASS externally obtained public SDK modules and retained upstream notices:', lock['version'])
