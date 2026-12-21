"""Exercise the actual GitHub updater from 2.2.0.2 on a disposable Android 12L device."""
from pathlib import Path
from walkthrough import adb, back, hits, launch, shell, snap, tap, touch, time
from preview import populate, PACKAGE
import preview

def received():
    # Android emulator counters include transport overhead and other system activity.
    lines = shell("cat /proc/net/dev").splitlines()
    return sum(int(s.split(":")[1].split()[0]) for s in lines if ":" in s and s.split(":")[0].strip() != "lo")

def run():
    assert shell("getprop", "ro.kernel.qemu").strip() == "1"
    assert "package:" + PACKAGE not in shell("pm", "list", "packages")
    def check(label):
        snap(label)
        if hits("^Later$") and hits("^Update$"):
            tap("^Later$")
            snap(label + "-dismissed")
    preview.snap = check
    populate()
    launch()
    check("installed")
    touch("tap",642,168)
    check("settings")
    tap("^Software Update$")
    snap("updates")
    tap("^Include pre-releases$")
    snap("previews-enabled")
    if not hits("^Update$"):
        tap("^Check for updates$")
    time.sleep(6)
    snap("offer")
    for i in range(3):
        if hits("^Update$"):
            break
        if hits("^Check for update$"):
            tap("^Check for update$")
        time.sleep(9)
        snap("retry"+str(i))
    assert hits("2.2.0.3") and hits("^Update$")
    start=received()
    tap("^Update$")
    for i in range(24):
        time.sleep(3)
        package = shell("dumpsys","package",PACKAGE)
        if "versionCode=20120" in package:
            break
        snap("install"+str(i))
        if hits("Allow from this source") and hits("Lunera"):
            tap("Allow from this source")
            back()
        elif hits("^Update$|^Install$") and hits("^Cancel$") and hits("Lunera"):
            tap("^Update$|^Install$")
    total = received() - start
    print("Device received bytes during upgrade",total)
    assert "versionCode=20120" in shell("dumpsys","package",PACKAGE)
    path=shell("pm","path",PACKAGE).strip().removeprefix("package:")
    actual=shell("sha256sum",path).split()[0]
    print("Installed APK digest",actual)
    assert actual == Path("expected").read_text().strip()
    launch()
    snap("upgraded")
    if hits("^OK$"):
        tap("^OK$")
    snap("library")
    assert hits("9 songs")
    assert 1000000 < total < 70000000, total

Path("evidence").mkdir(exist_ok=True)
try:
    run()
finally:
    Path("evidence/errors.txt").write_text(shell("logcat","-d","-b","crash"))
