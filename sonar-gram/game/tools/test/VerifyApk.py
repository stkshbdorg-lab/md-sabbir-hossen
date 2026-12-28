"""Run after the signed build with Android build-tools on PATH."""
from hashlib import sha256
from pathlib import Path
import json
import subprocess
import sys
import zipfile

output = Path.home() / 'workspace/your_files/sonar-gram-game'
new = Path(sys.argv[1]) if len(sys.argv) > 1 else output / 'sonar-gram-v1.2.9.apk'
old = Path(sys.argv[2]) if len(sys.argv) > 2 else output / 'sonar-gram-v1.2.8.apk'


def signer(apk):
    report = subprocess.check_output(['apksigner', 'verify', '--verbose', '--print-certs', str(apk)], text=True)
    print(apk.name, report, sep=chr(10))
    certs = [s.split()[-1] for s in report.splitlines() if 'certificate SHA-256 digest:' in s and s.startswith('Signer #')]
    assert len(certs) == 1
    return certs[0]


assert signer(old) == signer(new)
package = subprocess.check_output(['aapt2', 'dump', 'badging', str(new)], text=True).splitlines()[0]
print(package)
assert "name='com.sabbir.sonargram'" in package and "versionCode='25'" in package and "versionName='1.2.9'" in package
assert 40_000_000 <= new.stat().st_size <= 50_000_000
base = 'assets/village/'
with zipfile.ZipFile(new) as archive:
    assert archive.testzip() is None
    manifest = json.loads(archive.read(base + 'manifest.json'))
    assert manifest['script'] == sha256(Path('tools/village_assets.py').read_bytes()).hexdigest()
    required = {f'bank{i}.wav' for i in range(6)} | {f'meadow{i}.png' for i in range(9)}
    assert set(manifest['files']) == required
    assert {p for p in archive.namelist() if p.startswith(base)} == {base + name for name in required | {'manifest.json'}}
    size = 0
    for name in sorted(required):
        entry = manifest['files'][name]
        info = archive.getinfo(base + name)
        assert (info.file_size, info.CRC) == (entry['bytes'], entry['crc'])
        print(info.filename, info.file_size, info.compress_size)
        size += info.file_size
    print('Total assets', size)
    assert 'classes.dex' in archive.namelist()
    assert not any(p.lower().endswith(('.keystore', '.jks', '.pem')) for p in archive.namelist())
print('APK bytes', new.stat().st_size)
print('APK SHA-256', sha256(new.read_bytes()).hexdigest())
print('PASS signed upgrade, package, version, size, manifest and archive CRC')
