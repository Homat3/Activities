package team.notefold.domain

/**
 * A value can have a literal match and still be unsafe: the document may be referring
 * to an old venue, an unchanged field, or another version of the same activity.
 */
object PatchGuard {
    private val replaced=Regex("""(?:由|原为|原定于|从)\s*([^，,；。;\n]{1,96}?)\s*(?:更改为|调整为|调整到|调整至|改为|改到|改至|变更为|变更至|移至|换为|更新为|换至|移到|更换为)\s*([^，,；。;\n]+)""")
    private val names=mapOf(
        Key.DAY to "日期|时间|日程", Key.START to "时间|时段|开始时间",Key.END to "时间|时段|结束时间",
        Key.PLACE to "地点|场地|场馆|地址",Key.PEOPLE to "参与对象|参加人员|参与人员|对象",
        Key.TITLE to "名称|标题|主题",Key.STATUS to "状态",Key.MINE to "个人相关性"
    )
    fun concern(d:Draft,k:Key):String? {
        val base=d.base?.fields ?: return null
        val new=d.candidate[k]
        if(k !in d.inferred || d.inferred[k]!=new || new==base[k])return null
        val lines=d.lines()
        val old=base[k]
        val text=lines.joinToString("\n")
        val word=names[k] ?:return null
        if (Regex("""(?:$word)(?:(?:和|与|及|、)(?:时间|日期|地点|时段|参与对象|参加人员|场地|名称|对象)){0,5}(?:保持|均|维持)?(?:不变|照旧|未变|不作调整)""").containsMatchIn(text))
            return "原文说${k.label}不变，请核实。"
        for(m in replaced.findAll(text)){
            val before=m.groupValues[1].trim()
            val after=m.groupValues[2].trim().trimStart('：',':',' ')
            if(k==Key.PLACE || k==Key.PEOPLE || k==Key.TITLE) {
                if(new!=null && before.contains(new) && !after.contains(new))return "候选值出现在旧值位置，请核对新值。"
                if(new!=null && after.contains(new) && !old.isNullOrBlank() &&
                    Duplicates.normalized(before)!=Duplicates.normalized(old) &&
                    !before.endsWith(old))return "原文旧值“${before.take(44)}”与当前记录“${old.take(44)}”不同，可能选错场次。"
            }
            if(k==Key.DAY && LocalNotice.dates(before).contains(new) && new !in LocalNotice.dates(after))
                return "候选日期属于调整前的安排。"
            if(k in listOf(Key.START,Key.END) && LocalNotice.clocks(before).contains(new) && new !in LocalNotice.clocks(after))
                return "候选时刻属于调整前的安排。"
            if(k==Key.DAY && LocalNotice.dates(after).contains(new) &&
                LocalNotice.dates(before).isNotEmpty() && old !in LocalNotice.dates(before))return "原日期和本次活动不同，请核对场次。"
            if(k in listOf(Key.START,Key.END) && LocalNotice.clocks(after).contains(new) &&
                LocalNotice.clocks(before).isNotEmpty() && old!=null && old !in LocalNotice.clocks(before))
                return "补文中的原时刻与已保存时段不一致。"
        }
        if(new!=null && k in listOf(Key.DAY,Key.START,Key.END)){
            val hits=lines.flatMap { it.split(Regex("""[；;。，,\n！]""")) }.filter { part->
                if(k==Key.DAY) new in LocalNotice.dates(part) else new in LocalNotice.clocks(part)
            }
            if(hits.isNotEmpty() && hits.all { part->
                Regex("截止|签到|报名时间|提前入场|报到|发布时间|发布于|原定|调整前").containsMatchIn(part) &&
                    !Regex("改为|调整至|更改为|变更至|改到").containsMatchIn(part)
            })return "这个时间只出现在原安排、报名或签到说明中，请核实。"
        }
        if(Anchors.quote(k,new,lines)==null)return "未找到直接原句，请核实后决定是否采用。"
        return null
    }
}
