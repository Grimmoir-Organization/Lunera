from pathlib import Path
from preview import populate, snap, shell, tap, close_player, time
Path("evidence").mkdir(exist_ok=True)
try:
    populate()
    from walkthrough import launch
    launch()
    snap("library")
    tap("^Track03$")
    time.sleep(5)
    close_player("playing")
finally:
    Path("evidence/errors.txt").write_text(shell("logcat", "-d", "-b", "crash"))
