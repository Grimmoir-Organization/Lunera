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

@Composable
internal fun CollectionBanner(key: String, title: String, count: Int, art: String?, choose: () -> Unit, back: () -> Unit) {
    val colors = listOf(Color(0xff963353), Color(0xff46518b), Color(0xff10675d), Color(0xff79488b), Color(0xff9c562b))
    var index by rememberPreference(intPreferencesKey("banner.color.$key"), -1)
    var image by rememberPreference(stringPreferencesKey("banner.image.$key"), "")
    var edit by remember { mutableStateOf(false) }
    val model = if (image.isNotBlank()) File(image) else if (index < 0) art else null
    Box(Modifier.fillMaxWidth().heightIn(min = 116.dp).clip(RoundedCornerShape(22.dp))
        .background(colors.getOrNull(index) ?: colors[Math.floorMod(key.hashCode(), colors.size)])) {
        if (model != null) {
            AsyncImage(model, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = .48f)))
        }
        Column(Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = back) { Text("‹ Back", color = Color.White) }
                TextButton(onClick = { edit = true }) { Text("Edit banner", color = Color.White) }
            }
            Text(title, color = Color.White, style = MaterialTheme.typography.headlineSmall)
            Text("$count songs", color = Color.White, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
    if (edit) AlertDialog(onDismissRequest = { edit = false }, title = { Text("Edit banner") }, text = {
        Column {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                colors.forEachIndexed { i, c ->
                    Box(Modifier.size(48.dp).clickable { index = i; image = ""; edit = false }.padding(4.dp).background(c, CircleShape))
                }
            }
            TextButton(onClick = { edit = false; choose() }) { Text("Choose and crop image") }
        }
    }, confirmButton = { TextButton(onClick = { index = -1; image = ""; edit = false }) { Text("Reset") } },
        dismissButton = { TextButton(onClick = { edit = false }) { Text("Cancel") } })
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
