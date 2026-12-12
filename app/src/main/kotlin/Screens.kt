package org.grimmoir.lunera

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.convx.music.history.*
import kotlinx.coroutines.*
import org.grimmoir.lunera.ui.screens.library.SongFocusPosition

val colors @Composable get()=MaterialTheme.colorScheme
val type @Composable get()=MaterialTheme.typography
val round=RoundedCornerShape(18.dp)
fun String.name()=substringAfter(':').substringAfterLast('/')
fun String.path()=replace("external_primary:","Device / ").replace(":"," / ")
fun Long.clock()="%d:%02d".format(coerceAtLeast(0)/60000,coerceAtLeast(0)/1000%60)

@Composable fun Action(icon:ImageVector,name:String,enabled:Boolean=true,click:()->Unit) {
    IconButton(click,enabled=enabled){Icon(icon,name)}
}
@Composable fun Line(title:String,detail:String,mod:Modifier=Modifier){
    Column(mod){
        Text(title,maxLines=1,overflow=TextOverflow.Ellipsis,style=type.titleMedium)
        Text(detail,maxLines=1,overflow=TextOverflow.Ellipsis,color=colors.onSurfaceVariant,style=type.bodySmall)
    }
}
@Composable fun Picker(folders:Map<String,List<Song>>,initial:Set<String>,title:String,save:(Set<String>)->Unit,back:(()->Unit)?,refresh:()->Unit){
    var marked by remember(initial){mutableStateOf(initial)}
    if(back!=null) BackHandler {back()}
    Column(Modifier.fillMaxSize().padding(horizontal=18.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically){
            if(back!=null) Action(Icons.Rounded.ArrowBack,"Back",click=back)
            Text(title,Modifier.weight(1f),style=type.headlineSmall,fontWeight=FontWeight.Bold)
            Action(Icons.Rounded.Refresh,"Refresh",click=refresh)
        }
        Text(if(title.startsWith("All")) "Unchecked folders stay in Folders and History." else "Each selected folder plays like a playlist. You can change this later.",color=colors.onSurfaceVariant,modifier=Modifier.padding(vertical=10.dp))
        TextButton({marked=if(marked.containsAll(folders.keys)) emptySet() else folders.keys.toSet()}) {
            Text(if(marked.containsAll(folders.keys)) "Clear selection" else "Select all")
        }
        LazyColumn(Modifier.weight(1f)){
            if(folders.isEmpty()) item {Text("No audio found. Add music to your device and refresh.")}
            items(folders.keys.toList(),key={it}) { key ->
                val on=key in marked
                Row(Modifier.fillMaxWidth().clickable { marked=if(on) marked-key else marked+key }.padding(vertical=12.dp),verticalAlignment=Alignment.CenterVertically){
                    Line(key.name(),key.path()+" · "+folders[key]?.size,Modifier.weight(1f))
                    Checkbox(on,null)
                }
            }
        }
        Button({save(marked.toSet())},Modifier.fillMaxWidth().padding(vertical=12.dp),enabled=title.startsWith("All")||marked.isNotEmpty()||folders.isEmpty()){
            Text(if(back==null) "Open library" else "Save selection")
        }
    }
}
private val tabs=listOf("Songs","Folders","History","Settings")
private val icons=listOf(Icons.Rounded.LibraryMusic,Icons.Rounded.Folder,Icons.Rounded.History,Icons.Rounded.Settings)
@Composable fun Home(lib:Library,p:Playback,save:(Set<String>)->Unit,hide:(Set<String>)->Unit,refresh:()->Unit,auto:Boolean,setAuto:(Boolean)->Unit,check:()->Unit){
    var tab by rememberSaveable {mutableIntStateOf(0)}
    var folder by rememberSaveable {mutableStateOf<String?>(null)}
    var edit by rememberSaveable {mutableIntStateOf(0)}
    var query by rememberSaveable {mutableStateOf("")}
    var searching by rememberSaveable {mutableStateOf(false)}
    var expanded by rememberSaveable {mutableStateOf(false)}
    var sort by rememberSaveable {mutableIntStateOf(0)}
    var focus by remember {mutableStateOf<String?>(null)}
    var pulse by remember {mutableIntStateOf(0)}
    val prefs=remember { p.getSharedPreferences("library",0) }
    var likes by remember {mutableStateOf(prefs.getStringSet("likes",emptySet())!!.toSet())}
    var playlists by remember {mutableStateOf(readLists(prefs))}
    var adding by remember {mutableStateOf<Song?>(null)}
    val playlist=folder?.takeIf{it.startsWith("list:")}?.removePrefix("list:")
    fun updateList(name:String,ids:List<String>){
        playlists=if(ids.isEmpty()) playlists-name else playlists+(name to ids)
        writeLists(prefs,playlists)
        if(ids.isEmpty() && name==playlist) folder=null
    }
    adding?.let { song->
        PlaylistDialog(song,playlists,{adding=null}) { name->
            updateList(name,(playlists[name].orEmpty()+song.id).distinct())
            adding=null
        }
    }
    val events by History.get(p).events.collectAsStateWithLifecycle()
    val current=p.current
    val controller=LocalSoftwareKeyboardController.current
    fun go(index:Int,key:String?=null){
        controller?.hide()
        query="";searching=false;folder=key;tab=index;focus=null
    }
    val history=remember(events,lib){events.flatMap{it.records}.mapNotNull{lib.byId[it.songId]}.distinctBy{it.id}}
    val base=remember(lib,tab,folder,history,likes,sort,p.queue,playlists){
        val list=when {
            playlist!=null -> playlists[playlist].orEmpty().mapNotNull{lib.byId[it]}
            folder=="liked" -> lib.scanned.filter { it.id in likes }
            folder=="queue" -> p.queue
            folder!=null -> lib.folder(folder!!)
            tab==2 -> history
            else -> lib.all
        }
        if(tab==2 || folder=="queue" || playlist!=null) list else when(sort){
            1 -> list.sortedBy {it.artist.lowercase()}
            2 -> list.sortedByDescending {it.added}
            else -> list
        }
    }
    val visible by produceState(base,query,base){
        value=if(query.isBlank()) base else { delay(100);withContext(Dispatchers.Default){base.search(query)} }
    }
    val tracks=if(query.isBlank()) base else visible
    fun locate(){
        val id=current?.id ?: prefs.getString("last_track",null) ?: return
        if(tab==3 || tab==1 && folder==null || tracks.none { it.id==id }){
            val key=lib.focusFolder(id,lib.all)
            if(key==null) go(0) else go(1,key)
        }
        expanded=false;controller?.hide();focus=id;pulse++
    }
    fun like(id:String){
        likes=if(id in likes) likes-id else likes+id
        prefs.edit().putStringSet("likes",likes).apply()
    }
    if(edit!=0) {
        val selected=remember(lib){lib.folders.filterKeys { it in lib.selected }}
        if(edit==1) Picker(lib.folders,lib.selected,"Music folders",{save(it);edit=0},{edit=0},refresh)
        else Picker(selected,lib.selected-lib.hidden,"All Songs folders",{hide(lib.selected-it);edit=0},{edit=0},refresh)
        return
    }
    BackHandler(expanded || searching || folder!=null || tab!=0){
        when {expanded->expanded=false;searching->{searching=false;query=""};folder!=null->go(1);else->go(0)}
    }
    LaunchedEffect(current){if(current==null) expanded=false}
    Box(Modifier.fillMaxSize()){
        Column(Modifier.fillMaxSize()){
            val listing=tab==0||tab==2||folder!=null
            val title=playlist ?: when(folder){null->if(tab==0)"All Songs" else tabs[tab];"liked"->"Favorites";"queue"->"Queue";else->folder!!.name()}
            Row(Modifier.fillMaxWidth().padding(start=12.dp,end=4.dp).heightIn(min=64.dp),verticalAlignment=Alignment.CenterVertically){
                if(folder!=null) Action(Icons.Rounded.ArrowBack,"Back"){go(1)}
                Text(title,Modifier.weight(1f),style=type.headlineSmall,fontWeight=FontWeight.Bold,maxLines=1,overflow=TextOverflow.Ellipsis)
                if(listing){
                    Action(Icons.Rounded.MyLocation,"Focus Song",current!=null || prefs.contains("last_track")){locate()}
                    Action(if(searching) Icons.Rounded.Close else Icons.Rounded.Search,if(searching)"Close search" else "Search"){
                        searching=!searching;query=""
                    }
                    if(tab!=2&&folder!="queue"&&playlist==null) {
                        var open by remember {mutableStateOf(false)}
                        Box {
                            Action(Icons.Rounded.Sort,"Sort"){open=true}
                            DropdownMenu(open,{open=false}) {
                                listOf("Song title","Artist","Recently added").forEachIndexed { i,name ->
                                    DropdownMenuItem({Text(name)},onClick={sort=i;open=false})
                                }
                            }
                        }
                    }
                }
            }
            if(searching) OutlinedTextField(query,{query=it},Modifier.fillMaxWidth().padding(horizontal=14.dp),singleLine=true,shape=round,placeholder={Text("Song, artist or album")})
            Box(Modifier.weight(1f)){
                key(tab,folder) {
                    val show=remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(Unit){show.animateTo(1f,tween(160))}
                    Column(Modifier.fillMaxSize().graphicsLayer {alpha=show.value;translationY=(1-show.value)*12.dp.toPx()}){
                        when{
                            listing -> Songs(tracks,p,focus,pulse,likes,::like,tab==2,folder=="queue", {adding=it},if(playlist!=null) {song:Song->updateList(playlist,playlists[playlist].orEmpty()-song.id)} else null)
                            tab==1 -> LazyColumn {
                                if(current==null) p.resumeId?.let{lib.byId[it]}?.let{last->
                                    item {Option(Icons.Rounded.PlayCircle,"Resume last queue",last.title){p.resume(lib)}}
                                }
                                item { Option(Icons.Rounded.Favorite,"Favorites",likes.size.toString()+" songs"){go(1,"liked")} }
                                items(playlists.keys.sorted()){name->
                                    Option(Icons.Rounded.PlaylistPlay,name,"Playlist · "+playlists[name]?.size+" songs"){go(1,"list:"+name)}
                                }
                                items(lib.selected.sortedBy {it.name().lowercase()},key={it}){id->
                                    Option(Icons.Rounded.Folder,id.name(),id.path()+" · "+lib.folder(id).size+" songs"){go(1,id)}
                                }
                                item {Option(Icons.Rounded.CreateNewFolder,"Manage music folders","Choose folders to scan"){edit=1}}
                            }
                            else -> Column(Modifier.verticalScroll(rememberScrollState())){
                                Option(Icons.Rounded.Folder,"Music folders",""+lib.selected.size+" selected"){edit=1}
                                Option(Icons.Rounded.LibraryMusic,"All Songs folders",""+lib.all.size+" songs included"){edit=2}
                                Option(Icons.Rounded.Refresh,"Refresh library","Find new or moved songs",refresh)
                                Option(Icons.Rounded.Update,"Automatic update checks",if(auto)"On · Once a day when opened" else "Off"){setAuto(!auto)}
                                Option(Icons.Rounded.SystemUpdate,"Check for updates","Lunera "+BuildConfig.VERSION_NAME,check)
                                Text("Lunera by Grimmoir Organization\nBased on Convx 2.0.5 · GPL-3.0",Modifier.padding(18.dp),style=type.bodySmall,color=colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            if(current!=null) Surface(Modifier.padding(horizontal=10.dp,vertical=4.dp).fillMaxWidth().clickable{expanded=true},shape=round,color=colors.secondaryContainer){
                Row(Modifier.padding(start=10.dp,top=6.dp,bottom=6.dp),verticalAlignment=Alignment.CenterVertically){
                    Cover(current,Modifier.size(44.dp))
                    Line(current.title,current.artist,Modifier.weight(1f).padding(horizontal=10.dp))
                    Action(if(p.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,"Play or pause"){p.toggle()}
                    Action(Icons.Rounded.SkipNext,"Next"){p.player.seekToNextMediaItem()}
                    Action(Icons.Rounded.Close,"Close playback"){p.dismiss()}
                }
            }
            NavigationBar(windowInsets=WindowInsets(0),containerColor=colors.surface) {
                tabs.forEachIndexed { i,name->NavigationBarItem(tab==i,{go(i)},{Icon(icons[i],null)},label={Text(name,maxLines=1)}) }
            }
        }
        AnimatedVisibility(expanded && current!=null,enter=slideInVertically(tween(230)){it},exit=slideOutVertically(tween(180)){it}) {
            if(current!=null) NowPlaying(current,p,current.id in likes,{like(current.id)},{expanded=false},{locate()},{expanded=false;go(1,"queue")})
        }
    }
}
@Composable fun Option(icon:ImageVector,title:String,detail:String,click:()->Unit){
    Row(Modifier.fillMaxWidth().clickable(onClick=click).padding(horizontal=18.dp,vertical=14.dp),verticalAlignment=Alignment.CenterVertically){
        Icon(icon,null,Modifier.size(26.dp),tint=colors.primary)
        Line(title,detail,Modifier.weight(1f).padding(horizontal=16.dp))
        Icon(Icons.Rounded.ChevronRight,null,tint=colors.onSurfaceVariant)
    }
}

@Composable fun Songs(tracks:List<Song>,p:Playback,focus:String?,pulse:Int,likes:Set<String>,like:(String)->Unit,history:Boolean,queue:Boolean,add:(Song)->Unit,remove:((Song)->Unit)?){
    val state=rememberLazyListState()
    var highlighted by remember {mutableStateOf<String?>(null)}
    LaunchedEffect(focus,pulse,tracks){
        highlighted=null
        if(focus!=null){
            val target=SongFocusPosition.find(tracks.map{it.id},focus,null) ?: return@LaunchedEffect
            if(kotlin.math.abs(state.firstVisibleItemIndex-target.rowIndex)>14)
                state.scrollToItem((target.rowIndex-2).coerceAtLeast(0))
            state.animateScrollToItem(target.rowIndex,-state.layoutInfo.viewportEndOffset/3)
            highlighted=focus
            delay(1400)
            highlighted=null
        } else state.scrollToItem(0)
    }
    val keyboard=LocalSoftwareKeyboardController.current
    LazyColumn(Modifier.fillMaxSize(),state=state){
        item("controls"){
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Text(if(history)"Recent · "+tracks.size else ""+tracks.size+" songs",Modifier.weight(1f),style=type.bodyMedium,color=colors.onSurfaceVariant)
                FilledTonalButton({p.play(tracks,tracks.indices.random(),true)},enabled=tracks.isNotEmpty()){
                    Icon(Icons.Rounded.Shuffle,"Shuffle")
                }
                Button({p.play(tracks)},enabled=tracks.isNotEmpty()){
                    Icon(Icons.Rounded.PlayArrow,null)
                    Text("Play")
                }
            }
        }
        if(tracks.isEmpty()) item {
            Text(if(history)"Songs you play from any folder appear here." else "No songs here. Check your search or selected folders.",Modifier.padding(22.dp))
        }
        itemsIndexed(tracks,key={_,s->s.id}){i,s->
            val active=p.current?.id==s.id
            val bg by animateColorAsState(if(highlighted==s.id)colors.primary.copy(alpha=.32f) else if(active) colors.secondaryContainer else colors.surface)
            Row(Modifier.fillMaxWidth().padding(horizontal=8.dp).clip(round).background(bg).clickable {
                keyboard?.hide()
                if(queue && tracks===p.queue){p.player.seekToDefaultPosition(i);p.player.play()} else p.play(tracks,i)
            }.padding(horizontal=8.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically){
                Cover(s,Modifier.size(48.dp))
                Line(s.title,s.artist+" · "+s.duration.clock(),Modifier.weight(1f).padding(horizontal=12.dp))
                if(active) Icon(Icons.Rounded.GraphicEq,"Current song",tint=colors.primary)
                var open by remember {mutableStateOf(false)}
                Box {
                    Action(Icons.Rounded.MoreVert,"Song options"){open=true}
                    DropdownMenu(open,{open=false}){
                        DropdownMenuItem({Text("Add to playlist")},{open=false;add(s)})
                        if(remove!=null) DropdownMenuItem({Text("Remove from playlist")},{open=false;remove(s)})
                    }
                }
                Action(if(s.id in likes) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,"Toggle favorite"){like(s.id)}
            }
        }
    }
}
