package team.notefold.domain

import java.time.LocalDate

/** The device path uses explicit cues only. Every result goes through the same review as the HTTP path. */
class LocalNotice(private val reference:LocalDate=LocalDate.now()):AIClient {
    companion object {
        private val datePattern=Regex("""(?<!\d)(\d{4})\s*[年./-]\s*(\d{1,2})\s*[月./-]\s*(\d{1,2})\s*[日号]?(?!\d)""")
        private val clockPattern=Regex("""(?<!\d)(上午|中午|下午|晚上|早上)?\s*(\d{1,2})\s*(?:[:：]\s*(\d{1,2})(?!\d)|[点时](半|\d{1,2}分?)?)""")
        private val places=Regex("""(?:活动地点|活动地址|地点|会场|场地|教室|集合点|上课地点|地址|活动改至|移至|改到)\s*(?:[：:]|是|为|在)?\s*(.+)""")
        private val audiences=Regex("""(?:参与对象|参加对象|参加人员|参与人员|面向对象|面向|仅限|对象|^人员(?=[：:]))\s*(?:[：:]|是|为)?\s*(.+)""")
        private val change=Regex("""(?:更改为|调整为|调整到|调整至|改为|改至|改到|变更为|变更至|更换为|移至|换至|迁至|移到|定为|变成|更新为)""")
        private val retained=Regex("""^(?:仍旧?|照旧|不变|保持|同前|沿用|未变|与.+不变|和.+不变|均不变|没有变化|无变化|另行通知|待定|待通知|待确认|不详|待补充|稍后|另行|未确定|有变|发生变|暂未|将另|需调整|取消|(?:临时|将|已|有所)?(?:调整|更改|变更|改变|变动|改期|更换|改到|改为)$)""")
        private val canceled=Regex("""(?:本次|本场|本期|本周|今日|明日|该项)?(?:活动|讲座|比赛|课程|会议|培训|工作坊|赛事)(?:现已|临时|已|正式|决定|将)?(?:取消|停办|不再举行)|^取消(?:本次|本场)?(?:活动|讲座|会议|课程|比赛)?[！。! ]*$|^本次取消""")
        private fun toDay(m:MatchResult):String {
            val (y,month,day)=m.destructured
            return y+"-"+month.padStart(2,'0')+"-"+day.padStart(2,'0')
        }
        fun dates(raw:String)=datePattern.findAll(raw).map { toDay(it) }.toList()
        private fun clock(m:MatchResult):String {
            val (meridiem,h,minutes,other)=m.destructured
            var hour=h.toInt()
            if(meridiem in listOf("下午","晚上","中午") && hour<12)hour+=12
            if(meridiem=="上午" && hour==12)hour=0
            val min=minutes.ifEmpty { if(other=="半") "30" else other.removeSuffix("分").ifEmpty { "0" } }
            return hour.toString().padStart(2,'0')+":"+min.padStart(2,'0')
        }
        fun clocks(raw:String)=clockPattern.findAll(raw).map { clock(it) }.toList()
        fun mine(value:String):Boolean? {
            val s=value.trim().trimEnd('。','！','!','.')
            if(s in listOf("否","无关","不参加","不","不是","我不去"))return false
            if(s in listOf("是","是的","有关","参加","需要","我去"))return true
            // A form instruction or a quoted example is not a declaration of attendance.
            val declarations=s.split(Regex("""[，,。\n！!；;]""")).mapNotNull { part->
                val phrase=part.trim().removePrefix("个人备注：").removePrefix("本人确认：").trim()
                when(phrase) {
                    "我未报名","与我无关","我不参加","我没有报名","我不参与","我不需要参加" -> false
                    "我已报名","我参加","与我有关","我要参加","我会参加","我已确认参加" -> true
                    else -> null
                }
            }.distinct()
            return declarations.singleOrNull()
        }
        fun example(day:LocalDate=LocalDate.now().plusDays(2),ask:Boolean=false) = listOfNotNull(
            "【城市漫步摄影课】",
            "活动日期：$day",
            "活动时间：09:30–11:00",
            if(ask) null else "活动地点：图书馆东厅",
            "参与对象：摄影社全体成员",
            if(ask) null else "我已报名。").joinToString("\n")
        const val patchExample="因布展调整，活动地点由图书馆东厅改为美术馆西厅。时间和参与对象不变。"
    }
    override suspend fun processSourceText(sourceText:String,conversation:List<AIMessage>)=parse(sourceText,conversation,false)
    override suspend fun processSupplementText(activity:Activity,supplementText:String,conversation:List<AIMessage>)=
        parse(supplementText,conversation,true)

    private fun afterChange(text:String):String=change.findAll(text).lastOrNull()?.let {
        text.drop(it.range.last+1)
    } ?: text

    private fun takeField(pat:Regex,clauses:List<String>):String? {
        val values=clauses.mapNotNull { line->
            val v=pat.find(line)?.groupValues?.get(1) ?: return@mapNotNull null
            val value=afterChange(v).trim().trimStart('：',':',' ').trimEnd('。','！','!')
            if(value.isEmpty() || retained.containsMatchIn(value) || value.contains("不变") ||
                value.startsWith("由") || value.startsWith("待确认") ||
                (pat===places && (dates(value).isNotEmpty() || clocks(value).isNotEmpty()))) null
            else value
        }.distinct()
        return values.singleOrNull()
    }

    fun parse(raw:String,conv:List<AIMessage>,patch:Boolean):ModelReply {
        requireValid(raw.isNotBlank() && raw.length<=MAX_INPUT,"通知为空或超出长度限制")
        val values=linkedMapOf<Key,String?>()
        val clauses=raw.split(Regex("""[。；;，,\n！!?？]""")).map { it.trim() }.filter { it.isNotBlank() }
        val answers=conv.filter { it.role=="user" }
        val noTarget=answers.filter { it.requested==null }.map { it.content.trim() }
        val lines=clauses+noTarget
        val body=lines.joinToString("\n")
        val title=Regex("""(?:活动名称|标题|主题|活动主题)[：:]\s*([^\n，。；]{1,80})""").find(body)?.groupValues?.get(1)
            ?: if(!patch) Regex("""[【《]([^】》\n]{1,80})[】》]""").find(body)?.groupValues?.get(1) else null
        val first=raw.lineSequence().firstOrNull()?.trim().orEmpty()
        if(!title.isNullOrBlank()) values[Key.TITLE]=title.trim()
        else if(!patch && first.length in 2..40 && ':' !in first && '：' !in first && '。' !in first &&
            dates(first).isEmpty() && clocks(first).isEmpty() && raw.contains('\n')) values[Key.TITLE]=first
        // A venue correction often identifies an event by its original day and time.
        // Only the content after a change verb describes a new value.
        val timeLines=lines.filterNot { line->
            line.contains("截止") || line.contains("报名时间") || line.contains("发布于") ||
            (patch && Regex("原定|原时间|原日期|原计划|原安排|调整前").containsMatchIn(line) && !change.containsMatchIn(line))
        }.map(::afterChange)
        val days=timeLines.flatMap(::dates).distinct()
        val hours=timeLines.flatMap(::clocks)
        var dayQuestion = days.size>1 || days.any { dateOrNull(it)==null }
        if(days.size==1 && !dayQuestion) values[Key.DAY]=days.first()
        if(days.isEmpty()) {
            val relative=timeLines.flatMap { t->Regex("今天|明天|后天").findAll(t).map { it.value }.toList() }.distinct()
            if (relative.size==1) values[Key.DAY]=reference.plusDays(listOf("今天","明天","后天").indexOf(relative.first()).toLong()).toString()
            if (relative.size>1 || Regex("""(?<!\d)\d{1,2}月\d{1,2}[日号]""").containsMatchIn(timeLines.joinToString("\n")))dayQuestion=true
        }
        val endOnly=Regex("结束时间|散场时间").containsMatchIn(body) && !body.contains("开始")
        val hasRange=timeLines.any { line->
            val matches=clockPattern.findAll(line).take(3).toList()
            matches.size==2 && line.substring(matches[0].range.last+1,matches[1].range.first).trim() in
                listOf("至","到","-","~","—","–","～","－")
        }
        var timeQuestion=hours.any { clockOrNull(it)==null } || hours.size>2 ||
            (hours.size==2 && !hasRange && !(body.contains("开始")&&body.contains("结束")))
        if(!timeQuestion && hours.isNotEmpty()) {
            values[if(hours.size==1&&endOnly)Key.END else Key.START]=hours.first()
            if(hours.size==2) {
                values[Key.END]=hours.last()
                if(hours.first()>=hours.last())timeQuestion=true
            }
        }
        if(patch) {
            for(k in listOf(Key.START,Key.END)) {
                if(lines.any { l->l.contains(if(k==Key.START)"开始时间" else "结束时间") &&
                        Regex("取消|删除|清除|不设|去掉").containsMatchIn(l) })values[k]=null
            }
        }
        var place=takeField(places,lines)
        if(place==null) {
            place=Regex("""(?:改为|改到|改至|调整至|改在|移至|在)([一-龥A-Za-z0-9·\- ]{1,28}?(?:厅|门|室|馆|场|楼|堂|教室|中心|广场|公园|教室\d+|\d{3}))(?:集合|见面|举行|开展|举办|上课|签到|$)""",RegexOption.MULTILINE)
                .find(body)?.groupValues?.get(1)
        }
        if(place!=null)values[Key.PLACE]=place
        takeField(audiences,lines)?.let { values[Key.PEOPLE]=it }
        mine(body)?.let { values[Key.MINE]=it.toString() }
        when {
            Regex("不取消|未取消|照常举行|恢复举行|如期举行|正式确定").containsMatchIn(body)->values[Key.STATUS]=Status.SCHEDULED.name
            Regex("暂定|拟定|待确认|可能取消").containsMatchIn(body)->values[Key.STATUS]=Status.TENTATIVE.name
            canceled.containsMatchIn(body)->values[Key.STATUS]=Status.CANCELLED.name
        }
        for(m in answers) {
            val v=m.content.trim()
            when(val k=m.requested){
                Key.DAY -> {
                    val a=dates(v).singleOrNull()
                    dayQuestion=a==null || dateOrNull(a)==null
                    if(!dayQuestion)values[k]=a
                }
                Key.START,Key.END -> {
                    val t=clocks(v)
                    timeQuestion=t.size !in 1..2 || t.any { clockOrNull(it)==null } ||
                        (t.size==2 && t.last()<=t.first())
                    if(!timeQuestion) {
                        values[k]=t.first()
                        if(t.size==2)values[Key.END]=t.last() else if(k==Key.START)values.remove(Key.END)
                    }
                }
                Key.MINE->mine(v)?.let { values[k]=it.toString() }
                Key.TITLE,Key.PEOPLE,Key.PLACE ->values[k]=v.removePrefix(k.label).trimStart(' ',':','：')
                else-> Unit
            }
        }
        fun ask(k:Key?,s:String)=ModelReply(false,s,requested=k)
        if (dayQuestion) return ask(Key.DAY,"日期不明确。请写出活动当天的完整年月日，例如 2027-01-08。")
        if (timeQuestion) return ask(Key.START,"有多个时刻或时段不完整。哪个时段是活动本身？例如 09:30–11:00。")
        if(patch && Key.PLACE !in values && lines.any { (it.contains("地点")||it.contains("场地")) &&
                Regex("调整|改变|变化|有变|变动|变更|更换|更改|另行|改到|改为|待定|待确认|未确定").containsMatchIn(it) && !it.contains("不变") })
            return ask(Key.PLACE,"修改后的具体地点是什么？")
        if(patch && Key.DAY !in values && Key.START !in values && Key.END !in values &&
            Regex("(?:日期|时间|活动)(?:将|有|需)?(?:改期|延期|顺延|推迟|改为|调整|更改|变更)").containsMatchIn(body) &&
            !(Key.PLACE in values && !Regex("(?:日期|时间)(?:将|有|需)?(?:改期|延期|顺延|推迟|改为|调整|更改|变更)").containsMatchIn(body)) &&
            !body.contains("时间不变")) return ask(Key.DAY,"请确认变更后的日期，或转手动核对具体时刻。")
        val questions=linkedMapOf(Key.TITLE to "请给这场活动起一个便于查找的名字。",
            Key.DAY to "这场活动在哪一天？请填写完整年月日，例如 2027-01-08。",
            Key.PLACE to "活动在哪里举行？线上活动可填会议平台或会议室。",
            Key.PEOPLE to "通知面向哪些人？请填写参与对象。",
            Key.MINE to "这场活动与你有关吗？请选择与你相符的一项。")
        if(!patch)for ((k,prompt) in questions) {
            if(k !in values || runCatching { validateValue(k,values[k]) }.isFailure)return ask(k,prompt)
        }
        if(patch && values.isEmpty())return ask(null,"还没找到明确的变更。请写出要改的字段和新值，例如“活动地点改到西厅”。")
        values.forEach { (k,v)->validateValue(k,v) }
        return ModelReply(true,values=values)
    }
}
