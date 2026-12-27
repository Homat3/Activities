package team.notefold.domain

import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

fun newId() = UUID.randomUUID().toString()
fun digest(text: String): String = MessageDigest.getInstance("SHA-256")
    .digest(text.toByteArray()).joinToString("") { "%02x".format(it.toInt() and 255) }

const val MAX_INPUT = 12000
const val MAX_ANSWER = 600
const val MAX_TURNS = 10
const val MAX_RESPONSE = 131072

enum class Status(val label: String) {
    SCHEDULED("已确定"), TENTATIVE("待定"), CANCELLED("已取消")
}

enum class Key(val wire: String, val label: String, val max: Int) {
    TITLE("title","活动名称",80),
    DAY("time","活动日期",10),
    START("time_start","开始时间",5),
    END("time_end","结束时间",5),
    PLACE("place","活动地点",180),
    PEOPLE("people","参与对象",220),
    MINE("about_me","与我有关",5),
    STATUS("status","活动状态",16),
    REMIND("reminder_minutes","系统提醒",5);

    val clearable get() = this == START || this == END
    fun show(value: String?): String = when {
        value.isNullOrEmpty() -> "未填写"
        this == MINE -> if (value=="true") "有关" else "无关"
        this == STATUS -> Status.entries.firstOrNull { it.name==value }?.label ?: value
        this == REMIND -> when(value) { "-1" -> "不提醒"; "0" -> "开始时"; "1440" -> "提前 1 天"; "60" -> "提前 1 小时"; else -> "提前 $value 分钟" }
        else -> value
    }
    companion object {
        val remote get() = entries.filter { it != REMIND }
        val mandatory get() = listOf(DAY,PLACE,PEOPLE,MINE)
    }
}

class Issue(val userMessage: String, val temporary: Boolean=false): Exception(userMessage)
fun requireValid(ok: Boolean, message: String) { if (!ok) throw Issue(message) }
val reminderChoices = listOf(-1, 0, 10, 30, 60, 1440)
fun dateOrNull(text:String): LocalDate? {
    if (!Regex("""\d{4}-\d{2}-\d{2}""").matches(text)) return null
    return runCatching { LocalDate.parse(text) }.getOrNull()?.takeIf { it.year in 1900..2199 }
}
fun clockOrNull(text:String): LocalTime? {
    if (!Regex("""[0-2]\d:[0-5]\d""").matches(text)) return null
    return runCatching { LocalTime.parse(text) }.getOrNull()
}

data class Fields(
    val title:String="", val time:String="", val timeStart:String="", val timeEnd:String="",
    val place:String="", val people:String="", val aboutMe:Boolean?=null,
    val status:Status=Status.SCHEDULED, val reminderMinutes:Int=-1
) {
    operator fun get(k:Key):String? = when(k) {
        Key.TITLE -> title
        Key.DAY -> time
        Key.START -> timeStart.ifBlank { null }
        Key.END -> timeEnd.ifBlank { null }
        Key.PLACE -> place
        Key.PEOPLE -> people
        Key.MINE -> aboutMe?.toString()
        Key.STATUS -> status.name
        Key.REMIND -> reminderMinutes.toString()
    }
    fun with(k:Key,value:String?):Fields = when(k) {
        Key.TITLE -> copy(title=value.orEmpty())
        Key.DAY -> copy(time=value.orEmpty())
        Key.START -> copy(timeStart=value.orEmpty())
        Key.END -> copy(timeEnd=value.orEmpty())
        Key.PLACE -> copy(place=value.orEmpty())
        Key.PEOPLE -> copy(people=value.orEmpty())
        Key.MINE -> copy(aboutMe=value?.toBooleanStrictOrNull())
        Key.STATUS -> copy(status=Status.entries.firstOrNull { it.name==value } ?: throw Issue("无法识别活动状态"))
        Key.REMIND -> copy(reminderMinutes=value?.toIntOrNull() ?: throw Issue("提醒时间无效"))
    }
    fun applyPatch(p: Map<Key,String?>):Fields = p.entries.fold(this){x,(k,v)->x.with(k,v)}
    fun validate() {
        for (k in Key.entries) validateValue(k,this[k])
        requireValid(timeEnd.isBlank() || timeStart.isNotBlank(),"请补充开始时间，或清空结束时间")
        requireValid(timeEnd.isBlank() || timeEnd>timeStart,"结束时间应晚于开始时间，跨日活动请分开登记")
        requireValid(reminderMinutes==-1 || timeStart.isNotBlank(),"开启提醒需要开始时间")
    }
    val period:String get() = when {
        timeStart.isBlank() -> "未设时刻"
        timeEnd.isBlank() -> timeStart
        else -> "$timeStart – $timeEnd"
    }
}
fun validateValue(k:Key,v:String?) {
    if (v==null && k.clearable) return
    requireValid(!v.isNullOrBlank() && v==v.trim() && v.length<=k.max &&
        v.none { it.isISOControl() || it in '\u202A'..'\u202E' || it in '\u2066'..'\u2069' },
        "请核对${k.label}，应填写 1 至 ${k.max} 个有效字符")
    val value=v.orEmpty()
    when(k) {
        Key.DAY -> requireValid(dateOrNull(value)!=null,"日期应为有效年月日，例如 2027-01-08")
        Key.START,Key.END -> requireValid(clockOrNull(value)!=null,"${k.label}请用 24 小时制，例如 09:30")
        Key.MINE -> requireValid(value=="true" || value=="false","请确认这场活动是否与你有关")
        Key.STATUS -> requireValid(value in Status.entries.map { it.name },"活动状态无效")
        Key.REMIND -> requireValid(value.toIntOrNull() in reminderChoices,"提醒时间无效")
        else -> requireValid(value !in listOf("null","未知","未提供","待补充","不详","未说明","N/A"),"请补充真实的${k.label}")
    }
}

data class Activity(
    val id:String, val fields:Fields, val sourceText:String, val sourceHash:String,
    val createdAt:Long, val updatedAt:Long, val revision:Int=1,
    val answers:List<AIMessage> = emptyList(), val origin:String="手动",
    val adjusted:List<Key> = emptyList()
)
data class Change(val key:Key,val before:String?,val after:String?,val evidence:String)
data class Patch(
    val id:String, val activityId:String, val supplementText:String, val changes:List<Change>,
    val processedAt:Long, val revision:Int, val kind:String, val reversesId:String?=null,
    val answers:List<AIMessage> = emptyList()
)
enum class FlowKind { SOURCE, SUPPLEMENT, MANUAL, EDIT }
enum class Step { Idle, Processing, AwaitingUserInput, ReviewRequired, Saved, Failed }
data class AIMessage(val role:String,val content:String,val requested:Key?=null)
data class ConversationState(
    val step:Step=Step.Idle, val messages:List<AIMessage> = emptyList(),
    val reply:String="", val error:String=""
)
data class Draft(
    val id:String=newId(), val kind:FlowKind, val base:Activity?=null,
    val text:String="", val state:ConversationState=ConversationState(),
    val candidate:Fields=base?.fields ?: Fields(), val selected:List<Key> = emptyList(),
    val inferred:Map<Key,String?> = emptyMap(), val provider:String="",
    val inputDate:String=LocalDate.now().toString(), val updatedAt:Long=System.currentTimeMillis(),
    val comparison:ReadingCheck?=null, val alternatives:List<Alternative>?=null
) {
    val updating get() = kind==FlowKind.SUPPLEMENT || kind==FlowKind.EDIT
    val guided get() = kind==FlowKind.SOURCE || kind==FlowKind.SUPPLEMENT
    val step get() = state.step
    val waiting get() = step==Step.AwaitingUserInput || (step==Step.Failed && state.messages.lastOrNull()?.role=="assistant")
    val label get() = when(kind) {
        FlowKind.SOURCE -> "录入源文"
        FlowKind.SUPPLEMENT -> "处理补文"
        FlowKind.MANUAL -> "手动创建"
        FlowKind.EDIT -> "编辑活动"
    }
    fun failure(msg:String)=copy(state=state.copy(step=Step.Failed,error=msg))
    fun recover():Draft = if (step==Step.Processing) failure("上次处理被中断，内容已保留，可重新提交") else this
    fun update(k:Key,v:String?):Draft = copy(candidate=candidate.with(k,v),selected=(selected+k).distinct())
    fun merged():Fields = if (!updating) candidate else requireNotNull(base).fields.applyPatch(selected.associateWith { candidate[it] })
    fun lines()=listOf(text)+state.messages.filter { it.role=="user" }.map { it.content }
}

data class ModelReply(val completed:Boolean,val question:String?=null,val values:Map<Key,String?> = emptyMap(),val requested:Key?=null)
typealias SourceProcessResult=ModelReply
typealias SupplementProcessResult=ModelReply

interface AIClient {
    suspend fun processSourceText(sourceText:String, conversation: List<AIMessage>):SourceProcessResult
    suspend fun processSupplementText(activity:Activity,supplementText:String,conversation:List<AIMessage>):SupplementProcessResult
}
