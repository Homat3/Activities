package team.notefold

import android.app.Application
import kotlinx.coroutines.*
import team.notefold.data.*
import team.notefold.reminders.Alarms

open class NoteApp:Application() {
    open val sessionName="session"
    open val db by lazy { NoteDatabase.open(this) }
    val store by lazy { RoomStore(db) }
    open val settings by lazy { Settings(this) }
    open val ai by lazy { AIRepository({ c,day->RemoteAIClient(c,{settings.token(c.endpoint)},day) }) }
    open val updates:UpdateChecker by lazy { ReleaseUpdates() }
    val worker=CoroutineScope(SupervisorJob()+Dispatchers.IO+CoroutineExceptionHandler { _,_-> Unit })
    override fun onCreate() {
        super.onCreate()
        Alarms.prepare(this)
        worker.launch { Alarms.reschedule(this@NoteApp) }
    }
}
