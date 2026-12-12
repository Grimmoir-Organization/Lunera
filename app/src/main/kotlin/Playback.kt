@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
package org.grimmoir.lunera

import android.app.PendingIntent
import android.content.Intent
import android.os.*
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.media3.common.*
import androidx.media3.datasource.ContentDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.*
import com.convx.music.playback.PlaybackSleepTimer
import com.google.common.util.concurrent.Futures
import kotlinx.coroutines.*

class Playback: MediaSessionService(), Player.Listener {
    inner class Local: Binder() { val service get()=this@Playback }
    override fun onBind(intent:Intent?):IBinder? = if(intent?.action=="lunera.player") Local() else super.onBind(intent)
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    lateinit var player:ExoPlayer
        private set
    val timer=PlaybackSleepTimer(scope,SystemClock::elapsedRealtime){ player.pause() }
    var queue by mutableStateOf(emptyList<Song>())
        private set
    var current by mutableStateOf<Song?>(null)
        private set
    var playing by mutableStateOf(false)
    var repeat by mutableIntStateOf(0)
    private var session:MediaSession?=null
    private val saved by lazy { getSharedPreferences("lunera",0) }
    var resumeId by mutableStateOf<String?>(null)
    private fun checkpoint(){
        val song=current ?: return
        val pos=player.currentPosition.coerceAtLeast(0)
        saved.edit().putString("checkpoint",song.id).putLong("position",pos).apply()
        resumeId=song.id
    }
    fun resume(lib:Library){
        val id=resumeId ?: return
        val ids=saved.getString("queue","").orEmpty().split('\n')
        val list=ids.mapNotNull { lib.byId[it] }
        val i=list.indexOfFirst { it.id==id }
        if(i>=0) play(list,i,false,saved.getLong("position",0))
    }
    private var logged=false
    private var request:Job?=null
    private val close=SessionCommand("LUNERA_CLOSE",Bundle.EMPTY)
    private val callback=object:MediaSession.Callback {
        override fun onConnect(session:MediaSession,controller:MediaSession.ControllerInfo):MediaSession.ConnectionResult {
            val commands=MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(close).build()
            val controls=Player.Commands.Builder().addAllCommands().remove(Player.COMMAND_CHANGE_MEDIA_ITEMS)
                .remove(Player.COMMAND_SET_MEDIA_ITEM).build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands).setAvailablePlayerCommands(controls).build()
        }
        override fun onCustomCommand(session:MediaSession,controller:MediaSession.ControllerInfo,cmd:SessionCommand,args:Bundle):com.google.common.util.concurrent.ListenableFuture<SessionResult> {
            if(cmd!=close) return Futures.immediateFuture(SessionResult(SessionResult.RESULT_ERROR_NOT_SUPPORTED))
            // Acknowledge before releasing the session, and ignore stale close callbacks.
            Handler(mainLooper).post { if(this@Playback.session===session) dismiss() }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }
    override fun onCreate(){
        super.onCreate()
        player=ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory { ContentDataSource(this) })
            .setAudioAttributes(AudioAttributes.DEFAULT,true).setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL).build()
        player.addListener(this)
        resumeId=saved.getString("checkpoint",null)
    }
    private fun open(){
        if(session!=null) return
        val action=CommandButton.Builder(CommandButton.ICON_UNDEFINED).setCustomIconResId(R.drawable.close).setDisplayName("Close").setSessionCommand(close).build()
        val launch=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        session=MediaSession.Builder(this,player).setCallback(callback).setSessionActivity(launch)
            .setMediaButtonPreferences(listOf(action)).build()
        addSession(session!!)
    }
    override fun onGetSession(controllerInfo:MediaSession.ControllerInfo)=session
    fun play(list:List<Song>,index:Int=0,shuffle:Boolean=false,position:Long=0) {
        if(index !in list.indices) return
        request?.cancel()
        request=scope.launch {
            val (ordered,items,ids)=withContext(Dispatchers.Default) {
                val ordered=if(shuffle) list.shuffleFrom(index) else list
                val items=ordered.map { song ->
                    MediaItem.Builder().setMediaId(song.id).setUri(song.id)
                        .setMediaMetadata(MediaMetadata.Builder().setTitle(song.title).setArtist(song.artist)
                        .setAlbumTitle(song.album).build()).build()
                }
                Triple(ordered,items,ordered.joinToString("\n"){it.id})
            }
            saved.edit().putString("queue",ids).apply()
            open()
            queue=ordered
            player.setMediaItems(items,if(shuffle) 0 else index,position)
            player.prepare()
            player.play()
        }
    }
    var seekVersion by mutableIntStateOf(0)
    fun toggle(){
        if(player.playWhenReady && player.playbackState!=Player.STATE_ENDED) player.pause()
        else {
            if(player.playbackState==Player.STATE_ENDED) player.seekToDefaultPosition(0)
            if(player.playbackState==Player.STATE_IDLE) player.prepare()
            player.play()
        }
    }
    override fun onMediaItemTransition(item:MediaItem?,reason:Int){
        current=queue.getOrNull(player.currentMediaItemIndex)?.takeIf { it.id==item?.mediaId }
        logged=false
        if(reason==Player.MEDIA_ITEM_TRANSITION_REASON_AUTO || reason==Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) timer.onTrackEnded()
    }
    override fun onEvents(p:Player,events:Player.Events){
        if(playing && !p.isPlaying) checkpoint()
        playing=p.isPlaying
        repeat=p.repeatMode
        if(p.playbackState==Player.STATE_ENDED) timer.onTrackEnded()
        val track=current
        if(playing && !logged && track!=null && p.currentMediaItem?.mediaId==track.id){
            logged=true
            checkpoint()
            History.get(this).refresh(track.id)
            getSharedPreferences("lunera",0).edit().putString("last_track",track.id).apply()
        }
    }
    override fun onPlayerError(error:PlaybackException) {
        Toast.makeText(this,"Unable to play this file. Check access or choose another song.",Toast.LENGTH_SHORT).show()
    }
    private fun detach(){
        val old=session ?: return
        session=null
        removeSession(old)
        old.release()
    }
    fun dismiss(){
        request?.cancel()
        checkpoint()
        timer.clear()
        detach()
        player.pause()
        player.stop()
        player.clearMediaItems()
        current=null
        queue=emptyList()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }
    override fun onTaskRemoved(rootIntent:Intent?){
        if(!player.playWhenReady || player.playbackState==Player.STATE_ENDED || current==null) dismiss()
    }
    override fun onDestroy(){
        checkpoint()
        scope.cancel()
        timer.release()
        detach()
        player.removeListener(this)
        player.release()
        super.onDestroy()
    }
}
