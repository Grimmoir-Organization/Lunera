package org.grimmoir.lunera

import android.content.SharedPreferences
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import org.json.JSONArray

fun readLists(prefs:SharedPreferences):Map<String,List<String>> {
    val obj=JSONObject(prefs.getString("lists","{}")!!)
    return obj.keys().asSequence().associateWith { name ->
        val ids=obj.getJSONArray(name)
        List(ids.length()){ids.getString(it)}
    }
}
fun writeLists(prefs:SharedPreferences,lists:Map<String,List<String>>){
    val json=JSONObject()
    lists.forEach{(name,ids)->json.put(name,JSONArray(ids))}
    prefs.edit().putString("lists",json.toString()).apply()
}
@Composable fun PlaylistDialog(song:Song,lists:Map<String,List<String>>,close:()->Unit,save:(String)->Unit){
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest=close,title={Text("Add to playlist")},text={
        Column {
            OutlinedTextField(name,{name=it.take(60)},label={Text("New playlist name")},singleLine=true)
            LazyColumn(Modifier.heightIn(max=230.dp)){
                items(lists.keys.sorted()){key->
                    val contains=song.id in lists[key].orEmpty()
                    TextButton({save(key)},enabled=!contains){Text(if(contains)"$key · Added" else key)}
                }
            }
        }
    },confirmButton={TextButton({save(name.trim())},enabled=name.isNotBlank() && name.trim() !in lists){Text("Create")}},
      dismissButton={TextButton(close){Text("Cancel")}})
}
