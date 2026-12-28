package team.notefold.reminders

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.LocalDateTime
import java.time.ZoneId
import kotlinx.coroutines.*
import team.notefold.MainActivity
import team.notefold.NoteApp
import team.notefold.R
import team.notefold.domain.Activity
import team.notefold.domain.Fields
import team.notefold.domain.Status

object Alarms {
    const val CHANNEL="event_reminders"
    const val OPEN_EVENT="note_id"

    fun prepare(ctx:Context) {
        val manager=ctx.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,ctx.getString(R.string.reminders),
            NotificationManager.IMPORTANCE_DEFAULT).apply { description="按活动最新时间提醒，修改或撤销后重新计算" })
    }
    fun appEnabled(ctx:Context)=(ctx.applicationContext as NoteApp).settings.remindersEnabled()
    fun systemEnabled(ctx:Context):Boolean {
        if(Build.VERSION.SDK_INT>=33 && ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return false
        val service=ctx.getSystemService(NotificationManager::class.java)
        return service.areNotificationsEnabled() && service.getNotificationChannel(CHANNEL)?.importance!=NotificationManager.IMPORTANCE_NONE
    }
    fun enabled(ctx:Context)=appEnabled(ctx) && systemEnabled(ctx)
    fun trigger(f:Fields,zone:ZoneId=ZoneId.systemDefault()):Long? {
        if(f.status!=Status.SCHEDULED || f.reminderMinutes<0 || f.timeStart.isBlank())return null
        return runCatching {
            LocalDateTime.parse(f.time+"T"+f.timeStart).atZone(zone).minusMinutes(f.reminderMinutes.toLong())
                .toInstant().toEpochMilli()
        }.getOrNull()
    }
    private fun alarm(ctx:Context,id:String,whenMs:Long=0):PendingIntent {
        val intent=Intent(ctx,ReminderReceiver::class.java).setData(Uri.parse("notefold://reminder/$id"))
            .putExtra("due",whenMs)
        return PendingIntent.getBroadcast(ctx,0,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
    fun cancel(ctx:Context,id:String){
        ctx.getSystemService(AlarmManager::class.java).cancel(alarm(ctx,id))
        ctx.getSystemService(NotificationManager::class.java).cancel(id,1)
    }
    fun schedule(ctx:Context,event:Activity) {
        val mgr=ctx.getSystemService(AlarmManager::class.java)
        val at=trigger(event.fields)
        mgr.cancel(alarm(ctx,event.id))
        if(at!=null && at>System.currentTimeMillis() && enabled(ctx)) {
            mgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,at,alarm(ctx,event.id,at))
        }
    }
    suspend fun reschedule(app:NoteApp) {
        app.db.activities().all().forEach { row->
            val event=app.store.get(row.id)
            if(event!=null) {
                if(!app.settings.remindersEnabled())cancel(app,event.id)
                else schedule(app,event)
            }
        }
    }
    fun post(ctx:Context,event:Activity) {
        if(!enabled(ctx))return
        val f=event.fields
        val open=Intent(ctx,MainActivity::class.java).setData(Uri.parse("notefold://item/${event.id}"))
            .putExtra(OPEN_EVENT,event.id).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi=PendingIntent.getActivity(ctx,0,open,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n=NotificationCompat.Builder(ctx,CHANNEL).setSmallIcon(R.drawable.ic_alert)
            .setContentTitle(f.title).setContentText("${f.timeStart}  ${f.place}")
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(pi).setAutoCancel(true).build()
        ctx.getSystemService(NotificationManager::class.java).notify(event.id,1,n)
    }
}

class ReminderReceiver:BroadcastReceiver() {
    override fun onReceive(ctx:Context,intent:Intent) {
        val id=intent.data?.lastPathSegment ?: return
        val due=intent.getLongExtra("due",-1L)
        val app=ctx.applicationContext as NoteApp
        val token=goAsync()
        app.worker.launch {
            try {
                val event=app.store.get(id)
                // Ignore a late alarm that has already been superseded, deleted or cancelled.
                if(event!=null && Alarms.trigger(event.fields)==due && System.currentTimeMillis()>=due)
                    Alarms.post(app,event)
            } finally { token.finish() }
        }
    }
}

class ReplanReceiver:BroadcastReceiver() {
    override fun onReceive(ctx:Context,intent:Intent) {
        if(intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_TIMEZONE_CHANGED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_MY_PACKAGE_REPLACED))return
        val app=ctx.applicationContext as NoteApp
        val token=goAsync()
        app.worker.launch {
            try { Alarms.reschedule(app) } finally { token.finish() }
        }
    }
}
