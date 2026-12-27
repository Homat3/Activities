package team.notefold

import io.mockk.*
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.Assert.*
import team.notefold.domain.*
import java.time.LocalDate
import java.time.Instant

fun example()=Activity("event-1",Fields("摄影课","2027-01-08","09:30","11:00","图书馆东厅","摄影社全体成员",true),
    "保密原文","source",1,1)
class RulesTest {
    private val e=ConversationEngine()
    private val local=LocalNotice(LocalDate.of(2026,12,27))
    private val a=example()
    private fun run(d:Draft):Draft {
        val x=e.prepare(d)
        return e.accept(x,local.parse(x.text,x.state.messages,x.updating),"本机解析")
    }
    private fun answer(d:Draft,s:String)=run(d.copy(state=d.state.copy(reply=s)))
    private fun patch(raw:String)=run(UpdateActivityUseCase()(a,raw))
    private fun source(raw:String)=run(CreateActivityUseCase()(raw))
    private fun invalid(body:()->Unit){assertThrows(Issue::class.java){body()}}

    @Test fun fullSource(){
        val x=source(LocalNotice.example(LocalDate.parse("2027-01-08")))
        assertEquals(Step.ReviewRequired,x.step);x.merged().validate()
        assertEquals(a.fields.copy(title="城市漫步摄影课"),x.merged())
    }
    @Test fun twoRoundQuestionAndRestore(){
        val q=source(LocalNotice.example(ask=true))
        assertEquals(Key.PLACE,q.state.messages.last().requested)
        val s=answer(q,"演讲厅 2F")
        assertEquals(Key.MINE,s.state.messages.last().requested)
        val complete=answer(s.recover(),"与我无关")
        assertEquals("演讲厅 2F",complete.candidate.place); assertEquals(false,complete.candidate.aboutMe)
        assertEquals(4,complete.state.messages.size)
    }
    @Test fun questionMustHaveAnAnswer(){
        val x=source("摄影活动")
        invalid{e.prepare(x)}
    }
    @Test fun sourceCannotSilentlyGuessRelevance(){
        val r=ModelReply(true,values=mapOf(Key.MINE to "true",Key.DAY to "2027-01-01",Key.PLACE to "馆内",Key.PEOPLE to "会员"))
        val d=e.accept(e.prepare(CreateActivityUseCase()("全体会员，2027-01-01 在馆内")),r,"云端")
        assertEquals(Step.AwaitingUserInput,d.step)
        assertEquals(Key.MINE,d.state.messages.single().requested)
    }
    @Test fun explicitPlaceAndUnchangedOthers(){
        val d=patch(LocalNotice.patchExample)
        assertEquals(a.fields.copy(place="美术馆西厅"),d.merged())
        assertEquals(listOf(Key.PLACE),d.selected)
        assertEquals("图书馆东厅",Changes.forDraft(d).single().before)
    }
    @Test fun dayKeepsTimes() {
        val d=patch("活动日期更改为 2027-02-03。")
        assertEquals(a.fields.copy(time="2027-02-03"),d.merged())
    }
    @Test fun twoClocksAndRetainedMention(){
        assertEquals(a.fields.copy(timeStart="14:00",timeEnd="16:00"),patch("活动时间改为 14:00–16:00。地点不变。").merged())
    }
    @Test fun patchAsksPlace(){
        val d=patch("因维修，活动地点有变化，另行通知。")
        assertEquals(Key.PLACE,d.state.messages.last().requested)
        assertEquals(a.fields.copy(place="西楼"),answer(d,"西楼").merged())
    }
    @Test fun formalCancellationOnly(){
        assertEquals(Status.CANCELLED,patch("本次活动取消。").merged().status)
        assertNotEquals(Status.CANCELLED,patch("活动不取消。").merged().status)
        assertNotEquals(Status.CANCELLED,patch("取消报名截止时间限制。").merged().status)
    }
    @Test fun clearEndTime(){
        val d=patch("清除结束时间。")
        assertEquals("",d.merged().timeEnd);assertEquals(a.fields.timeStart,d.merged().timeStart)
    }
    @Test fun unknownChangeRequestsDetails(){
        val x=patch("以最新版为准")
        assertEquals(Step.AwaitingUserInput,x.step)
        assertEquals("西厅",answer(x,"地点改到西厅").merged().place)
    }
    @Test fun evidenceSuppressesInventedFields(){
        val raw="活动地点改为西厅。时间不变。"
        val x=e.accept(e.prepare(UpdateActivityUseCase()(a,raw)),ModelReply(true,values=mapOf(
            Key.DAY to "2027-01-23", Key.PLACE to "西厅",Key.PEOPLE to "教师",Key.MINE to "false")),"模拟服务")
        assertEquals(listOf(Key.PLACE),x.selected)
        assertEquals(a.fields.copy(place="西厅"),x.merged())
    }
    @Test fun oldValueIsNotTheNewOne(){
        val d=patch("地点由东操场改为南楼。")
        assertEquals(emptyList<Key>(),d.selected)
        assertTrue(PatchGuard.concern(d,Key.PLACE)!!.contains("东操场"))
        assertEquals("南楼",d.copy(selected=listOf(Key.PLACE)).merged().place)
    }
    @Test fun userEditsAreAudited(){
        val d=patch(LocalNotice.patchExample).update(Key.PLACE,"北馆")
        assertEquals("人工核对",Changes.forDraft(d).single().evidence)
        assertEquals("北馆",d.merged().place)
        assertEquals(a.fields,d.copy(selected=emptyList()).merged())
    }
    @Test fun noEmptyUpdate(){
        invalid{SaveActivityUseCase.verifyDraft(patch("活动地点改为图书馆东厅"))}
    }
    @Test fun interruptionDoesNotRefabricatePrompt(){
        val d=e.prepare(CreateActivityUseCase()(LocalNotice.example()))
        val s=d.recover()
        assertEquals(Step.Failed,s.step);assertEquals(d.text,s.text)
        assertEquals(Step.ReviewRequired,run(s).step)
    }
    @Test fun dateTimeValidation(){
        listOf(a.fields.copy(time="2027-02-29"),a.fields.copy(timeStart="",timeEnd="11:00"),
            a.fields.copy(timeEnd="08:00"),a.fields.copy(place=" "),a.fields.copy(people=""),a.fields.copy(aboutMe=null),
            a.fields.copy(timeStart="",timeEnd="",reminderMinutes=10)).forEach { invalid(it::validate) }
    }
    @Test fun avoidsDeadlinesAndConflictingTimes(){
        val d=source("报名截止 2027-01-02 09:00。\n"+LocalNotice.example(LocalDate.parse("2027-01-09")))
        assertEquals("2027-01-09",d.candidate.time)
        val other=source(LocalNotice.example().replace("09:30–11:00","08:00 签到，09:00 开始，11:00 结束"))
        assertEquals(Key.START,other.state.messages.last().requested)
        assertEquals("09:20",answer(other,"09:20-10:50").candidate.timeStart)
    }
    @Test fun relativeDayAndInvalidDay(){
        val text=LocalNotice.example(LocalDate.parse("2027-01-08"))
        assertEquals("2026-12-28",source(text.replace("2027-01-08","明天")).candidate.time)
        assertEquals(Key.DAY,source(text.replace("2027-01-08","2027-02-29")).state.messages.last().requested)
    }
    @Test fun emptyLengthAndUnicode(){
        invalid{source("")};invalid{source("A".repeat(MAX_INPUT+1))}
        val d=source(LocalNotice.example().replace("图书馆东厅","E书房🎧 / 3F"))
        assertEquals("E书房🎧 / 3F",d.candidate.place)
    }
    @Test fun saveUseCaseDelegatesOnlyAfterConfirmation()=runTest {
        val repo=mockk<ActivityRepository>()
        val d=patch(LocalNotice.patchExample)
        coEvery { repo.commit(d) } returns a
        assertEquals(a,SaveActivityUseCase(repo)(d))
        assertTrue(runCatching { SaveActivityUseCase(repo)(d.copy(state=ConversationState())) }.isFailure)
        coVerify(exactly=1){repo.commit(any())}
    }
    @Test fun exactAndSimilarMatches() {
        val text="活动　通知"
        val known=a.copy(sourceHash=Duplicates.hash(text))
        assertEquals(100,Duplicates.find(a.fields,"活动 通知",listOf(known)).single().score)
        assertTrue(Duplicates.find(a.fields.copy(place="西厅"),"",listOf(a)).isNotEmpty())
        assertTrue(Duplicates.find(a.fields.copy(title="英语阅读"),"",listOf(a)).isEmpty())
    }
    @Test fun searchAndFilter(){
        val b=a.copy(id="b",fields=a.fields.copy(aboutMe=false,status=Status.CANCELLED))
        val find=SearchActivitiesUseCase()
        val items=listOf(b,a)
        assertEquals(listOf(a),find(items,"摄影 东厅",Scope.MINE))
        assertEquals(listOf(b),find(items,"",Scope.CANCELLED))
        assertTrue(find(items,"无此活动",Scope.ALL).isEmpty())
        assertEquals(listOf(a),find(items,"",Scope.FUTURE,Instant.parse("2026-01-01T00:00:00Z").toEpochMilli()))
    }
    @Test fun cleanUndoPreservesLaterIndependentFields(){
        val d=patch(LocalNotice.patchExample)
        val p=Patch("p",a.id,d.text,Changes.forDraft(d),1,2,"补文")
        val b=a.copy(fields=d.merged().copy(time="2027-02-01"),revision=3)
        val later=p.copy(id="p2",revision=3,changes=listOf(Change(Key.DAY,"2027-01-08","2027-02-01","补文")))
        assertEquals(a.fields.copy(time="2027-02-01"),Changes.rollback(b,p,listOf(later,p)).first)
    }
    @Test fun laterWriteToSameFieldBlocksOldUndoEvenWhenValueMatches(){
        val d=patch(LocalNotice.patchExample)
        val p=Patch("p",a.id,d.text,Changes.forDraft(d),1,2,"补文")
        val b=a.copy(fields=d.merged(),revision=4)
        val later=p.copy(id="p3",revision=4)
        invalid{Changes.rollback(b,p,listOf(p,later))}
        invalid{Changes.rollback(b,p,listOf(p,later.copy(reversesId=p.id)))}
    }
    @Test fun overlappingDraftConflict(){
        val d=patch(LocalNotice.patchExample)
        val b=a.copy(fields=a.fields.copy(place="新楼"),revision=2)
        assertEquals(listOf(Key.PLACE),Changes.conflicts(d,b))
        assertEquals("新楼",UpdateActivityUseCase().reload(d,b).base!!.fields.place)
    }
}
