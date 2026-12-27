package team.notefold

import android.graphics.Bitmap
import androidx.room.Room
import android.graphics.BitmapFactory
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.ZoneId
import java.time.LocalDate
import kotlin.math.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import team.notefold.data.*
import team.notefold.domain.*

@RunWith(AndroidJUnit4::class)
class PerformanceTest {
    private val ins=InstrumentationRegistry.getInstrumentation()
    private val ctx=ins.targetContext
    private fun asset(n:String)=ins.context.assets.open(n).use { BitmapFactory.decodeStream(it) }
    @Test fun repeatedLocalOperations()=runBlocking {
        val output=StringBuilder("task\titeration\telapsed_us\n")
        suspend fun sample(name:String,rounds:Int,warm:Int=5,block:suspend()->Unit){
            repeat(warm){block()}
            repeat(rounds){i->
                val start=SystemClock.elapsedRealtimeNanos()
                block()
                val us=(SystemClock.elapsedRealtimeNanos()-start)/1000
                output.appendLine("$name\t${i+1}\t$us")
            }
        }
        val anchor=LocalDate.of(2027,1,8)
        val source=LocalNotice.example(anchor)
        val local=LocalNotice(anchor)
        val engine=ConversationEngine()
        fun build():Draft {
            val x=engine.prepare(CreateActivityUseCase()(source))
            return engine.accept(x,local.parse(source,emptyList(),false),"本机解析")
        }
        val draft=build()
        val item=Activity("one",draft.candidate,source,Duplicates.hash(source),1,1)
        sample("source",80) {
            check(build().candidate.place=="图书馆东厅")
        }
        sample("patch",80) {
            val x=engine.prepare(UpdateActivityUseCase()(item,LocalNotice.patchExample))
            val d=engine.accept(x,local.parse(x.text,emptyList(),true),"本机解析")
            check(Changes.forDraft(d).single().key==Key.PLACE)
        }
        val set=(1..1000).map { n->
            item.copy(id=n.toString(),fields=item.fields.copy(title="摄影课程 $n",time=anchor.plusDays(n%365L).toString(),
                place=if(n%4==0)"图书馆东厅" else "南馆"),sourceText="摄影课程 $n")
        }
        val find=SearchActivitiesUseCase()
        val reference=ReferenceSearch()
        val expected=reference(set,"摄影 东厅",Scope.MINE,1798761600000L)
        check(expected==find(set,"摄影 东厅",Scope.MINE,1798761600000L))
        fun timedSearch(old:Boolean,i:Int){
            val started=SystemClock.elapsedRealtimeNanos()
            val found=if(old)reference(set,"摄影 东厅",Scope.MINE,1798761600000L)
                else find(set,"摄影 东厅",Scope.MINE,1798761600000L)
            val micros=(SystemClock.elapsedRealtimeNanos()-started)/1000
            check(found==expected)
            val kind=if(old)"search1000Before" else "search1000"
            if(i>=0)output.appendLine("$kind\t${i+1}\t$micros")
        }
        for(i in -5 until 60){
            // Alternate order on successive pairs, so neither version always goes second.
            timedSearch(i%2==0,i)
            timedSearch(i%2!=0,i)
        }
        val id="bench-local-"+newId()+".db"
        val db=Room.databaseBuilder(ctx,NoteDatabase::class.java,id).build()
        try {
            val repo=RoomStore(db)
            sample("roomCommit",50) {
                val saved=repo.commit(draft.copy(id=newId()))
                check(saved.fields==item.fields)
            }
            check(db.activities().all().size==55)
        }finally{
            db.close()
            ctx.deleteDatabase(id)
        }
        val bitmap=asset("notice.png")
        sample("dualOcr",20,1) {
            val reading=Imports.compare(bitmap)
            check(reading.first.contains("图书馆") && reading.alternate.contains("图书馆"))
        }
        bitmap.recycle()
        File(ctx.filesDir,"bench.tsv").writeText(output.toString())
    }

    @Test fun compareResolutions()=runBlocking {
        val csv=StringBuilder("image\tscale\telapsed_us\ttranscription\n")
        for(name in listOf("notice.png","change.png")){
            val image=asset(name)
            for(ratio in listOf(1.0,0.65,0.8,1.2,1.45,0.5)) {
                val scaled=Bitmap.createScaledBitmap(image,(image.width*ratio).toInt(),(image.height*ratio).toInt(),true)
                val start=SystemClock.elapsedRealtimeNanos()
                val read=Imports.recognize(scaled)
                val us=(SystemClock.elapsedRealtimeNanos()-start)/1000
                csv.append("$name\t$ratio\t$us\t"+read.replace("\n"," | ")+"\n")
                assertTrue(read.contains("地点"))
                if(image!==scaled)scaled.recycle()
            }
            image.recycle()
        }
        File(ctx.filesDir,"ocr-scales.tsv").writeText(csv.toString())
    }
}

// Retain the initial comparator for reproducible on-device measurements only.
private class ReferenceSearch {
    operator fun invoke(items:List<Activity>,query:String,filter:Scope,now:Long=System.currentTimeMillis()):List<Activity> {
        val q=query.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        val zone=ZoneId.systemDefault()
        val today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val time=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalTime().toString().take(5)
        fun current(f:Fields) = f.status!=Status.CANCELLED &&
            (f.time>today || (f.time==today && (f.timeStart.isEmpty() || f.timeStart>=time)))
        return items.asSequence().filter { a->
            val f=a.fields
            val inGroup=when(filter){
                Scope.ALL -> true
                Scope.MINE -> f.aboutMe==true
                Scope.FUTURE -> current(f)
                Scope.PENDING -> f.status==Status.TENTATIVE
                Scope.CANCELLED -> f.status==Status.CANCELLED
            }
            inGroup && (q.isEmpty() || q.all { term->
                listOf(f.title,f.place,f.time,f.people,a.sourceText).any { it.contains(term,true) }
            })
        }.sortedWith(compareBy<Activity> { !current(it.fields) }.thenBy {
            val f=it.fields
            val sortable=(f.time+f.timeStart.ifBlank { "00:00" }).filter(Char::isDigit).toLongOrNull() ?: 0L
            if(current(f))sortable else -sortable
        }.thenBy { it.id }).toList()
    }
}
