package team.notefold

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import team.notefold.domain.*
import team.notefold.domain.Key.*

/**
 * Controlled fault injection, not a benchmark of any remote provider.
 * For every row the three policies see the SAME type-checked candidate.
 * Ground truth is the desired delta, relative to example() in RulesTest.
 */
class FieldExperimentTest {
    private data class Scene(val id:String,val text:String,val proposed:Map<Key,String?>,
                             val desired:Map<Key,String?> = proposed)
    private val cases=listOf(
        Scene("01","活动地点由图书馆东厅改为美术馆西厅。",mapOf(PLACE to "美术馆西厅")),
        Scene("02","活动时间改至 10:00–11:30。",mapOf(START to "10:00",END to "11:30")),
        Scene("03","日期改为 2027-01-16。",mapOf(DAY to "2027-01-16")),
        Scene("04","取消结束时间。",mapOf(END to null)),
        Scene("05","本次活动取消。",mapOf(STATUS to "CANCELLED")),
        Scene("06","与我无关。",mapOf(MINE to "false")),
        Scene("07","活动主题改为风光摄影，参与对象改为新成员。",mapOf(TITLE to "风光摄影",PEOPLE to "新成员")),
        Scene("08","活动地点仍为图书馆东厅。",mapOf(PLACE to "图书馆东厅"),emptyMap()),
        Scene("09","地点改为北楼。",mapOf(PLACE to "北楼",DAY to "2027-01-09",MINE to "false"),mapOf(PLACE to "北楼")),
        Scene("10","参与对象改为社长。",mapOf(PEOPLE to "社长",PLACE to "中庭"),mapOf(PEOPLE to "社长")),
        Scene("11","本次活动不取消。",mapOf(STATUS to "CANCELLED"),emptyMap()),
        Scene("12","活动日期改为 2027-01-12。",mapOf(DAY to "2027-01-12",END to null),mapOf(DAY to "2027-01-12")),
        Scene("13","活动地点由西楼改为新楼。",mapOf(PLACE to "新楼"),emptyMap()),
        Scene("14","原日期由 2027-01-15 改为 2027-01-16。",mapOf(DAY to "2027-01-16"),emptyMap()),
        Scene("15","开始时间由 08:30 调整至 10:15。",mapOf(START to "10:15"),emptyMap()),
        Scene("16","地点由南馆改到北楼。",mapOf(PLACE to "南馆"),emptyMap()),
        Scene("17","签到 09:00，时间和地点不变。",mapOf(START to "09:00"),emptyMap()),
        Scene("18","报名截止 2027-01-05。活动地点改为西厅。",mapOf(DAY to "2027-01-05",PLACE to "西厅"),mapOf(PLACE to "西厅")),
        Scene("19","地点改为阶梯教室，活动时间改为 09:40–11:30。",mapOf(PLACE to "阶梯教室"),
            mapOf(PLACE to "阶梯教室",START to "09:40",END to "11:30")),
        Scene("20","参与对象改为全体师生，场地另行通知。",mapOf(PEOPLE to "师生"),mapOf(PEOPLE to "全体师生"))
    )
    @Test fun aReaderCanAdoptIndividualOmissions() {
        val e=ConversationEngine()
        for(c in cases.takeLast(2)) {
            val base=example()
            var d=e.accept(e.prepare(UpdateActivityUseCase()(base,c.text)),ModelReply(true,values=c.proposed),"固定候选")
            val missing=SupplementReview.unresolved(d)
            assertTrue(missing.isNotEmpty())
            assertTrue(missing.none { it.key in d.selected })
            for(row in missing)d=d.update(row.key,row.value)
            assertEquals(emptyList<Alternative>(),SupplementReview.unresolved(d))
            assertEquals(base.fields.applyPatch(c.desired),d.merged())
        }
    }
    @Test fun compareCandidatePolicies(){
        val base=example()
        val engine=ConversationEngine()
        val result=StringBuilder("id\tpolicy\ttext\tproposed\tdesired\tselected\textra_fields\tmissing_fields\texact\tattention\n")
        fun Map<Key,String?>.describe()=entries.joinToString(" / ") { it.key.wire+"="+(it.value?:"null") }.ifBlank { "-" }
        val extras=mutableMapOf<String,Int>()
        val exact=mutableMapOf<String,Int>()
        for(c in cases) {
            val d=engine.accept(engine.prepare(UpdateActivityUseCase()(base,c.text)),ModelReply(true,values=c.proposed),"固定候选")
            val changed=c.proposed.filter { (k,v)->base.fields[k]!=v }
            val options=mapOf("all" to changed,"quote" to changed.filter { (k,v)-> Anchors.quote(k,v,d.lines())!=null },
                "context" to changed.filterKeys { PatchGuard.concern(d,it)==null },
                "review" to changed.filterKeys { it in d.selected })
            for((policy,got)in options) {
                val extra=got.count { (k,v)->k !in c.desired || c.desired[k]!=v }
                val missing=c.desired.count { (k,v)->k !in got || got[k]!=v }
                val same=if(got==c.desired)1 else 0
                result.appendLine(listOf(c.id,policy,c.text,c.proposed.describe(),c.desired.describe(),got.describe(),
                    extra,missing,same,if(policy=="review")SupplementReview.unresolved(d).joinToString(","){it.key.wire}.ifEmpty{"-"} else "-").joinToString("\t"))
                extras[policy]=(extras[policy]?:0)+extra
                exact[policy]=(exact[policy]?:0)+same
                if(policy=="review")assertEquals(base.fields.applyPatch(got),d.merged())
            }
        }
        val file=File("build/reports/comparison/fields.tsv")
        requireNotNull(file.parentFile).mkdirs()
        file.writeText(result.toString())
        assertEquals(20,cases.size)
        assertTrue(extras.getValue("review")<extras.getValue("quote"))
        assertTrue(extras.getValue("quote")<extras.getValue("all"))
        assertTrue(exact.getValue("review")>=18)
        assertTrue(extras.getValue("review")<extras.getValue("context"))
    }
}
