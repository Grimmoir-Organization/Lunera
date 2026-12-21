"""Upgrade a populated Lunera install and exercise the 2.2.0.3 release candidate on a disposable emulator."""

from pathlib import Path
import re
import time
import wave

from walkthrough import adb, back, hits, launch, shell, snap, swipe, tap, touch

PACKAGE = "org.grimmoir.lunera"


def populate():
    shell("wm", "size", "720x1600")
    shell("wm", "density", "320")
    shell("cmd", "uimode", "night", "yes")
    for _ in range(30):
        if "ready" in shell("mkdir -p /sdcard/Music/Amber && touch /sdcard/Music/Amber/.probe && rm /sdcard/Music/Amber/.probe && echo ready || echo waiting"):
            break
        time.sleep(1)
    else:
        raise RuntimeError("Emulator media storage did not mount")
    time.sleep(4)
    for i in range(9):
        folder = ["Amber", "Blue", "Coral"][i % 3]
        title = "Echo" if i < 3 else f"Track{i:02}"
        path = f"/sdcard/Music/{folder}/{title}.wav"
        with wave.open("sample.wav", "wb") as audio:
            audio.setparams((1, 2, 8000, 0, "NONE", ""))
            audio.writeframes(bytes(16000 * (180 + i)))
        shell("mkdir", "-p", f"/sdcard/Music/{folder}")
        if i == 4 and Path("sample.mp3").exists():
            path = path.replace(".wav",".mp3")
            adb("push","sample.mp3",path)
        else:
            adb("push", "sample.wav", path)
        shell("am", "broadcast", "-a", "android.intent.action.MEDIA_SCANNER_SCAN_FILE", "-d", "file://" + path)
    print(adb("install", "-g", "previous.apk"))
    launch()
    snap("welcome")
    for i in range(4):
        if not hits("^Next$"):
            break
        tap("^Next$")
        snap(f"intro{i}")
    tap("^Music folders$|Add folder")
    snap("choose")
    for name in ["Amber", "Blue", "Coral"]:
        tap("^" + name + "$")
    snap("selection")
    tap("^Done · 3")
    snap("ready")
    tap("Get Started")
    time.sleep(6)
    snap("stable")
    if hits("^OK$"):
        tap("^OK$")
        snap("stable-library")
    tap("^Echo$")
    time.sleep(4)
    tap("^Track03$")
    time.sleep(4)
    snap("before-pause")
    tap("^Pause$")
    time.sleep(2)
    shell("am", "force-stop", PACKAGE)



Path("evidence").mkdir(exist_ok=True)
try:
    assert shell("getprop","ro.kernel.qemu").strip()=="1"
    populate()
    launch()
    snap("library")
    tap("^Track04$")
    time.sleep(4)
    touch("tap",642,168)
    snap("settings")
    tap("^Appearance$")
    snap("appearance")
    shell("dumpsys","gfxinfo",PACKAGE,"reset")
    tap("^Player design$")
    time.sleep(3)
    for i in range(3):
        Path("evidence/design"+str(i)+".png").write_bytes(adb("exec-out","screencap","-p"))
        touch("swipe",165,470,610,470,400)
        touch("swipe",600,490,140,490,420)
    back()
    snap("after")
    assert hits("Themes & colors")
finally:
    log=shell("logcat","-d","-b","crash")+"\n"+shell("logcat","-d","-b","events","-s","am_anr")
    Path("evidence/errors.txt").write_text(log)
    Path("evidence/frames.txt").write_text(shell("dumpsys","gfxinfo",PACKAGE))
