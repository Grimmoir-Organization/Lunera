package org.grimmoir.lunera.ui.screens.library

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.datastore.preferences.core.*
import coil3.compose.AsyncImage
import kotlinx.coroutines.*
import org.grimmoir.lunera.utils.rememberPreference
import org.grimmoir.lunera.ui.screens.settings.BackgroundCropDialog
import java.io.File
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.*
import org.grimmoir.lunera.R

@Composable
internal fun CollectionBanner(key: String, title: String, count: Int, art: String?, choose: () -> Unit, back: () -> Unit) {
    val colors = listOf(Color(0xff963353), Color(0xff46518b), Color(0xff10675d), Color(0xff79488b), Color(0xff9c562b))
    var index by rememberPreference(intPreferencesKey("banner.color.$key"), -1)
    var image by rememberPreference(stringPreferencesKey("banner.image.$key"), "")
    var edit by remember(key) { mutableStateOf(false) }
    val model = if (image.isNotBlank()) File(image) else if (index < 0) art else null
    val fallback = Math.floorMod(key.hashCode(), colors.size)
    val base = colors.getOrNull(index) ?: colors[fallback]
    Box(Modifier.fillMaxWidth().aspectRatio(3f).clip(RoundedCornerShape(22.dp))
        .background(Brush.linearGradient(listOf(base, androidx.compose.ui.graphics.lerp(base, Color.Black, .32f))))) {
        if (model != null) {
            AsyncImage(model, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                listOf(Color.Black.copy(.10f), Color.Black.copy(.72f)))))
        }
        @Composable fun tool(icon: Int, label: String, alignment: Alignment, action: () -> Unit) {
            IconButton(onClick = action, modifier = Modifier.align(alignment).padding(horizontal = 4.dp)) {
                Icon(painterResource(icon), label, Modifier.size(34.dp)
                    .background(Color.Black.copy(.46f), CircleShape).padding(7.dp), tint = Color.White)
            }
        }
        tool(R.drawable.arrow_back, "Back", Alignment.TopStart, back)
        tool(R.drawable.edit, "Edit banner", Alignment.TopEnd) { edit = true }
        Column(Modifier.align(Alignment.BottomStart).padding(start = 16.dp, end = 16.dp, bottom = 10.dp)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge,
                maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            Text(if (count == 1) "1 song" else "$count songs", color = Color.White, style = MaterialTheme.typography.bodyMedium)
        }
    }
    if (edit) AlertDialog(onDismissRequest = { edit = false },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Edit banner", Modifier.weight(1f))
                IconButton(onClick = { edit = false }) { Icon(painterResource(R.drawable.close), "Cancel") }
            }
        }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    val names = listOf("Berry", "Indigo", "Teal", "Plum", "Copper")
                    colors.forEachIndexed { i, color ->
                        val active = model == null && (if (index < 0) fallback else index) == i
                        Box(Modifier.size(48.dp).semantics { contentDescription = names[i]; selected = active }
                            .clickable { index = i; image = ""; edit = false }
                            .padding(5.dp).background(color, CircleShape), contentAlignment = Alignment.Center) {
                            if (active) Icon(painterResource(R.drawable.check), null, tint = Color.White)
                        }
                    }
                }
                FilledTonalButton(onClick = { edit = false; choose() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.image), null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (image.isBlank()) "Choose photo" else "Change photo")
                }
            }
        }, confirmButton = {
            TextButton(onClick = { index = -1; image = ""; edit = false }) {
                Icon(painterResource(R.drawable.restore), null, Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Restore default")
            }
        })

}


// The player disconnects when Android covers the app with the picker. Keep
// the result registration alive independently of the player and lazy rows.
@Composable
internal fun rememberBannerPicker(key: String): () -> Unit {
    var image by rememberPreference(stringPreferencesKey("banner.image.$key"), "")
    var crop by androidx.compose.runtime.saveable.rememberSaveable(key) { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            crop = withContext(Dispatchers.IO) {
                runCatching {
                    val tmp = File.createTempFile("banner", ".jpg", context.cacheDir)
                    context.contentResolver.openInputStream(uri)!!.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                    tmp.path
                }.getOrNull()
            }
            if (crop == null) android.widget.Toast.makeText(context, "Unable to read image", 0).show()
        }
    }
    crop?.let { file ->
        BackgroundCropDialog(file, { File(file).delete(); crop = null }, { image = it; File(file).delete(); crop = null }, banner = true)
    }
    return { pick.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly)) }
}
