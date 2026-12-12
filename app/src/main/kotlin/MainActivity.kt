package org.grimmoir.lunera

import android.content.*
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.*
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.convx.music.utils.LocalFolderIndex
import kotlinx.coroutines.*

class MainActivity:ComponentActivity(),ServiceConnection {
    private var playback by mutableStateOf<Playback?>(null)
    private var bound=false
    override fun onServiceConnected(name:ComponentName, binder:IBinder){ playback=(binder as Playback.Local).service }
    override fun onServiceDisconnected(name:ComponentName){playback=null}
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        bound=bindService(Intent(this,Playback::class.java).setAction("lunera.player"),this,BIND_AUTO_CREATE)
        setContent {
            val dark=isSystemInDarkTheme()
            val colors=if(dark) darkColorScheme(primary=Color(0xFFFF91A5),onPrimary=Color(0xFF57001B),
                background=Color(0xFF100F14),surface=Color(0xFF100F14),surfaceContainer=Color(0xFF211F28),
                secondaryContainer=Color(0xFF562234),onSecondaryContainer=Color(0xFFFFDFE7))
            else lightColorScheme(primary=Color(0xFFBF153F),background=Color(0xFFFFF8F8),surface=Color(0xFFFFF8F8),
                secondaryContainer=Color(0xFFFFD9E1),onSecondaryContainer=Color(0xFF72102D))
            MaterialTheme(colorScheme=colors) {
                Surface(Modifier.fillMaxSize()){
                    Box(Modifier.safeDrawingPadding().imePadding()) { App() }
                }
            }
        }
    }
    override fun onDestroy(){ if(bound) unbindService(this); super.onDestroy() }

    @Composable private fun App(){
        val permission=if(Build.VERSION.SDK_INT>=33) "android.permission.READ_MEDIA_AUDIO" else "android.permission.READ_EXTERNAL_STORAGE"
        var granted by remember { mutableStateOf(checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED) }
        var denied by remember { mutableStateOf(false) }
        val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){granted=it;denied=!it}
        val prefs=remember { getSharedPreferences("library",0) }
        var update by remember { mutableStateOf<String?>(null) }
        var auto by remember { mutableStateOf(prefs.getBoolean("auto",true)) }
        var revision by remember { mutableIntStateOf(0) }
        val scope=rememberCoroutineScope()
        fun message(text:String)=Toast.makeText(this,text,Toast.LENGTH_SHORT).show()
        fun check(manual:Boolean){
            scope.launch {
                try {
                    update=checkRelease(applicationContext,manual)
                    if(manual && update==null) message("No newer stable release")
                } catch(e:Exception){ if(manual) message("Couldn’t check for updates") }
            }
        }
        LifecycleResumeEffect(auto) {
            granted=checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
            if(auto) check(false)
            if(granted) contentResolver.registerContentObserver(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,true,observer)
            onPauseOrDispose { contentResolver.unregisterContentObserver(observer) }
        }
        if(update!=null) AlertDialog(onDismissRequest={update=null},title={Text("Lunera $update is available")},
            text={Text("Review the stable release and download the APK on GitHub.")},
            confirmButton={TextButton(onClick={runCatching { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(RELEASES))) }.onFailure { message("No browser available") };update=null}){Text("Open release")}},
            dismissButton={TextButton(onClick={update=null}){Text("Later")}})
        if(!granted){
            Column(Modifier.fillMaxSize().padding(28.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.Center) {
                Image(painterResource(R.drawable.lunera_logo),null,Modifier.size(86.dp))
                Text("Lunera",style=MaterialTheme.typography.displayMedium)
                Text("Your music, offline",style=MaterialTheme.typography.headlineSmall)
                Text("Allow audio access to find music on this device. You choose which folders to include next.",Modifier.padding(vertical=24.dp))
                Button({ask.launch(permission)}){Text("Allow music access")}
                if(denied) TextButton({startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))}){Text("Open Android settings")}
            }
            return
        }
        var songs by remember { mutableStateOf<List<Song>?>(null) }
        var error by remember { mutableStateOf(false) }
        var selected by remember { mutableStateOf(prefs.getStringSet("selected",null)?.toSet()) }
        var hidden by remember { mutableStateOf(prefs.getStringSet("hidden",emptySet())!!.toSet()) }
        LaunchedEffect(revision,mediaChange){
            if(songs!=null) delay(450)
            try { songs=LocalFolderIndex.load(applicationContext); error=false }
            catch(e:Exception){ensureActive();error=true}
        }
        val lib by produceState<Library?>(null,songs,selected,hidden){
            val tracks=songs ?: return@produceState
            value=withContext(Dispatchers.Default){ Library(tracks,selected.orEmpty(),hidden) }
        }
        val data=lib
        val service=playback
        if(error) TextButton({revision++},Modifier.padding(24.dp)){Text("Can’t read music. Retry")}
        else if(data==null || service==null) Box(Modifier.fillMaxSize(),Alignment.Center){CircularProgressIndicator()}
        else {
            fun save(ids:Set<String>){
                selected=ids
                prefs.edit().putStringSet("selected",ids).apply()
                if(service.queue.any { it.folder !in ids }) service.dismiss()
            }
            if(selected==null) Picker(data.folders,data.folders.keys,"Choose music folders",{save(it)},null,{revision++})
            else Home(data,service,::save,{hidden=it;prefs.edit().putStringSet("hidden",it).apply()},
                {revision++;message("Refreshing music")},auto,{auto=it;prefs.edit().putBoolean("auto",it).apply()},{check(true)})
        }
    }
    private var mediaChange by mutableIntStateOf(0)
    private val observer=object:ContentObserver(Handler(Looper.getMainLooper())){
        override fun onChange(selfChange:Boolean){mediaChange++}
    }
}
