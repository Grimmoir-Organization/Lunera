"""Compare previous.apk and patch.apk on a fresh API 32 emulator with adb."""

import re
import subprocess as sp
import time
import wave
import xml.etree.ElementTree as ET
from pathlib import Path


def adb(*a):
    return sp.check_output(['adb', *map(str, a)], timeout=50)


def shell(*a):
    return adb('shell', *a).decode(errors='replace')


def touch(*a):
    shell('input', *a)
    time.sleep(1)


def back():
    touch('keyevent', 4)


def swipe():
    touch('swipe', 326, 1110, 326, 362, 180)


def snap(label):
    global nodes
    time.sleep(1)
    for attempt in range(3):
        xml = adb('exec-out', 'uiautomator', 'dump', '/dev/tty')
        if b'</hierarchy>' in xml:
            break
        time.sleep(2)
    Path('evidence/' + label + '.png').write_bytes(adb('exec-out', 'screencap', '-p'))
    xml = xml[:xml.index(b'</hierarchy>') + 12]
    Path('evidence/' + label + '.xml').write_bytes(xml)
    nodes = []
    for n in ET.fromstring(xml).iter('node'):
        a = n.attrib
        x, y, r, b = map(int, re.findall('\\d+', a['bounds']))
        for k in ['text', 'content-desc']:
            if a[k] and r > x and (b > y):
                nodes.append((a[k], (x + r) // 2, (y + b) // 2))
    print(label, [(v[:40], x, y) for v, x, y in nodes][:35])


def hits(pat):
    return [v for v in nodes if re.search(pat, v[0], re.I)]


def tap(pat, i=0):
    a = hits(pat)
    if not a:
        raise AssertionError(pat)
    touch('tap', *a[i][1:])


def launch():
    shell('monkey', '-p', 'org.grimmoir.lunera', '-c', 'android.intent.category.LAUNCHER', '1')
    time.sleep(6)


def run():
    shell('setprop', 'debug.hwui.renderer', 'skiagl')
    shell('wm', 'size', '720x1600')
    shell('wm', 'density', '320')
    shell('cmd', 'uimode', 'night', 'yes')

    # Three folders with one identically named recording in each.
    for i in range(36):
        folder = ['Amber', 'Blue', 'Coral'][i % 3]
        title = 'Echo' if i < 3 else 'Track%02d' % i
        file = '/sdcard/Music/' + folder + '/' + title + '.wav'
        with wave.open('audio.wav', 'wb') as w:
            w.setparams((1, 2, 8000, 0, 'NONE', ''))
            w.writeframes(bytes(16000 * (65 + i)))
        shell('mkdir', '-p', '/sdcard/Music/' + folder)
        adb('push', 'audio.wav', file)
        shell('am', 'broadcast', '-a', 'android.intent.action.MEDIA_SCANNER_SCAN_FILE', '-d', 'file://' + file)
    print(adb('install', '-g', 'previous.apk'))
    launch()
    snap('01welcome')
    for i in range(3):
        if not hits('^Next$'):
            break
        tap('^Next$')
        snap('02next' + str(i))
    tap('^Music folders$|Add folder')
    snap('03choose')
    for name in ['Amber', 'Blue', 'Coral']:
        tap('^' + name + '$')
    snap('04selected')
    tap('^Done · 3')
    snap('05ready')
    tap('Get Started')
    time.sleep(6)
    snap('06library')
    if hits('^OK$'):
        tap('^OK$')
        snap('07loaded')
    tap('^Echo')
    time.sleep(2)
    snap('08playing')
    for i in range(12):
        swipe()
    snap('09end')
    assert hits('Track35')
    controls = ['Search songs', 'Find current or last-played song', 'Shuffle', 'Sort']
    before = {name: hits('^' + name + '$')[0][1:] for name in controls}
    shell('am', 'force-stop', 'org.grimmoir.lunera')

    # Keep all on-device data while replacing only the APK.
    print(adb('install', '-r', 'patch.apk'))
    info = shell('dumpsys', 'package', 'org.grimmoir.lunera')
    assert 'versionCode=20116' in info and 'versionName=2.1.10.3' in info
    launch()
    snap('10upgrade')
    if hits('^OK$'):
        tap('^OK$')
        snap('11home')
    if hits('^Echo$'):
        tap('^Echo$')
        snap('11playing')
    for i in range(12):
        swipe()
    time.sleep(2)
    snap('12end')
    after = {name: hits('^' + name + '$')[0][1:] for name in controls}
    print('Stable and rebuilt control locations', before, after)
    assert before == after
    assert all((hits('^' + x + '$') for x in ['Search songs', 'Find current or last-played song', 'Shuffle', 'Sort', 'Track35']))
    for i in range(2):
        swipe()
    snap('12limit')
    assert hits('Track35')
    tap('Song options', -1)
    snap('12menu')
    back()
    snap('12again')
    tap('Search songs')
    snap('13search')
    touch('text', 'Echo')
    snap('14echo')
    assert len(hits('^Echo$')) >= 3
    tap('^Echo$', 2)
    snap('15result')
    tap('Close search')
    snap('16return')
    assert hits('Track35')
    if hits('Find current or last-played song'):
        tap('Find current or last-played song')
        snap('17focus')
    if hits('^Shuffle$'):
        tap('^Shuffle$')
        snap('18shuffle')
    if hits('^Sort$'):
        tap('^Sort$')
        snap('18sort')
        if not hits('^Search songs$') or hits('Artist|Name|Descending|Title'):
            back()
    touch('tap', 642, 168)
    snap('19settings')
    tap('^Library$')
    snap('20library')
    tap('Folders in All Songs')
    snap('21folders')
    tap('Blue')
    snap('22change')
    tap('^Done$')
    snap('23save')
    assert hits('^Saved$')
    back()
    back()
    back()
    time.sleep(2)
    snap('24refresh')
    assert hits('^24 songs$'), 'folder refresh'
    tap('Search songs')
    touch('text', 'zzzz')
    snap('25empty')
    tap('Close search')
    touch('tap', 642, 168)
    snap('26settings')
    tap('^Library$')
    snap('27library')
    tap('Folders in All Songs')
    snap('28saved')
    tap('Include all')
    snap('29include')
    tap('^Done$')
    snap('30saved')
    assert hits('^Saved$')
    back()
    back()
    back()
    snap('31all')
    assert hits('36 songs')
    touch('swipe', 350, 500, 350, 1150, 1500)
    snap('31top')
    if not hits('^Folders$'):
        touch('tap', 75, 1400)
        snap('31tabs')
    tap('^Folders$')
    snap('32folders')
    if hits('Amber'):
        tap('Amber')
        snap('33detail')
        back()
        snap('34back')
    if hits('^Playlists$'):
        tap('^Playlists$')
        snap('35playlists')
    if hits('^History$'):
        tap('^History$')
        snap('36history')
    shell('am', 'force-stop', 'org.grimmoir.lunera')
    launch()
    snap('37reopen')

if __name__ == '__main__':
    assert shell('getprop', 'ro.kernel.qemu').strip() == '1', 'Requires an emulator'
    assert 'package:org.grimmoir.lunera' not in shell('pm', 'list', 'packages'), 'Use a fresh emulator'
    Path('evidence').mkdir(exist_ok=True)
    try:
        run()
    finally:
        Path('evidence/errors.txt').write_text(shell('logcat', '-d', '-b', 'crash'))
    assert 'org.grimmoir.lunera' not in Path('evidence/errors.txt').read_text()
