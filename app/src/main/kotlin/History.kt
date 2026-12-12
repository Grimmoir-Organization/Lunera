package org.grimmoir.lunera

import android.content.Context
import android.database.sqlite.*
import java.time.*
import com.convx.music.history.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow

class History(context:Context):SQLiteOpenHelper(context,"plays.db",null,1) {
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE plays (id INTEGER PRIMARY KEY, uri TEXT, at INTEGER)")
    }
    override fun onUpgrade(db:SQLiteDatabase,old:Int,new:Int) {}
    private val scope = CoroutineScope(SupervisorJob()+Dispatchers.IO.limitedParallelism(1))
    val events = MutableStateFlow<List<HistoryGroup<Long>>>(emptyList())
    private fun LocalDate.day() = HistoryDate(year,monthValue,dayOfMonth)
    fun refresh(id:String?=null) {
        val now=System.currentTimeMillis()
        scope.launch {
            if(id!=null) writableDatabase.execSQL("INSERT INTO plays(uri,at) VALUES(?,?)",arrayOf<Any>(id,now))
            val zone=ZoneId.systemDefault()
            val rows=buildList {
                readableDatabase.rawQuery("SELECT id,uri,at FROM plays ORDER BY id DESC", null).use { c ->
                    while(c.moveToNext()) {
                        val time=c.getLong(2)
                        add(HistoryRecord(c.getLong(0),c.getString(1),Instant.ofEpochMilli(time).atZone(zone).toLocalDate().day(),time))
                    }
                }
            }
            events.value=groupHistoryRecords(rows,LocalDate.now(zone).day())
        }
    }
    companion object {
        @Volatile private var instance:History?=null
        fun get(c:Context)=instance ?: synchronized(this) {
            instance ?: History(c.applicationContext).also { instance=it; it.refresh() }
        }
    }
}
