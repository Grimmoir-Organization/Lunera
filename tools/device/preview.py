"""Upgrade a populated Lunera install and exercise the 2.2.0.2 release candidate on a disposable emulator."""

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


def check_insights():
    touch("tap", 642, 168)
    snap("settings")
    tap("^Listening Insights$")
    snap("insights")
    assert hits("Listening pulse") and hits("Time-of-day activity")
    for label in ["7D", "90D", "All", "Today", "30D"]:
        tap("^" + label + "$")
        snap("range-" + label)
    if hits("^AM$"):
        touch("tap", 280, hits("^AM$")[0][2])
        snap("selected")
    swipe()
    snap("rotation")
    for tab in ["Folders", "Artists", "Songs"]:
        tap("^" + tab + "$")
        snap(tab)
    assert hits("Top backdrop pairing")
    back()
    snap("settings-again")
    tap("^Software Update$")
    snap("updates")
    if not hits("What.s new"):
        swipe()
        snap("updates-end")
    tap("What.s new")
    snap("notes")
    assert hits("Lunera 2.2.0.2") and hits("About Lunera")
    swipe()
    snap("notes-end")
    assert not hits("Previous versions")
    back()
    back()
    back()
    snap("home")


def close_player(mode):
    shell("wm", "size", "720x2100")
    time.sleep(2)
    if mode == "paused":
        snap("before-pause")
        tap("^Pause$")
        time.sleep(2)
    state = shell("dumpsys", "media_session")
    Path("evidence/" + mode + "-before.txt").write_text(state)
    print("Android reports custom close", "Close player" in state)
    shell("cmd", "statusbar", "expand-notifications")
    time.sleep(2)
    snap(mode + "-controls")
    if hits("^Close player$"):
        tap("^Close player$")
        print("Tapped Android Close player", mode)
    else:
        touch("swipe", 340, 96, 340, 1840, 600)
        time.sleep(2)
        # Android 12L's animated seek bar prevents an idle UiAutomator dump.
        # The expanded fourth action is centered at (540, 1632) on this AVD.
        assert "Close player" in state
        Path("evidence/" + mode + "-expanded.png").write_bytes(adb("exec-out", "screencap", "-p"))
        touch("tap", 540, 1632)
        print("Tapped notification Close player", mode)
    time.sleep(3)
    Path("evidence/" + mode + "-closed.png").write_bytes(adb("exec-out", "screencap", "-p"))
    # A stopped session alone is insufficient. Check for a cached play-only card too.
    try:
        snap(mode + "-dismissal")
        visible = hits("^Track0[5-6]$|^Echo$|from Lunera")
        print("System UI cards after X", mode, visible)
        Path("evidence/" + mode + "-visible.txt").write_text(str(visible))
    finally:
        shell("cmd", "statusbar", "collapse")
    time.sleep(2)
    after = shell("dumpsys", "media_session")
    Path("evidence/" + mode + "-after.txt").write_text(after)
    assert "Close player" not in after
    assert not re.search(r"\|org\.grimmoir\.lunera\|888\|", shell("cmd", "notification", "list"))
    shell("wm", "size", "720x1600")
    time.sleep(2)
    snap(mode + "-library")


def run():
    assert shell("getprop", "ro.kernel.qemu").strip() == "1"
    assert "package:" + PACKAGE not in shell("pm", "list", "packages")
    populate()
    print(adb("install", "-r", "patch.apk"))
    info = shell("dumpsys", "package", PACKAGE)
    assert "versionCode=20119" in info and "versionName=2.2.0.2" in info
    launch()
    snap("upgrade")
    tap("^OK$")
    snap("upgraded")
    assert hits("9 songs")
    shell("cmd", "uimode", "night", "no")
    time.sleep(3)
    touch("tap", 642, 168)
    snap("settings-light")
    if not hits("^About Lunera$") or hits("^About Lunera$")[0][2] > 1430:
        swipe()
        snap("more-settings")
    tap("^About Lunera$")
    snap("about")
    assert hits("20119") and hits("2.2.0.2") and hits("What's new")
    tap("What's new")
    snap("about-notes")
    assert hits("About Lunera") and hits("2.2.0.2")
    back()
    snap("about-back")
    tap("^Software Update$")
    snap("about-updates")
    assert hits("Check for updates")
    back()
    swipe()
    snap("about-end")
    assert hits("License and credits") and hits("Report an issue")
    back()
    snap("back-settings")
    back()
    shell("cmd", "uimode", "night", "yes")
    time.sleep(3)
    snap("songs")
    tap("^Track04$")
    time.sleep(4)
    tap("^Track05$")
    time.sleep(2)
    check_insights()
    close_player("playing")
    tap("^Track06$")
    time.sleep(4)
    close_player("paused")
    shell("am", "force-stop", PACKAGE)
    launch()
    snap("reopen")
    assert hits("9 songs") and not hits("^OK$")
    assert "Close player" not in shell("dumpsys", "media_session")
    tap("^Track07$")
    time.sleep(3)
    snap("replay")
    assert "Close player" in shell("dumpsys", "media_session")


if __name__ == "__main__":
    Path("evidence").mkdir(exist_ok=True)
    try:
        run()
    finally:
        Path("evidence/errors.txt").write_text(shell("logcat", "-d", "-b", "crash"))
    assert PACKAGE not in Path("evidence/errors.txt").read_text()
    for mode in ("playing", "paused"):
        assert Path(f"evidence/{mode}-visible.txt").read_text() == "[]", mode + " card still visible"
