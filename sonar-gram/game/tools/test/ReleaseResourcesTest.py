"""Verify packaging inputs without generating Android packages. Only standard Python required."""
import struct
from html import escape
from pathlib import Path
from xml.etree import ElementTree as ET

main = Path('app/src/main')
res = main / 'res'
android = '{http://schemas.android.com/apk/res/android}'
manifest = ET.parse(main/'AndroidManifest.xml').getroot()
app = manifest.find('application')
gradle = Path('app/build.gradle').read_text()
issues = []


def verify(label, ok):
    print(('PASS ' if ok else 'FAIL ') + label)
    if not ok:
        issues.append(label)


def png(path, width, height, alpha=True):
    raw = path.read_bytes()[:26] if path.is_file() else b''
    verify(str(path), raw[:8] == bytes.fromhex('89504e470d0a1a0a') and
           struct.unpack('>IIBB', raw[16:26]) == (width, height, 8, 6 if alpha else 2))


def xml(path):
    return ET.parse(res/path).getroot() if (res/path).exists() else ET.Element('missing')


verify('v1.2.8 permission list', {p.get(android+'name') for p in manifest.findall('uses-permission')} == {'android.permission.VIBRATE', 'android.permission.INTERNET'})
verify('local saves only', app.get(android+'allowBackup') == 'false')
verify('launcher label', app.get(android+'label') == '@string/app_name')
for folder, label in [('values', 'Sonar Gram'), ('values-bn', 'সোনার গ্রাম')]:
    verify(folder+' launcher name', xml(folder+'/strings.xml').findtext("string[@name='app_name']") == label)
verify('version parity', manifest.get(android+'versionCode') == '24' and manifest.get(android+'versionName') == '1.2.8' and
       'versionCode 24' in gradle and "versionName '1.2.8'" in gradle)
verify('platform parity', all(str(n) == manifest.find('uses-sdk').get(android+key+'SdkVersion') and
       f'{key}Sdk {n}' in gradle for key,n in [('min',24),('target',36)]) and 'compileSdk 36' in gradle)
verify('round and normal launcher', all(app.get(android+k)=='@mipmap/ic_launcher' for k in ('icon','roundIcon')))
verify('legacy raster resolution', not (res/'mipmap-anydpi/ic_launcher.xml').exists())
for dpi, size in zip(('ldpi','mdpi','hdpi','xhdpi','xxhdpi','xxxhdpi'), (36,48,72,96,144,192)):
    png(res/f'mipmap-{dpi}/ic_launcher.png',size,size)
    png(res/f'drawable-{dpi}/sg_foreground.png',size*9//4,size*9//4)
for api in (26,33):
    icon = xml(f'mipmap-anydpi-v{api}/ic_launcher.xml')
    layers = {'background':'@color/ic_launcher_background','foreground':'@drawable/sg_foreground'}
    if api==33:
        layers['monochrome']='@drawable/sg_mono'
    verify(f'adaptive icon {api}',icon.tag=='adaptive-icon' and all(icon.find(k) is not None and icon.find(k).get(android+'drawable')==v for k,v in layers.items()))
verify('monochrome silhouette', xml('drawable/sg_mono.xml').tag=='vector')
verify('launch background', xml('drawable/launch.xml').tag=='layer-list')
verify('system splash', xml('values-v31/themes.xml').findtext("style/item[@name='android:windowSplashScreenAnimatedIcon']")== '@mipmap/ic_launcher')
png(Path('store/icon-512.png'),512,512)
png(Path('store/feature-1024x500.png'),1024,500,False)
activity = (main/'java/com/sabbir/sonargram/MainActivity.kt').read_text()
verify('API 24 daily clock', 'java.time.LocalDate' not in activity)
verify('idle menus avoid world render', 'if (screen != UiScreen.MAIN) Renderer.draw' in activity)
verify('v31 theme has base fallback', xml('values/themes.xml').find("style[@name='Theme.SonarGram']") is not None)
for lang in ('bn', 'en'):
    name = 'privacy-'+lang+'.txt'
    content = (main/'assets'/name).read_text().strip()
    verify(lang+' offline and web privacy copies', name in activity and
           all(escape(p) in Path('store/privacy.html').read_text() for p in content.split('\n\n')))
verify('standalone assets included', '-A app/src/main/assets' in Path('build-apk.sh').read_text())
verify('menu seal', (res/'drawable-nodpi/sg_seal.png').is_file() and '"sg_seal"' in activity)
verify('Android 13 back handling', 'registerOnBackInvokedCallback' in activity and app.get(android+'enableOnBackInvokedCallback')=='true')
if issues:
    raise SystemExit(f'{len(issues)} release checks failed')
