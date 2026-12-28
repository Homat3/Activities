package team.notefold

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.AndroidJUnitRunner
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import team.notefold.data.*
import team.notefold.domain.*
import team.notefold.reminders.Alarms
import java.time.*

class NoteTestRunner:AndroidJUnitRunner() {
    override fun newApplication(cl:ClassLoader?,className:String?,context:Context?):Application =
        super.newApplication(cl,IsolatedApp::class.java.name,context)
}

/** This runner has no path to the regular event database, user key alias or live AI provider. */
class IsolatedApp:NoteApp() {
    override val sessionName="nf-tests-session"
    override val db by lazy { Room.inMemoryDatabaseBuilder(this,NoteDatabase::class.java).build() }
    override val settings by lazy { Settings(this,"nf-test-prefs") }
    val calls=AtomicInteger(0)
    var fakeDelay=0L
    var rejectFirst=false
    var forcedPatch:ModelReply?=null
    var updateResult:ReleaseUpdate?=null
    var updateError:String?=null
    override val updates:UpdateChecker=object:UpdateChecker {
        override suspend fun check(currentVersion:String):ReleaseUpdate? {
            updateError?.let { throw Issue(it) }
            return updateResult
        }
    }
    override val ai by lazy {
        AIRepository({ _,date -> object:AIClient {
            override suspend fun processSourceText(sourceText:String,conversation:List<AIMessage>):ModelReply{
                val n=calls.incrementAndGet()
                delay(fakeDelay)
                if(rejectFirst && n==1)throw Issue("请求超时，草稿已保留。可重试或延长超时时间",true)
                return LocalNotice(LocalDate.parse(date)).processSourceText(sourceText,conversation)
            }
            override suspend fun processSupplementText(activity:Activity,supplementText:String,conversation:List<AIMessage>):ModelReply=
                forcedPatch ?: LocalNotice().processSupplementText(activity,supplementText,conversation)
        } })
    }
}

@RunWith(AndroidJUnit4::class)
class StorageTest {
    private val instrument=InstrumentationRegistry.getInstrumentation()
    private val ctx=instrument.targetContext
    @get:Rule val helper=MigrationTestHelper(instrument,NoteDatabase::class.java)
    private val temp="notefold-verification.db"
    private fun db()=Room.databaseBuilder(ctx,NoteDatabase::class.java,temp)
        .addMigrations(NoteDatabase.MIGRATION_1_2,NoteDatabase.MIGRATION_2_3).build()
    private fun seed():Draft {
        val x=ConversationEngine().prepare(CreateActivityUseCase()(LocalNotice.example()))
        return ConversationEngine().accept(x,LocalNotice().parse(x.text,emptyList(),false),"本机解析")
    }
    private fun patch(a:Activity,t:String):Draft {
        val d=ConversationEngine().prepare(UpdateActivityUseCase()(a,t))
        return ConversationEngine().accept(d,LocalNotice().parse(t,emptyList(),true),"本机解析")
    }
    @Before fun before(){ctx.deleteDatabase(temp)}
    @After fun after(){ctx.deleteDatabase(temp)}

    @Test fun migrateV1WithoutLosingSourceOrDraft() {
        helper.createDatabase(temp,1).apply {
            execSQL("""INSERT INTO activities (id,title,time,time_start,time_end,place,people,about_me,
                source_text,source_hash,status,created_at,updated_at) VALUES
                ('old','旧通知','2027-01-03','09:00','10:00','东厅','社员',1,'现场通知','x','SCHEDULED',1,2)""")
            execSQL("INSERT INTO drafts VALUES ('old-draft',null,'kept',3)")
            close()
        }
        helper.runMigrationsAndValidate(temp,2,true,NoteDatabase.MIGRATION_1_2).apply {
            query("SELECT source_text,revision,reminder_minutes,origin FROM activities").use {
                assertTrue(it.moveToFirst());assertEquals("现场通知",it.getString(0));assertEquals(1,it.getInt(1))
                assertEquals(-1,it.getInt(2));assertEquals("手动",it.getString(3))
            }
            query("SELECT content FROM drafts").use {assertTrue(it.moveToFirst());assertEquals("kept",it.getString(0))}
            close()
        }
    }
    @Test fun migrateV2StartsGuidesWithoutLosingData() {
        helper.createDatabase(temp,2).apply {
            execSQL("""INSERT INTO activities (id,title,time,time_start,time_end,place,people,about_me,
                source_text,source_hash,status,created_at,updated_at) VALUES
                ('old','旧通知','2027-01-03','09:00','10:00','东厅','社员',1,'现场通知','x','SCHEDULED',1,2)""")
            close()
        }
        helper.runMigrationsAndValidate(temp,3,true,NoteDatabase.MIGRATION_2_3).apply {
            query("SELECT source_text FROM activities").use {assertTrue(it.moveToFirst());assertEquals("现场通知",it.getString(0))}
            query("SELECT count(*) FROM guide_state").use {assertTrue(it.moveToFirst());assertEquals(0,it.getInt(0))}
            close()
        }
        val db=db()
        assertEquals(GuideState(),runBlocking {RoomStore(db).guideNow()})
        db.close()
    }
    @Test fun guidesCompleteOnlyAfterSuccessfulOperations()=runBlocking {
        val db=db()
        val store=RoomStore(db)
        val source=seed()
        assertTrue(runCatching {store.commit(source.copy(state=ConversationState()))}.isFailure)
        assertFalse(store.guideNow().baseDone)
        val saved=store.commit(source)
        assertEquals(saved.id,store.guideNow().pendingActivityId)
        assertTrue(store.guideNow().baseDone)
        assertTrue(runCatching {store.commit(UpdateActivityUseCase()(saved,manual=true))}.isFailure)
        assertFalse(store.guideNow().supplementDone)
        assertFalse(store.guideNow().questionDone)
        store.commit(patch(saved,LocalNotice.patchExample))
        assertTrue(store.guideNow().supplementDone)
        store.recordAnswered(source)
        assertTrue(store.guideNow().questionDone)
        store.dismissActivityGuide(saved.id)
        assertNull(store.guideNow().pendingActivityId)
        db.close()
        val reopened=db()
        assertTrue(RoomStore(reopened).guideNow().questionDone)
        assertNull(RoomStore(reopened).guideNow().pendingActivityId)
        reopened.close()
    }
    @Test fun persistedPatchAndUndoSurviveReopening()=runBlocking {
        var db=db()
        var store=RoomStore(db)
        val d=seed(); store.record(d)
        val a=store.commit(d)
        assertTrue(store.drafts.first().isEmpty())
        val b=store.commit(patch(a,LocalNotice.patchExample))
        val c=store.commit(patch(b,"活动时间改为 14:00–16:00。地点不变。"))
        db.close(); db=db();store=RoomStore(db)
        val h=store.history(c.id).first()
        assertEquals(2,h.size)
        assertEquals(Key.PLACE,h.last().changes.single().key)
        assertEquals("图书馆东厅",h.last().changes.single().before)
        assertEquals("美术馆西厅",h.last().changes.single().after)
        val restored=store.revert(c.id,h.last().id,c.revision)
        assertEquals("14:00",restored.fields.timeStart)
        assertEquals("图书馆东厅",restored.fields.place)
        assertEquals(d.text,restored.sourceText)
        assertEquals(3,store.history(c.id).first().size)
        assertTrue(runCatching {store.revert(c.id,h.last().id,restored.revision)}.isFailure)
        db.close()
    }
    @Test fun reopenedInterruptionKeepsAnswers()=runBlocking {
        val db=db()
        val engine=ConversationEngine()
        val p=engine.prepare(CreateActivityUseCase()(LocalNotice.example(ask=true)))
        val q=engine.accept(p,LocalNotice().parse(p.text,emptyList(),false),"本机解析")
        val r=engine.prepare(q.copy(state=q.state.copy(reply="阶梯教室")))
        RoomStore(db).record(r);db.close()
        val fresh=db()
        val restored=RoomStore(fresh).drafts.first().single()
        assertEquals(Step.Failed,restored.step)
        assertEquals("阶梯教室",restored.state.messages.last().content)
        assertEquals(Key.PLACE,restored.state.messages.last().requested)
        fresh.close()
    }
    @Test fun reviewPreservesNullablePatchAndReply()=runBlocking{
        val db=db()
        val store=RoomStore(db)
        val a=store.commit(seed())
        val review=patch(a,"清除结束时间。")
        store.record(review)
        val d=store.drafts.first().single()
        assertTrue(d.inferred.containsKey(Key.END));assertNull(d.inferred[Key.END])
        assertEquals("",store.commit(d).fields.timeEnd)
        db.close()
    }
    @Test fun conflictPreventsSecondWriter()=runBlocking {
        val db=db()
        val store=RoomStore(db)
        val a=store.commit(seed())
        val first=patch(a,LocalNotice.patchExample)
        val competing=patch(a,"活动地点改到北门。")
        val results=awaitAll(async(Dispatchers.IO){runCatching{store.commit(first)}},
            async(Dispatchers.IO){runCatching{store.commit(competing)}})
        assertEquals(1,results.count { it.isSuccess })
        assertEquals(1,store.history(a.id).first().size)
        assertEquals(2,store.get(a.id)?.revision)
        db.close()
    }
    @Test fun deleteCascadesOnlyInSelectedActivity()=runBlocking {
        val db=db();val store=RoomStore(db)
        val a=store.commit(seed());val b=store.commit(seed())
        val edited=store.commit(patch(a,LocalNotice.patchExample))
        store.record(UpdateActivityUseCase()(edited,"未处理补文"))
        store.record(UpdateActivityUseCase()(b,"另一份补文"))
        store.remove(a.id,edited.revision)
        assertEquals(b,store.activities.first().single())
        assertEquals(b.id,store.drafts.first().single().base!!.id)
        assertTrue(store.history(a.id).first().isEmpty())
        db.close()
    }
    @Test fun keystoreRoundtripAndOriginIsolation(){
        val settings=Settings(ctx,"nf-key-test")
        val c=ClientConfig()
        val value=UUID.randomUUID().toString()
        settings.save(c,value,false)
        assertTrue(settings.token(c.endpoint)==value)
        val prefs=ctx.getSharedPreferences("nf-key-test",0)
        assertTrue(prefs.all.values.none { it.toString().contains(value) })
        val other="https://api.example.invalid/v1"
        assertNull(settings.token(other))
        settings.save(c.copy(endpoint=other),"",false)
        assertFalse(settings.hasToken())
        settings.save(c,"",true)
        assertNull(settings.token(c.endpoint))
    }
    @Test fun cloudConfirmationPreferenceIsScopedToCurrentEndpoint(){
        val name="nf-confirmation-test"
        val prefs=ctx.getSharedPreferences(name,0)
        assertTrue(prefs.edit().clear().commit())
        val settings=Settings(ctx,name)
        val config=ClientConfig()
        try {
            assertFalse(settings.skipCloudConfirmation())
            settings.setSkipCloudConfirmation(true)
            assertTrue(Settings(ctx,name).skipCloudConfirmation())
            settings.save(config.copy(model="different-model"),"",false)
            assertTrue(settings.skipCloudConfirmation())
            settings.save(config.copy(endpoint="https://api.example.invalid/v1"),"",false)
            assertFalse(settings.skipCloudConfirmation())
            settings.save(config,"",false)
            assertFalse(settings.skipCloudConfirmation())
        } finally {
            assertTrue(prefs.edit().clear().commit())
        }
    }
    @androidx.test.filters.SdkSuppress(minSdkVersion=29)
    @Test fun legacyEncodingAndBinaryAndOversizedInput()=runBlocking {
        val values=android.content.ContentValues().apply {
            put(android.provider.MediaStore.Downloads.DISPLAY_NAME,"bounds-"+newId()+".txt")
            put(android.provider.MediaStore.Downloads.MIME_TYPE,"text/plain")
        }
        val uri=ctx.contentResolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values)!!
        try {
            suspend fun text(bytes:ByteArray):String {
                ctx.contentResolver.openOutputStream(uri,"wt")!!.use { it.write(bytes) }
                return Imports.text(ctx,uri)
            }
            val t="活动地点：大学城报告厅"
            assertEquals(t,text(t.toByteArray(java.nio.charset.Charset.forName("GB18030"))))
            assertEquals(t,text(("\uFEFF"+t).toByteArray()))
            for(raw in listOf(ByteArray(82),ByteArray(54000){65},ByteArray(12001){65},byteArrayOf())){
                val e=runCatching { text(raw) }.exceptionOrNull()
                assertTrue(e is Issue)
            }
        }finally{ctx.contentResolver.delete(uri,null,null)}
    }

    @Test fun reminderFollowsStatusAndNewTime(){
        val f=seed().candidate.copy(time="2027-01-08",reminderMinutes=30)
        val zone=ZoneId.of("Asia/Shanghai")
        assertEquals(Instant.parse("2027-01-08T01:00:00Z").toEpochMilli(),Alarms.trigger(f,zone))
        assertNull(Alarms.trigger(f.copy(status=Status.CANCELLED),zone))
        assertNull(Alarms.trigger(f.copy(status=Status.TENTATIVE),zone))
        assertEquals(Instant.parse("2027-01-08T05:30:00Z").toEpochMilli(),Alarms.trigger(f.copy(timeStart="14:00"),zone))
    }
}
