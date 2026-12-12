/** Copyright (C) 2026 Grimmoir Organization. SPDX-License-Identifier: GPL-3.0-only */
package org.grimmoir.lunera.ui.screens.settings

import android.graphics.Bitmap
import android.graphics.Matrix
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.datastore.preferences.core.stringPreferencesKey
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File
import kotlin.math.*
import kotlinx.coroutines.*
import org.grimmoir.lunera.ui.ios.compat.Text
import org.grimmoir.lunera.utils.rememberPreference

internal val MotionFrameKey = stringPreferencesKey("homeBackgroundFrame")

// The frame uses coordinates in the rotated source, independent of the screen density.
internal data class MediaFrame(val turns: Int, val crop: Rect, val aspect: Float) {
    fun encode() = listOf(turns, crop.left, crop.top, crop.right, crop.bottom, aspect).joinToString(",")
    companion object {
        fun parse(raw: String) = runCatching {
            val v = raw.split(",").map { it.toFloat() }
            require(v.size == 6 && v.all { it.isFinite() } && v[0] in 0f..3f && v[5] in .01f..100f)
            val box = Rect(v[1], v[2], v[3], v[4])
            require(box.left >= 0 && box.top >= 0 && box.right <= 1 && box.bottom <= 1 && box.width >= .04f && box.height >= .04f)
            MediaFrame(v[0].toInt(), box, v[5])
        }.getOrNull()
    }
}

// TextureView and animated backgrounds both start with a source stretched to the view.
internal fun androidx.compose.ui.graphics.GraphicsLayerScope.frameMedia(frame: MediaFrame?, aspect: Float, overscan: Float) {
    if (size.width <= 0 || size.height <= 0) return
    val r = frame?.crop ?: Rect(0f, 0f, 1f, 1f)
    val turns = frame?.turns ?: 0
    val rotated = turns % 2 == 1
    val ratio = frame?.aspect ?: aspect.takeIf { it > 0 } ?: (size.width / size.height)
    val h = max(size.width / (ratio * r.width), size.height / r.height) * overscan
    val w = h * ratio
    scaleX = (if (rotated) h else w) / size.width
    scaleY = (if (rotated) w else h) / size.height
    rotationZ = turns * 90f
    translationX = (.5f - r.center.x) * w
    translationY = (.5f - r.center.y) * h
}

@Composable
fun BackgroundCropDialog(path: String, onDismiss: () -> Unit, onSaved: (String) -> Unit, banner: Boolean = false, setFrame: (String) -> Unit = {}) {
    val motion = !banner && (path.endsWith(".mp4", true) || path.endsWith(".gif", true))
    val (saved) = rememberPreference(MotionFrameKey, "")
    val (current) = rememberPreference(org.grimmoir.lunera.constants.HomeBackgroundPathKey, "")
    val metrics = LocalContext.current.resources.displayMetrics
    FrameEditor(Uri.fromFile(File(path)), if (banner) 3f else metrics.widthPixels.toFloat()/metrics.heightPixels,
        if (motion && current == path) MediaFrame.parse(saved) else null, path.endsWith(".mp4", true),
        motion, true, onDismiss) { output, frame ->
        if (!banner) setFrame(if (motion) frame.encode() else "")
        onSaved(output?.absolutePath ?: path)
    }
}

@Composable
internal fun EditPickedImage(uri: Uri, dismiss: () -> Unit, permanent: Boolean = false, save: (Uri) -> Unit) {
    val c = LocalContext.current
    FrameEditor(uri, 1f, null, false, false, permanent, dismiss) { file, _ ->
        save(FileProvider.getUriForFile(c, c.packageName + ".FileProvider", requireNotNull(file)))
    }
}

private fun initialBox(aspect: Float, target: Float): Rect {
    val w = min(1f, target / aspect).coerceAtLeast(.06f)
    val h = min(1f, aspect / target).coerceAtLeast(.06f)
    return Rect((1-w)/2, (1-h)/2, (1+w)/2, (1+h)/2)
}

@Composable
private fun FrameEditor(uri: Uri, target: Float, initial: MediaFrame?, video: Boolean, motion: Boolean,
                        permanent: Boolean, dismiss: () -> Unit, save: (File?, MediaFrame) -> Unit) {
    val c = LocalContext.current
    val scope = rememberCoroutineScope()
    var turns by remember(uri) { mutableIntStateOf(initial?.turns ?: 0) }
    var selection by remember(uri) { mutableStateOf(initial?.crop) }
    var busy by remember { mutableStateOf(false) }
    var error by remember(uri) { mutableStateOf(false) }
    val raw by produceState<Bitmap?>(null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (video) {
                    val retriever = MediaMetadataRetriever()
                    try {
                        retriever.setDataSource(c, uri)
                        retriever.getFrameAtTime(0)
                    } finally { retriever.release() }
                } else {
                    val request = ImageRequest.Builder(c).data(uri).size(if (permanent) 2560 else 1440).allowHardware(false).build()
                    (c.imageLoader.execute(request) as? SuccessResult)?.image?.toBitmap()
                }
            }.getOrNull()
        }
        error = value == null
    }
    val source = raw
    val oriented by produceState<Pair<Int, Bitmap>?>(null, source, turns) {
        if (source == null) return@produceState
        val angle = turns
        value = angle to withContext(Dispatchers.Default) {
            if (angle == 0) source else Bitmap.createBitmap(source, 0, 0, source.width, source.height,
                Matrix().apply { setRotate(angle * 90f) }, true)
        }
    }
    val bitmap = oriented?.takeIf { it.first == turns }?.second
    val aspect = if (bitmap == null) 1f else bitmap.width.toFloat() / bitmap.height
    val box = selection ?: initialBox(aspect, target)
    Dialog(onDismissRequest = { if (!busy) dismiss() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF111115)).safeDrawingPadding().padding(12.dp)) {
            @Composable fun Action(label: String, enabled: Boolean = true, click: () -> Unit) {
                Text(label, Modifier.clickable(enabled = enabled && !busy, onClick = click)
                    .padding(horizontal = 14.dp, vertical = 14.dp), color = if (enabled) Color.White else Color.Gray)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Action("Cancel") { dismiss() }
                Action(if (busy) "Saving…" else "Done", bitmap != null) {
                    val image = bitmap ?: return@Action
                    val frame = MediaFrame(turns, box, aspect)
                    if (motion) { save(null, frame); return@Action }
                    busy = true
                    scope.launch {
                        val file = withContext(Dispatchers.IO) {
                            runCatching {
                                val x = (box.left * image.width).toInt().coerceIn(0, image.width-1)
                                val y = (box.top * image.height).toInt().coerceIn(0, image.height-1)
                                val part = Bitmap.createBitmap(image, x, y,
                                    (box.width * image.width).roundToInt().coerceIn(1, image.width-x),
                                    (box.height * image.height).roundToInt().coerceIn(1, image.height-y))
                                val png = part.hasAlpha()
                                val out = File.createTempFile("lunera_background_crop_", if (png) ".png" else ".jpg",
                                    if (permanent) c.filesDir else c.cacheDir)
                                out.outputStream().use { check(part.compress(if (png) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 95, it)) }
                                out
                            }.getOrNull()
                        }
                        busy = false
                        if (file != null) save(file, frame) else error = true
                    }
                }
            }
            Box(Modifier.fillMaxWidth().weight(1f).padding(12.dp), contentAlignment = Alignment.Center) {
                if (bitmap != null) Box(Modifier.aspectRatio(aspect)) {
                    Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize())
                    val current by rememberUpdatedState(box)
                    Canvas(Modifier.matchParentSize().pointerInput(bitmap, busy) {
                        if (busy) return@pointerInput
                        var horizontal = 0
                        var vertical = 0
                        detectDragGestures(onDragStart = { point ->
                            fun edge(p: Float, a: Float, b: Float) = when {
                                min(abs(p-a), abs(p-b)) > 26.dp.toPx() -> 0
                                abs(p-a) < abs(p-b) -> -1
                                else -> 1
                            }
                            horizontal = edge(point.x, current.left*size.width, current.right*size.width)
                            vertical = edge(point.y, current.top*size.height, current.bottom*size.height)
                        }) { change, delta ->
                            change.consume()
                            val b = selection ?: current
                            val dx = delta.x / size.width
                            val dy = delta.y / size.height
                            selection = if (horizontal == 0 && vertical == 0) b.translate(
                                dx.coerceIn(-b.left, 1-b.right), dy.coerceIn(-b.top, 1-b.bottom))
                            else Rect(
                                if (horizontal < 0) (b.left+dx).coerceIn(0f, max(0f,b.right-.05f)) else b.left,
                                if (vertical < 0) (b.top+dy).coerceIn(0f, max(0f,b.bottom-.05f)) else b.top,
                                if (horizontal > 0) (b.right+dx).coerceIn(min(1f,b.left+.05f),1f) else b.right,
                                if (vertical > 0) (b.bottom+dy).coerceIn(min(1f,b.top+.05f),1f) else b.bottom)
                        }
                    }) {
                        val r = Rect(box.left*size.width, box.top*size.height, box.right*size.width, box.bottom*size.height)
                        val shade = Color.Black.copy(alpha = .6f)
                        drawRect(shade, size = Size(size.width,r.top))
                        drawRect(shade, Offset(0f,r.bottom), Size(size.width,size.height-r.bottom))
                        drawRect(shade, Offset(0f,r.top), Size(r.left,r.height))
                        drawRect(shade, r.topRight, Size(size.width-r.right,r.height))
                        drawRect(Color.White, r.topLeft, r.size, style = Stroke(1.5.dp.toPx()))
                        listOf(r.topLeft, r.topRight, r.bottomLeft, r.bottomRight).forEach { drawCircle(Color.White, 6.dp.toPx(), it) }
                    }
                } else if (!error) Text("Loading…", color = Color.White)
            }
            Text(if (error) "Could not edit this file" else "Drag corners to crop or drag inside to move",
                Modifier.align(Alignment.CenterHorizontally), color = Color.LightGray, fontSize = 14.sp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Action("Reset", bitmap != null) { turns = 0; selection = Rect(0f,0f,1f,1f) }
                Action("Rotate", bitmap != null) {
                    selection = Rect(1-box.bottom, box.left, 1-box.top, box.right)
                    turns = (turns+1)%4
                }
            }
        }
    }
}

@Composable
internal fun rememberMotionFrame(): MediaFrame? {
    val (raw) = rememberPreference(MotionFrameKey, "")
    return remember(raw) { MediaFrame.parse(raw) }
}
