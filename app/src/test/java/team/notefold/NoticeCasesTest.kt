package team.notefold

import org.junit.Test
import org.junit.Assert.*
import team.notefold.domain.*

class NoticeCasesTest {
    private fun update(text:String,base:Activity=example()):Draft {
        val engine=ConversationEngine()
        val d=engine.prepare(UpdateActivityUseCase()(base,text))
        return engine.accept(d,LocalNotice().parse(text, emptyList(),true),"本机解析")
    }
    @Test fun venueCorrectionRestatesOriginalDate(){
        // Public venue correction adapted for a test. The old time identifies the event.
        val event=example().copy(fields=example().fields.copy(time="2021-12-02",timeStart="19:00",timeEnd=""))
        val text="原定于12月2日（本周四）19:00举办的开幕式，因故地点更改为：大学城校区大讲堂二楼圆弧报告厅。请组织相关人员参会，其他事项不变。"
        val d=update(text,event)
        assertEquals(listOf(Key.PLACE),d.selected)
        assertEquals(event.fields.copy(place="大学城校区大讲堂二楼圆弧报告厅"),d.merged())
    }
    @Test fun rescheduledTrainingWithExplicitLabels(){
        // Dates and venue normalized by the fixture author, not by the app.
        val event=example().copy(fields=example().fields.copy(time="2025-11-20",timeStart="",timeEnd="",place="逸夫科学馆二楼报告厅"))
        val text="活动日期：2025-11-21。\n活动时间：14:30–17:00。\n活动地点：清清文理楼108报告厅。"
        assertEquals(event.fields.copy(time="2025-11-21",timeStart="14:30",timeEnd="17:00",place="清清文理楼108报告厅"),update(text,event).merged())
    }
    @Test fun dateOnlyKeepsTheLectureDetails(){
        val event=example().copy(fields=example().fields.copy(time="2021-11-25",timeStart="18:30",timeEnd="",place="C308"))
        val d=update("活动日期由2021年11月25日调整到2021年12月16日。其他安排不变。",event)
        assertEquals(event.fields.copy(time="2021-12-16"),d.merged())
    }
    @Test fun withNoYearAskForOne(){
        val d=update("活动日期改为1月10日。")
        assertEquals(Key.DAY,d.state.messages.last().requested)
    }
    @Test fun dateHyphensCannotCreateATimeRange(){
        val d=update("2027-01-08，志愿者 08:00 到场，读者 09:00 到场。")
        assertEquals(Key.START,d.state.messages.last().requested)
    }
    @Test fun aQuotedInstructionDoesNotProveAttendance(){
        val text=LocalNotice.example().replace("我已报名。","报名后请回复“我已报名”。")
        val r=LocalNotice().parse(text,emptyList(),false)
        assertEquals(Key.MINE,r.requested)
        assertNull(Anchors.quote(Key.MINE,"true",listOf(text)))
        assertNull(LocalNotice.mine("我已报名，我不参加"))
    }
    @Test fun preserveCaseFoldingWhenFilteringChineseAndLatin(){
        val a=example()
        val b=a.copy(fields=a.fields.copy(place="B座 LED 厅"))
        assertEquals(listOf(b),SearchActivitiesUseCase()(listOf(a,b),"摄影 led",Scope.MINE))
    }
    @Test fun changedVenueAfterColon(){
        assertEquals("东区小剧场",update("活动地点调整到： 东区小剧场。").merged().place)
    }
    @Test fun compareAndChooseOneReading(){
        val c=ReadingCheck("A\n我已根名。\nB","A\n我已报名。\nC")
        val ds=c.differences()
        assertEquals(2,ds.size)
        val chosen=c.select(c.first,ds.first(),true)
        assertEquals("A\n我已报名。\nB",chosen)
        assertEquals(c.first,c.select(chosen,ds.first(),false))
        assertThrows(Issue::class.java){c.select("A\n手工输入\nB",ds.first(),true)}
    }
    @Test fun doNotInferLineCorrespondence(){
        val c=ReadingCheck("A\nB","ABC")
        assertEquals(-1,c.differences().single().index)
        assertEquals("ABC",c.select(c.first,c.differences().single(),true))
        assertTrue(ReadingCheck("A","A").differences().isEmpty())
    }
}
