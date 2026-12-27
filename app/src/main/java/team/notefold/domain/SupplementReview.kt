package team.notefold.domain

import java.time.LocalDate

/** A second reading can draw attention to omissions. It never adds a selected value. */
data class Alternative(val key:Key,val value:String?,val quote:String)

object SupplementReview {
    fun check(d:Draft):List<Alternative> {
        val base=d.base?.fields ?:return emptyList()
        if(d.kind!=FlowKind.SUPPLEMENT)return emptyList()
        val reader=LocalNotice(dateOrNull(d.inputDate) ?: LocalDate.now())
        fun read(s:String,answers:List<AIMessage>):ModelReply? = try {
            reader.parse(s,answers,true)
        } catch(_:Issue) { null }
        val local=read(d.text,d.state.messages)
        val values=if(local?.completed==true)local.values else {
            // A still-unknown venue should not hide a clear audience change.
            // Limit work on long notifications and only use unambiguous clauses.
            val rows=d.text.split(Regex("""[；;。，,\n！]"""),limit=42)
            if(rows.size>40)return emptyList()
            rows.flatMap { part->read(part.trim(),emptyList())?.values.orEmpty().entries }
                .groupBy({it.key},{it.value}).mapValues { it.value.distinct() }
                .filterValues { it.size==1 }.mapValues { it.value.single() }
        }
        val check=d.copy(candidate=base.applyPatch(values),inferred=values)
        return values.mapNotNull { (key,v)->
            if(key==Key.MINE || key==Key.STATUS || v==base[key] || v==d.candidate[key])return@mapNotNull null
            if(PatchGuard.concern(check,key)!=null)return@mapNotNull null
            val quote=Anchors.quote(key,v,d.lines()) ?: return@mapNotNull null
            Alternative(key,v,quote)
        }
    }
    fun unresolved(d:Draft)=d.alternatives.orEmpty().filter { a->
        val original=if(a.key in d.inferred)d.inferred[a.key] else d.base?.fields?.get(a.key)
        d.candidate[a.key]==original && d.candidate[a.key]!=a.value
    }
}
