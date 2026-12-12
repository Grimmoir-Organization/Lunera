package org.grimmoir.lunera.ui.screens.settings

import android.content.Context
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import org.grimmoir.lunera.ui.ios.compat.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import androidx.navigation.NavController
import com.tencent.mmkv.MMKV
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.grimmoir.lunera.LocalDatabase
import org.grimmoir.lunera.LocalPlayerConnection
import org.grimmoir.lunera.constants.*
import org.grimmoir.lunera.db.MusicDatabase
import org.grimmoir.lunera.db.entities.*
import org.grimmoir.lunera.extensions.toMediaItem
import org.grimmoir.lunera.playback.queues.ListQueue
import org.grimmoir.lunera.utils.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.*
import java.time.LocalDateTime
import java.util.zip.*

private val groups = listOf("Playlists & favourites", "History & statistics", "Settings & equalizer", "Music folders", "Queue & position", "Backgrounds & banners")
private val extraTypes = mapOf(
    "homeBackgroundFrame" to PrefType.STRING,
    "localSongSortType" to PrefType.STRING, "localSongSortDescending" to PrefType.BOOL,
    "playlistSortType" to PrefType.STRING, "playlistSortDescending" to PrefType.BOOL,
    "crossfadeEnabled" to PrefType.BOOL, "crossfadeDuration" to PrefType.FLOAT, "crossfadeGapless" to PrefType.BOOL,
    "persistentQueue" to PrefType.BOOL, "persistentShuffleAcrossQueues" to PrefType.BOOL,
    "rememberShuffleAndRepeat" to PrefType.BOOL, "shuffleMode" to PrefType.BOOL, "repeatMode" to PrefType.INT,
    "skipSilence" to PrefType.BOOL, "skipSilenceInstant" to PrefType.BOOL, "audioNormalization" to PrefType.BOOL,
    "pauseListenHistory" to PrefType.BOOL, "resumeOnBluetoothConnect" to PrefType.BOOL,
    "homeBackgroundQuality" to PrefType.FLOAT, "lunera_background_original" to PrefType.STRING,
    LuneraFoldersKey.name to PrefType.STRING, ExcludedFromAllSongs.name to PrefType.STRING_SET
)
private fun kind(k: String) = when {
    k.startsWith("banner.color.") -> PrefType.INT
    k.startsWith("banner.image.") || k.startsWith("collection.order.") -> PrefType.STRING
    k.startsWith("collection.reverse.") -> PrefType.BOOL
    else -> extraTypes[k] ?: presetKeyTypes[k]
}
private fun section(k: String) = when {
    k == LuneraFoldersKey.name || k == ExcludedFromAllSongs.name -> 3
    k.startsWith("homeBackground") || k.startsWith("banner.image.") || k == "lunera_background_original" -> 5
    else -> 2
}
private fun media(k: String) = k == "homeBackgroundPath" || k == "lunera_background_original" || k.startsWith("banner.image.")
private fun JSONArray.strings() = List(length()) { getString(it) }
private fun JSONArray.objects() = List(length()) { getJSONObject(it) }
private fun JSONObject.namesList() = keys().asSequence().toList()
private fun folders() = buildMap<String,String> { LocalFolderIndex.updates.value.forEach { f -> f.songIds.forEach { put(it, f.path) } } }
private val safeMedia = Regex("media[0-9]{1,5}[.](jpg|png|gif|webp|mp4)")
internal class BundleData(val data: JSONObject, val files: Map<String, File>) {
    fun write(out: OutputStream) {
        ZipOutputStream(out.buffered()).use { zip ->
            zip.putNextEntry(ZipEntry("lunera.json"))
            zip.write(data.toString().toByteArray())
            zip.closeEntry()
            files.forEach { (name, file) ->
                zip.putNextEntry(ZipEntry(name))
                file.inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }
}

internal fun readBundle(cacheDir: File, stream: InputStream): BundleData {
    val files = mutableMapOf<String,File>()
    var root: JSONObject? = null
    var total = 0L
    ZipInputStream(stream.buffered()).use { zip ->
        while (true) {
            val entry = zip.nextEntry ?: break
            val name = entry.name
            val json = name == "lunera.json"
            require(if (json) root == null else safeMedia.matches(name) && name !in files && files.size < 512)
            val out = if (json) ByteArrayOutputStream() else File.createTempFile("import-", "." + name.substringAfterLast('.'), cacheDir)
                .also { files[name] = it }.outputStream()
            out.use {
                val bytes = ByteArray(32768)
                var size = 0L
                while (true) {
                    val n = zip.read(bytes)
                    if (n < 0) break
                    total += n
                    size += n
                    require(total <= 512L * 1024 * 1024 && size <= (if (json) 24L else 100L) * 1024 * 1024)
                    it.write(bytes, 0, n)
                }
            }
            if (json) root = JSONObject((out as ByteArrayOutputStream).toString("UTF-8"))
        }
    }
    val d = requireNotNull(root)
    require(d.getString("format") == "Lunera-1")
    val parts = d.getJSONArray("parts").strings()
    require(parts.isNotEmpty() && parts.all { it in groups })
    d.getJSONArray("songs").objects().forEach { it.getString("id"); it.getString("title"); it.getInt("duration") }
    val prefs = d.getJSONObject("prefs")
    prefs.namesList().forEach { name ->
        require(kind(name) != null && groups[section(name)] in parts)
        if (media(name)) require(prefs.getString(name) in files)
    }
    if (groups[0] in parts) {
        d.getJSONArray("lists").objects().forEach { it.getString("name"); it.getJSONArray("ids").strings() }
        d.getJSONArray("likes").strings()
    }
    if (groups[1] in parts) d.getJSONArray("events").objects().forEach {
        LocalDateTime.parse(it.getString("at")); require(it.getLong("ms") >= 0)
    }
    val ids = d.getJSONArray("songs").objects().map { it.getString("id") }.toSet()
    require(ids.size == d.getJSONArray("songs").length())
    if (groups[0] in parts) {
        val lists = d.getJSONArray("lists").objects()
        require(lists.map { it.getString("id") }.distinct().size == lists.size)
        lists.forEach {
            require(it.getString("id").matches(Regex("[A-Za-z0-9_-]{1,128}")) && it.getString("name").isNotBlank())
            require(it.getJSONArray("ids").strings().all(ids::contains))
        }
        require(d.getJSONArray("likes").strings().all(ids::contains))
    }
    if (groups[1] in parts) {
        d.getJSONArray("songs").objects().forEach { require(it.getLong("time") >= 0L) }
        val stats = d.getJSONObject("usage")
        stats.namesList().forEach { java.time.LocalDate.parse(it); require(stats.getLong(it) >= 0L) }
    }
    if (groups[2] in parts) {
        val eq = d.getJSONObject("eq")
        eq.getBoolean("enabled")
        eq.getInt("mode")
        eq.namesList().filter { it != "enabled" && it != "active_profile_id" && it != "eq_profiles" }.forEach {
            require(eq.getDouble(it).isFinite())
        }
    }
    if (groups[4] in parts) d.getJSONObject("queue").getJSONArray("ids").strings()
    return BundleData(d, files)
}

private fun eqStore() = MMKV.mmkvWithID("vivi_eq_prefs")
private fun profiles() = MMKV.mmkvWithID("nanosonic_eq_profiles")
private fun equalizer() = JSONObject().apply {
    val eq = eqStore()
    put("enabled", eq.decodeBool("enabled"))
    put("preamp", eq.decodeDouble("preamp"))
    put("mode", eq.decodeInt("mode"))
    for (i in 0..31) {
        for (k in listOf("q_$i", "frequency_$i", "band_$i")) if (eq.containsKey(k))
            put(k, if (k.startsWith("band")) eq.decodeFloat(k).toDouble() else eq.decodeDouble(k))
    }
    for (k in listOf("eq_profiles", "active_profile_id")) put(k, profiles().decodeString(k))
}

private suspend fun capture(c: Context, db: MusicDatabase, selected: Set<String>, queue: JSONObject): BundleData {
    val data = JSONObject().put("format", "Lunera-1").put("parts", JSONArray(selected))
    val files = mutableMapOf<String,File>()
    val prefs = JSONObject()
    c.dataStore.data.first().asMap().forEach { (key, value) ->
        val k = key.name
        if (kind(k) == null || groups[section(k)] !in selected) return@forEach
        if (media(k)) {
            val f = File(value.toString())
            if (f.isFile && f.canonicalFile.parentFile == c.filesDir.canonicalFile) {
                val name = "media${files.size}.${f.extension.lowercase()}"
                if (safeMedia.matches(name)) { files[name] = f; prefs.put(k, name) }
            }
        } else prefs.put(k, if (value is Set<*>) JSONArray(value) else value)
    }
    data.put("prefs", prefs)
    if (groups[2] in selected) data.put("eq", equalizer())
    if (groups[4] in selected) data.put("queue", queue)
    val songs = db.localSongs(SongSortType.NAME, false).first()
    val paths = folders()
    val catalog = JSONArray()
    if (listOf(0,1,4).any { groups[it] in selected }) songs.forEach { s ->
        val record = JSONObject().put("id", s.id).put("title", s.title).put("duration", s.song.duration).put("folder", paths[s.id].orEmpty())
        if (groups[1] in selected) record.put("time", s.song.totalPlayTime)
        catalog.put(record)
    }
    data.put("songs", catalog)
    if (groups[0] in selected) {
        data.put("likes", JSONArray(songs.filter { it.song.liked }.map { it.id }))
        val lists = JSONArray()
        db.playlistsByCreateDateAsc().first().filter { it.playlist.browseId == null }.forEach {
            lists.put(JSONObject().put("id", it.id).put("name", it.playlist.name).put("ids", JSONArray(db.playlistSongIds(it.id))))
        }
        data.put("lists", lists)
    }
    if (groups[1] in selected) {
        val history = JSONArray()
        val usage = UsageClock.prefs(c)
        val since = usage.getLong("since", 0L)
        db.events().first().asReversed().forEach {
            history.put(JSONObject().put("song", it.event.songId).put("at", it.event.timestamp.toString())
                .put("ms", it.event.playTime).put("prior", it.event.id <= since))
        }
        data.put("events", history).put("usage", JSONObject(usage.all.filterKeys { it != "since" }))
    }
    require(data.toString().toByteArray().size <= 24 * 1024 * 1024 && files.size <= 512 && files.values.sumOf { it.length() } <= 480L * 1024 * 1024) { "Backup too large. Try excluding backgrounds." }
    return BundleData(data, files)
}

private fun resolve(d: JSONObject, songs: List<Song>, remap: Map<String,String>): Map<String,Song> {
    val paths = folders()
    val lookup = songs.groupBy { it.title to it.song.duration }
    return buildMap {
        for (record in d.getJSONArray("songs").objects()) {
            val id = record.getString("id")
            val old = record.getString("folder")
            val target = remap[old] ?: old
            val options = lookup[record.getString("title") to record.getInt("duration")].orEmpty()
            val local = options.filter { paths[it.id] == target }
            val match = local.find { it.id == id } ?: local.singleOrNull() ?: options.singleOrNull()?.takeIf { old !in remap }
            if (match != null) put(id, match)
        }
    }
}

private suspend fun restore(c: Context, db: MusicDatabase, bundle: BundleData, replace: Boolean, remap: Map<String,String>): ListQueue? {
    val d = bundle.data
    val parts = d.getJSONArray("parts").strings()
    val songs = db.localSongs(SongSortType.NAME, false).first()
    val found = resolve(d, songs, remap)
    val prefs = d.getJSONObject("prefs")
    val stored = mutableMapOf<String,String>()
    val changes = mutablePreferencesOf()
    for (k in prefs.namesList()) {
        val key = remap.entries.firstOrNull { k.endsWith("folder:" + it.key) }?.let { k.removeSuffix(it.key) + it.value } ?: k
        when (kind(k)) {
            PrefType.BOOL -> changes[booleanPreferencesKey(key)] = prefs.getBoolean(k)
            PrefType.FLOAT -> changes[floatPreferencesKey(key)] = prefs.getDouble(k).toFloat().also { require(it.isFinite()) }
            PrefType.INT -> changes[intPreferencesKey(key)] = prefs.getInt(k)
            PrefType.LONG -> changes[longPreferencesKey(key)] = prefs.getLong(k)
            PrefType.STRING_SET -> changes[stringSetPreferencesKey(key)] = prefs.getJSONArray(k).strings().map { remap[it] ?: it }.toSet()
            PrefType.STRING -> {
                val v = prefs.getString(k)
                if (media(k)) {
                    val dest = File.createTempFile("home_background_", "." + v.substringAfterLast('.'), c.filesDir)
                    bundle.files.getValue(v).copyTo(dest, overwrite = true)
                    stored[key] = dest.path
                } else if (key == LuneraFoldersKey.name) {
                    val roots = LuneraFolders.roots(c)
                    val incoming = JSONArray(v).strings().map { android.net.Uri.parse(it) }.filter { it.scheme == "lunera-folder" || it in roots }
                    if (incoming.isNotEmpty() && remap.isEmpty()) changes[LuneraFoldersKey] =
                        JSONArray((if (replace) incoming else (roots + incoming).distinct()).map { it.toString() }).toString()
                } else changes[stringPreferencesKey(key)] = v
            }
            null -> error("Unknown preference")
        }
    }
    stored.forEach { (key, path) -> changes[stringPreferencesKey(key)] = path }
    val usage = UsageClock.prefs(c)
    var cutoff = 0L
    db.withTransaction {
        if (groups[0] in parts) {
            val liked = d.getJSONArray("likes").strings().mapNotNull { found[it]?.id }.toSet()
            songs.filter { it.song.liked != (it.id in liked) && (replace || it.id in liked) }.forEach { update(it.song.localToggleLike()) }
            val existing = playlistsByCreateDateAsc().first().filter { it.playlist.browseId == null }
            if (replace) existing.forEach { delete(it.playlist) }
            for (list in d.getJSONArray("lists").objects()) {
                val id = list.getString("id")
                require(id.matches(Regex("[A-Za-z0-9_-]{1,128}")))
                if (replace || existing.none { it.id == id }) insert(PlaylistEntity(id = id, name = list.getString("name"), isLocal = true, bookmarkedAt = LocalDateTime.now()))
                val present = playlistSongIds(id).toMutableSet()
                var next = (playlistSongs(id).first().maxOfOrNull { it.map.position } ?: -1) + 1
                list.getJSONArray("ids").strings().mapNotNull { found[it]?.id }.forEach {
                    if (present.add(it)) insert(PlaylistSongMap(playlistId = id, songId = it, position = next++))
                }
            }
        }
        if (groups[1] in parts) {
            if (replace) clearListenHistory()
            val known = events().first().map { it.event.songId to it.event.timestamp }.toMutableSet()
            for (e in d.getJSONArray("events").objects()) {
                val id = found[e.getString("song")]?.id ?: continue
                val at = LocalDateTime.parse(e.getString("at"))
                if (known.add(id to at)) {
                    val row = startLocalListen(Event(songId = id, timestamp = at, playTime = e.getLong("ms")))
                    if (e.optBoolean("prior")) cutoff = row
                }
            }
            for (record in d.getJSONArray("songs").objects()) {
                val id = found[record.getString("id")]?.id ?: continue
                val ms = record.getLong("time").coerceAtLeast(0)
                openHelper.writableDatabase.execSQL("UPDATE song SET totalPlayTime = ? WHERE id = ?", arrayOf<Any>(if (replace) ms else maxOf(ms, found.getValue(record.getString("id")).song.totalPlayTime), id))
            }
        }
    }
    if (groups[1] in parts) {
        val edit = usage.edit()
        if (replace) edit.clear().putLong("since", cutoff)
        val stats = d.getJSONObject("usage")
        stats.namesList().filter { it.matches(Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")) }.forEach {
            val time = stats.getLong(it).coerceIn(0L, 86400000L)
            edit.putLong(it, if (replace) time else maxOf(time, usage.getLong(it, 0)))
        }
        edit.apply()
    }
    c.dataStore.edit { target ->
        if (replace) target.asMap().keys.toList().filter { kind(it.name) != null && groups[section(it.name)] in parts && it != LuneraFoldersKey }.forEach { target.remove(it) }
        changes.asMap().forEach { (k, v) ->
            @Suppress("UNCHECKED_CAST")
            if (replace || !target.contains(k) || k == LuneraFoldersKey) target[k as Preferences.Key<Any>] = v
        }
    }
    if (groups[2] in parts) {
        val eq = eqStore()
        val saved = d.getJSONObject("eq")
        saved.namesList().filter { replace || !eq.containsKey(it) }.forEach { k ->
            when {
                k == "enabled" -> eq.encode(k, saved.getBoolean(k))
                k == "mode" -> eq.encode(k, saved.getInt(k))
                k == "preamp" || k.matches(Regex("(frequency|q)_[0-9]+")) -> eq.encode(k, saved.getDouble(k))
                k.matches(Regex("band_[0-9]+")) -> eq.encode(k, saved.getDouble(k).toFloat())
                k in listOf("active_profile_id", "eq_profiles") && (replace || !profiles().containsKey(k)) -> profiles().encode(k, saved.getString(k))
            }
        }
    }
    if (groups[3] in parts) withContext(Dispatchers.Main) { LuneraLibraryMonitor.request() }
    if (groups[4] !in parts) return null
    val q = d.getJSONObject("queue")
    val tracks = q.getJSONArray("ids").strings().mapNotNull { found[it] }
    if (tracks.isEmpty()) return null
    val index = tracks.indexOfFirst { it.id == found[q.optString("current")]?.id }
    return ListQueue("Restored queue", tracks.map { it.toMediaItem() }, index.coerceAtLeast(0), if (index < 0) 0L else q.optLong("ms").coerceAtLeast(0L))
}

@Composable
internal fun BackupPage(nav: NavController) {
    val c = LocalContext.current
    val db = LocalDatabase.current.get()
    val connection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val undo = remember { File(c.filesDir, "before-restore.lunera") }
    var selected by remember { mutableStateOf(groups.dropLast(1).toSet()) }
    var preview by remember { mutableStateOf<BundleData?>(null) }
    var mappings by remember { mutableStateOf(emptyMap<String,String>()) }
    var missing by remember(preview, mappings) { mutableIntStateOf(-1) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf(false) }
    var estimate by remember { mutableStateOf("") }
    var mapping by remember { mutableStateOf<String?>(null) }
    fun work(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        status = "Working…"
        scope.launch {
            try { block() } catch (e: CancellationException) { throw e }
            catch (e: Exception) { status = "Could not complete. Check the backup format, file access and available storage." }
            finally { busy = false }
        }
    }
    fun queue(): JSONObject {
        val p = runCatching { connection?.player }.getOrNull()
        return JSONObject().put("ids", JSONArray(List(p?.mediaItemCount ?: 0) { p!!.getMediaItemAt(it).mediaId }))
            .put("current", p?.currentMediaItem?.mediaId).put("ms", p?.currentPosition ?: 0L)
    }
    LaunchedEffect(selected, preview) {
        if (preview == null) {
            delay(350)
            val q = queue()
            estimate = withContext(Dispatchers.IO) {
                runCatching {
                    val bundle = capture(c, db, selected, q)
                    val bytes = bundle.data.toString().toByteArray().size + bundle.files.values.sumOf { it.length() }
                    "Estimated size before compression · ${android.text.format.Formatter.formatShortFileSize(c, bytes)}"
                }.getOrDefault("Size unavailable")
            }
        }
    }
    val save = rememberLauncherForActivityResult(CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) work {
            UsageClock.flush(c)
            val q = queue()
            withContext(Dispatchers.IO) {
                val bundle = capture(c, db, selected, q)
                bundle.write(requireNotNull(c.contentResolver.openOutputStream(uri, "wt")))
            }
            status = "Backup exported"
        }
    }
    fun load(input: () -> InputStream) = work {
        val bundle = withContext(Dispatchers.IO) { readBundle(c.cacheDir, input()) }
        mappings = emptyMap()
        preview = bundle
        status = ""
    }
    val open = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) load { requireNotNull(c.contentResolver.openInputStream(uri)) }
    }
    fun apply(bundle: BundleData, replace: Boolean) = work {
        UsageClock.flush(c)
        val q = queue()
        val restored = withContext(Dispatchers.IO) {
            if (replace) {
                val tmp = File(c.filesDir, "recovery.tmp")
                capture(c, db, groups.toSet(), q).write(tmp.outputStream())
                check(tmp.renameTo(undo))
            }
            restore(c, db, bundle, replace, mappings)
        }
        if (restored != null && (replace || q.getJSONArray("ids").length() == 0)) connection?.service?.playQueue(restored, false)
        preview = null
        status = "Restored · $missing unmatched tracks skipped. Reopen Lunera to refresh audio settings."
    }
    val bundle = preview
    DisposableEffect(bundle) {
        onDispose { bundle?.files?.values?.forEach { it.delete() } }
    }
    androidx.activity.compose.BackHandler(busy) { }

    LaunchedEffect(bundle, mappings) {
        if (bundle != null) missing = withContext(Dispatchers.IO) {
            bundle.data.getJSONArray("songs").length() - resolve(bundle.data, db.localSongs(SongSortType.NAME, false).first(), mappings).size
        }
    }
    UtilityPage(nav, "Backup & restore") {
        if (bundle == null) {
            Panel("Create a backup") {
                Note("Choose what to save. Music files stay on this device.")
                groups.forEach { label ->
                    val checked = label in selected
                    val toggle: (Boolean) -> Unit = { selected = if (it) selected + label else selected - label }
                    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        .toggleable(checked, enabled = !busy, role = Role.Checkbox, onValueChange = toggle),
                        verticalAlignment = Alignment.CenterVertically) {
                        Text(label, Modifier.weight(1f))
                        Checkbox(checked, toggle, modifier = Modifier.clearAndSetSemantics {}, enabled = !busy)
                    }
                }
                Note(if (selected.isEmpty()) "Choose at least one item." else estimate)
                Button(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy && selected.isNotEmpty(),
                    onClick = { save.launch("Lunera-${java.time.LocalDate.now()}.lunera") }) { Text("Export data") }
                Note("Keep this file private. Backups are unencrypted.")
            }
            Panel("Restore from a file") {
                Note("Scan your music folders first. You can review matches before making changes.")
                OutlinedButton(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !busy,
                    onClick = { open.launch(arrayOf("*/*")) }) { Text("Import data") }
                if (undo.exists()) TextButton(enabled = !busy, onClick = { load { undo.inputStream() } }) { Text("Open recovery backup") }
            }
        } else {
            val d = bundle.data
            Text(d.getJSONArray("parts").strings().joinToString(" · "), Modifier.padding(vertical = 12.dp))
            Text("${d.optJSONArray("lists")?.length() ?: 0} playlists · ${d.optJSONArray("events")?.length() ?: 0} history entries")
            Text(if (missing < 0) "Checking tracks…" else "$missing unmatched tracks will be skipped. Merge keeps existing settings and skips duplicates.")
            val paths = remember(bundle) { d.getJSONArray("songs").objects().map { it.getString("folder") }.distinct().filter { it.isNotBlank() } }
            if (paths.isNotEmpty()) {
                Text("Match folders", Modifier.padding(top = 12.dp))
                paths.forEach { path ->
                    TextButton(enabled = !busy, onClick = { mapping = path }) { Text(path + (mappings[path]?.let { " → $it" } ?: "")) }
                }
            }
            Button(enabled = !busy && missing >= 0, onClick = { apply(bundle, false) }) { Text("Merge") }
            OutlinedButton(enabled = !busy && missing >= 0, onClick = { confirm = true }) { Text("Replace…") }
            TextButton(enabled = !busy, onClick = { preview = null }) { Text("Cancel") }
            mapping?.let { old ->
                AlertDialog(onDismissRequest = { mapping = null }, title = { Text("Match $old") }, text = {
                    androidx.compose.foundation.lazy.LazyColumn {
                        val folders = LocalFolderIndex.updates.value
                        items(folders.size) { i ->
                            val path = folders[i].path
                            TextButton(onClick = { mappings = mappings + (old to path); mapping = null }) { Text(path) }
                        }
                    }
                }, confirmButton = { TextButton(onClick = { mappings = mappings - old; mapping = null }) { Text("Automatic") } })
            }
            if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Replace selected data?") },
                text = { Text("The categories in this file will replace your current data. $missing tracks could not be matched. A recovery copy will be saved first.") },
                confirmButton = { TextButton(onClick = { confirm = false; apply(bundle, true) }) { Text("Replace") } },
                dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } })
        }
        Text(status, Modifier.padding(vertical = 12.dp))
    }
}
