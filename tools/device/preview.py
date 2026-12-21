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


def visit(label,pattern):
    tap(pattern)
    snap(label)

def leave(label):
    back()
    snap(label)

def check_design():
    shell("dumpsys","gfxinfo",PACKAGE,"reset")
    visit("design","^Player design$")
    assert hits("Square artwork") and hits("Full bleed")
    visit("full","^Full bleed$")
    visit("square","^Square artwork$")
    # Repeatedly browse designs while a real audio track with embedded artwork plays.
    for i in range(3):
        for label in ["Card","Vinyl","Clover","Apple Music","Apple Music v2"]:
            tap("^"+label+"$")
    snap("still-responsive")
    visit("preview-vinyl","^Vinyl$")
    visit("applied","^Use Vinyl$")
    assert hits("In use .*Vinyl")
    swipe()
    snap("design-options")
    touch("swipe",350,430,350,1330,280)
    snap("styles")
    visit("preview-v2","^Apple Music v2$")
    visit("restored","^Use Apple Music v2$")
    assert hits("Square artwork")
    if hits("^Close$"):
        tap("^Close$")
    else:
        touch("tap",66,152)
    snap("closed")
    Path("evidence/frames.txt").write_text(shell("dumpsys","gfxinfo",PACKAGE))
    assert hits("Themes & colors")
    for i in range(2):
        visit("repeat-design"+str(i),"^Player design$")
        assert hits("Full bleed")
        leave("repeat-close"+str(i))
        assert hits("Liquid Glass")

def check_appearance():
    visit("appearance","^Appearance$")
    check_design()
    visit("themes","^Themes & colors$")
    assert hits("Accent color")
    swipe()
    snap("background")
    leave("appearance2")
    visit("glass","^Liquid Glass$")
    if not hits("Advanced glass settings"):
        swipe()
        snap("glass-end")
    visit("advanced","Advanced glass settings")
    swipe()
    snap("advanced-scroll")
    leave("glass-return")
    leave("appearance3")
    visit("details","^More player options$")
    swipe()
    snap("details-end")
    leave("appearance4")
    leave("settings2")

def check_audio():
    visit("audio","^Player & audio$")
    visit("controls","^Playback controls$")
    assert hits("Remember last queue")
    swipe()
    snap("controls-end")
    assert hits("Keep screen on")
    leave("audio2")
    visit("transitions","^Song transitions$")
    visit("crossfade","^Crossfade$")
    assert hits("seconds")
    row=hits("^1 s$")[0]
    touch("swipe",330,row[2]-66,536,row[2]-66,360)
    snap("overlap")
    leave("audio3")
    visit("saved-transition","^Song transitions$")
    assert hits("seconds")
    leave("audio4")
    leave("settings3")

def run():
    assert shell("getprop","ro.kernel.qemu").strip()=="1"
    assert "package:"+PACKAGE not in shell("pm","list","packages")
    populate()
    print(adb("install","-r","patch.apk"))
    assert "versionCode=20120" in shell("dumpsys","package",PACKAGE)
    launch()
    snap("upgrade")
    visit("upgraded","^OK$")
    assert hits("9 songs")
    visit("playing","^Track04$")
    time.sleep(3)
    assert hits("Pause")
    touch("tap",642,168)
    snap("settings")
    check_appearance()
    check_audio()
    back()
    snap("history-start")
    visit("night-history","^History$")
    assert hits("Today") and hits("Track04")
    shell("cmd","uimode","night","no")
    time.sleep(4)
    snap("day-history")
    if not hits("Today"):
        visit("day-history-return","^History$")
    assert hits("Today") and hits("Track04")
    visit("history-search","^Search$")
    shell("input","text","Track04")
    time.sleep(2)
    snap("history-match")
    assert hits("^Track04$") and not hits("^Track03$")
    tap("^Back$")
    snap("history-clear")
    assert hits("Today")
    back()
    time.sleep(4)
    snap("day-library")
    touch("tap",642,168)
    snap("day-settings")
    visit("day-appearance","^Appearance$")
    visit("day-design","^Player design$")
    assert hits("Square artwork")
    leave("day-close")
    leave("day-return")
    visit("day-audio","^Player & audio$")
    visit("day-transitions","^Song transitions$")
    assert hits("seconds")
    assert "state=PlaybackState {state=PLAYING" in shell("dumpsys","media_session") or "state=3" in shell("dumpsys","media_session") or "PLAYING" in shell("dumpsys","media_session")

if __name__ == "__main__":
    Path("evidence").mkdir(exist_ok=True)
    try:
        run()
    finally:
        log=shell("logcat","-d","-b","crash")+"\n"+shell("logcat","-d","-b","events","-s","am_anr")
        Path("evidence/errors.txt").write_text(log)
    assert PACKAGE not in log
