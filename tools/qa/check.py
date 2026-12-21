import sys
sys.path.insert(0,"tools/device")
from pathlib import Path
from walkthrough import adb, shell, snap, swipe, tap, hits, touch, back, time
import walkthrough as ui
package="org.grimmoir.lunera.debug"
def launch():
    shell("monkey","-p",package,"-c","android.intent.category.LAUNCHER","1")
    time.sleep(7)
import preview
preview.launch = launch
def run():
    preview.populate()
    shell("am","force-stop",package)
    launch()
    snap("start")
    touch("tap",642,168)
    snap("settings")
    tap("^Software Update$")
    snap("updates")
    dest = "/sdcard/Android/data/"+package+"/files"
    shell("mkdir","-p",dest)
    print(adb("push","candidate.apk",dest+"/candidate.apk"))
    tap("^Check for updates$")
    snap("long-notes")
    for _ in range(12):
        swipe()
    snap("last")
    assert hits("QA entry 32")
    tap("^Update$")
    back()
    snap("after-back")
    assert hits("Check for updates")
    time.sleep(12)
    snap("handoff")
    print("Foreground after leaving",shell("dumpsys","activity","activities").split("mResumedActivity:")[-1][:150])
    assert any(p in shell("dumpsys","window","windows").split("mCurrentFocus=")[-1][:200] for p in ("settings","packageinstaller","permissioncontroller"))
Path("evidence").mkdir(exist_ok=True)
try:
    run()
finally:
    Path("evidence/errors.txt").write_text(shell("logcat","-d","-b","crash"))
