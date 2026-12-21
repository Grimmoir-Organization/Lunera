"""Inject a deterministic future offer and offline transport into a disposable debug checkout."""
from pathlib import Path
u = next(Path("feature").rglob("LuneraUpdater.kt"))
s = u.read_text()
i = s.index('    withContext(Dispatchers.IO)', s.index('suspend fun checkForUpdate('))
j = s.index('\n}', i)
s = s[:i] + '''    if (!java.io.File(context.getExternalFilesDir(null), "candidate.apk").exists()) {
        onSuccess(BuildConfig.VERSION_NAME, false, emptyList(), "", "", null, null, null, false)
        return
    }
    onSuccess("v2.2.0.2", true, listOf(ChangelogSection("What's new",
        (1..32).map { "QA entry $it · The entire text must remain reachable from the update page." })),
        "85", "Test", "Offline update fixture", null,
        "https://github.com/${BuildConfig.RELEASE_REPOSITORY}/releases/download/v2.2.0.2/test.apk", true)''' + s[j:]
u.write_text(s)
p=next(Path("feature").rglob("UpdateDownloadWorker.kt"))
s=p.read_text()
i=s.index("                val url = URL(")
j=s.index("                connection.inputStream.use",i)
s=s[:i]+'''                val candidate = File(context.getExternalFilesDir(null), "candidate.apk")
                val fileLength = candidate.length()
                kotlinx.coroutines.delay(7000)
                candidate.inputStream().use''' +s[j+len("                connection.inputStream.use"):]
p.write_text(s.replace('                connection.disconnect()', ''))
