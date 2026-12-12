package org.grimmoir.lunera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.*
import androidx.lifecycle.compose.*
import com.convx.music.lyrics.bitchord.LrcParser
import kotlinx.coroutines.*
import java.io.File

private val cache=object:LruCache<String,Bitmap>(12*1024*1024){
    override fun sizeOf(key:String,value:Bitmap)=value.allocationByteCount
}
private val missing=LruCache<String,Boolean>(1200)
private val artworkDispatcher=Dispatchers.IO.limitedParallelism(2)
@Composable fun Cover(song:Song,modifier:Modifier,large:Boolean=false){
    val context=LocalContext.current.applicationContext
    val id=song.id+"-"+song.modified
    val key=id+large
    val art by produceState<Bitmap?>(cache.get(key),key){
        value=cache.get(key)
        if(value==null && missing.get(id)==null){
            if(!large) delay(70)
            value=withContext(artworkDispatcher){
                val reader=MediaMetadataRetriever()
                try {
                    reader.setDataSource(context,Uri.parse(song.id))
                    val raw=reader.embeddedPicture
                    if(raw==null){missing.put(id,true);return@withContext null}
                    val options=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                    BitmapFactory.decodeByteArray(raw,0,raw.size,options)
                    val limit=if(large)768 else 160
                    while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1)>limit)
                        options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
                    options.inJustDecodeBounds=false
                    BitmapFactory.decodeByteArray(raw,0,raw.size,options)?.also{cache.put(key,it)}
                }catch(e:Exception){null}finally{runCatching {reader.release()}}
            }
        }
    }
    Box(modifier.clip(round).background(Brush.linearGradient(listOf(colors.secondaryContainer,colors.primary.copy(alpha=.28f)))),contentAlignment=Alignment.Center){
        val bitmap=art
        if(bitmap!=null) Image(bitmap.asImageBitmap(),null,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Icon(Icons.Rounded.MusicNote,null,Modifier.fillMaxSize(.46f),tint=colors.primary)
    }
}

@Composable private fun Position(p:Playback,content:@Composable (Long)->Unit){
    val owner=LocalLifecycleOwner.current
    var pos by remember(p.current){mutableLongStateOf(p.player.currentPosition)}
    LaunchedEffect(owner,p.playing,p.current,p.seekVersion){
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED){
            while(isActive) {
                pos=p.player.currentPosition
                if(!p.playing) break
                delay(450)
            }
        }
    }
    content(pos)
}
@Composable fun NowPlaying(s:Song,p:Playback,liked:Boolean,like:()->Unit,back:()->Unit,focus:()->Unit,queue:()->Unit){
    var speedMenu by remember {mutableStateOf(false)}
    var timerMenu by remember {mutableStateOf(false)}
    val timer by p.timer.state.collectAsStateWithLifecycle()
    var lyrics by remember {mutableStateOf(false)}
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=20.dp),horizontalAlignment=Alignment.CenterHorizontally){
            Row(verticalAlignment=Alignment.CenterVertically){
                Action(Icons.Rounded.KeyboardArrowDown,"Minimize",click=back)
                Text("Now playing",Modifier.weight(1f),style=type.titleMedium)
                Action(Icons.Rounded.MyLocation,"Focus Song",click=focus)
                Action(Icons.Rounded.Close,"Close playback"){p.dismiss()}
            }
            Spacer(Modifier.height(14.dp))
            if(lyrics) Lyrics(s,p) else Cover(s,Modifier.widthIn(max=354.dp).fillMaxWidth(.86f).aspectRatio(1f),true)
            Row(Modifier.padding(top=22.dp),verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){
                    Text(s.title,style=type.headlineSmall,fontWeight=FontWeight.Bold,maxLines=2)
                    Text(s.artist,color=colors.onSurfaceVariant,maxLines=1)
                }
                Action(if(liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,"Toggle favorite",click=like)
            }
            Position(p){pos->
                var seek by remember(s){mutableStateOf<Float?>(null)}
                val duration=s.duration.coerceAtLeast(1)
                Slider(seek ?: (pos.toFloat()/duration).coerceIn(0f,1f),{seek=it},onValueChangeFinished={seek?.let{p.player.seekTo((it*duration).toLong())};p.seekVersion++;seek=null})
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text((seek?.let{(it*duration).toLong()}?:pos).clock(),style=type.labelMedium)
                    Text(duration.clock(),style=type.labelMedium)
                }
            }
            Row(Modifier.fillMaxWidth().padding(vertical=10.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                Action(Icons.Rounded.Shuffle,"Shuffle queue"){p.play(p.queue,p.queue.indexOf(s),true)}
                Action(Icons.Rounded.SkipPrevious,"Previous"){p.player.seekToPrevious()}
                FilledIconButton({p.toggle()},Modifier.size(62.dp)){
                    Icon(if(p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,"Play or pause",Modifier.size(36.dp))
                }
                Action(Icons.Rounded.SkipNext,"Next"){p.player.seekToNextMediaItem()}
                CompositionLocalProvider(LocalContentColor provides if(p.repeat==0) colors.onSurface else colors.primary){
                    Action(if(p.repeat==1)Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,"Repeat"){p.player.repeatMode=(p.repeat+1)%3}
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly){
                Box {
                    Action(Icons.Rounded.Speed,"Playback speed and pitch"){speedMenu=true}
                    DropdownMenu(speedMenu,{speedMenu=false}){
                        listOf(.75f,1f,1.25f,1.5f,2f).forEach { speed->
                            DropdownMenuItem({Text("Speed · "+speed+"×")},{p.player.setPlaybackSpeed(speed);speedMenu=false})
                        }
                        listOf(.9f,1f,1.1f).forEach { pitch->
                            DropdownMenuItem({Text("Pitch · "+pitch+"×")},{p.player.playbackParameters=androidx.media3.common.PlaybackParameters(p.player.playbackParameters.speed,pitch);speedMenu=false})
                        }
                    }
                }
                Action(Icons.Rounded.Lyrics,"Lyrics"){lyrics=!lyrics}
                Box{
                    Action(if(timer.isActive) Icons.Rounded.AlarmOn else Icons.Rounded.Bedtime,"Sleep timer"){timerMenu=true}
                    DropdownMenu(timerMenu,{timerMenu=false}){
                        listOf(-1,15,30,60,0).forEach{min->
                            DropdownMenuItem({Text(when(min){0->"Cancel timer";-1->"End of song";else->"$min minutes"})},{if(min==0)p.timer.clear() else p.timer.start(min);timerMenu=false})
                        }
                    }
                }
                Action(Icons.Rounded.QueueMusic,"Queue",click=queue)
            }
        }
    }
}
@Composable private fun Lyrics(s:Song,p:Playback){
    val context=LocalContext.current
    val file=remember(s){File(context.filesDir,"lyrics-"+s.id.substringAfter("content://").replace('/','_'))}
    var revision by remember {mutableIntStateOf(0)}
    val scope=rememberCoroutineScope()
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null) scope.launch {
            try {
                withContext(Dispatchers.IO){
                    val text=context.contentResolver.openInputStream(uri)!!.bufferedReader().use { reader ->
                        val b=CharArray(1000000)
                        val n=reader.read(b)
                        require(n>0)
                        String(b,0,n)
                    }
                    file.writeText(LocalLyricsTiming.normalize(text))
                }; revision++
            }catch(e:Exception){android.widget.Toast.makeText(context,"Couldn’t read lyrics",0).show()}
        }
    }
    val text by produceState("",file,revision){value=withContext(Dispatchers.IO){if(file.exists()) file.readText() else ""}}
    val lines=remember(text){LrcParser.parse(text)}
    Column(Modifier.height(290.dp)){
        TextButton({pick.launch(arrayOf("*/*"))}){Text("Choose local lyrics")}
        val list=rememberLazyListState()
        Position(p){pos->
            val index=lines.indexOfLast {it.timeMs<=pos}
            LaunchedEffect(index){if(index>=0) list.animateScrollToItem((index-1).coerceAtLeast(0))}
            LazyColumn(state=list){
                if(lines.isEmpty()) item {Text(text)}
                itemsIndexed(lines){i,l->Text(l.text,Modifier.clickable{p.player.seekTo(l.timeMs)}.padding(6.dp),color=if(i==index) colors.primary else colors.onSurface)}
            }
        }
    }
}
