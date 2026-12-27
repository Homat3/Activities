package team.notefold.domain

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.ZoneId

interface ActivityRepository {
    val activities:Flow<List<Activity>>
    val drafts:Flow<List<Draft>>
    fun history(activityId:String):Flow<List<Patch>>
    suspend fun get(id:String):Activity?
    suspend fun record(draft:Draft)
    suspend fun discard(draftId:String)
    suspend fun commit(draft:Draft):Activity
    suspend fun revert(id:String,patchId:String,expected:Int):Activity
    suspend fun remove(id:String,expected:Int)
}

class CreateActivityUseCase {
    operator fun invoke(text:String="",manual:Boolean=false):Draft =
        Draft(kind=if(manual) FlowKind.MANUAL else FlowKind.SOURCE,text=text,
            state=ConversationState(if(manual) Step.ReviewRequired else Step.Idle))
}

class UpdateActivityUseCase {
    operator fun invoke(event:Activity,text:String="",manual:Boolean=false):Draft =
        Draft(kind=if(manual) FlowKind.EDIT else FlowKind.SUPPLEMENT,base=event,text=text,
            state=ConversationState(if(manual) Step.ReviewRequired else Step.Idle))

    // Recomputing from a fresh snapshot is mandatory when a concurrent save changed the row.
    fun reload(draft:Draft, latest:Activity):Draft {
        requireValid(draft.base?.id==latest.id,"请选择原活动")
        return invoke(latest,draft.text,draft.kind==FlowKind.EDIT).copy(id=draft.id)
    }
}

class SaveActivityUseCase(private val repo:ActivityRepository) {
    suspend operator fun invoke(d:Draft):Activity {
        verifyDraft(d)
        return repo.commit(d)
    }
    companion object {
        fun verifyDraft(d:Draft) {
            requireValid(d.step==Step.ReviewRequired,"请先核对草稿")
            requireValid(!d.updating || d.base!=null,"未找到原活动")
            requireValid(!d.guided || d.text.isNotBlank(),"请先填写通知文字")
            requireValid(d.text.length<=MAX_INPUT,"通知最多 $MAX_INPUT 字")
            d.merged().validate()
            if(d.updating) requireValid(Changes.forDraft(d).isNotEmpty(),"没有要保存的变化，请勾选修改项")
        }
    }
}

enum class Scope(val caption:String) {
    ALL("全部"), MINE("与我有关"), FUTURE("即将开始"), PENDING("待定"), CANCELLED("已取消")
}

class SearchActivitiesUseCase {
    operator fun invoke(items:List<Activity>,query:String,filter:Scope,now:Long=System.currentTimeMillis()):List<Activity> {
        val q=query.trim().split(Regex("""\s+""")).filter { it.isNotBlank() }
        val zone=ZoneId.systemDefault()
        val today=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalDate().toString()
        val time=java.time.Instant.ofEpochMilli(now).atZone(zone).toLocalTime().toString().take(5)
        fun current(f:Fields) = f.status!=Status.CANCELLED &&
            (f.time>today || (f.time==today && (f.timeStart.isEmpty() || f.timeStart>=time)))
        // Each ordinal is computed only once. Validated ISO date and HH:mm sort lexicographically.
        // Avoid building temporary digit strings and reparsing the time in each comparison.
        val terms=q.map { term->term to term.any { ch->ch.isUpperCase() || ch.isLowerCase() || ch.isTitleCase() } }
        val shown=ArrayList<Ranked>(items.size)
        for (a in items) {
            val f=a.fields
            val future=current(f)
            val inGroup=when(filter) {
                Scope.ALL -> true
                Scope.MINE -> f.aboutMe==true
                Scope.FUTURE -> future
                Scope.PENDING -> f.status==Status.TENTATIVE
                Scope.CANCELLED -> f.status==Status.CANCELLED
            }
            if(!inGroup || !terms.all { (term,fold)->f.title.contains(term,fold) || f.place.contains(term,fold) ||
                    f.time.contains(term,fold) || f.people.contains(term,fold) || a.sourceText.contains(term,fold) })continue
            shown+=Ranked(a,future,f.time+f.timeStart.ifBlank { "00:00" })
        }
        shown.sortWith { left,right->
            if(left.future!=right.future) { if(left.future)-1 else 1 }
            else {
                val order=left.sortKey.compareTo(right.sortKey)
                when { order==0 -> left.item.id.compareTo(right.item.id)
                    left.future -> order
                    else -> -order }
            }
        }
        return shown.map { it.item }
    }
    private data class Ranked(val item:Activity,val future:Boolean,val sortKey:String)
}

data class Similar(val item:Activity,val score:Int,val reason:String)
object Duplicates {
    fun normalized(v:String)=v.lowercase().filter { it.isLetterOrDigit() }
    fun hash(text:String)=if(text.isBlank()) "" else digest(text.trim().replace(Regex("""\s+""")," "))
    private fun grams(v:String)=normalized(v).let { if(it.length<2) setOf(it) else it.windowed(2).toSet() }
    fun find(f:Fields,source:String,items:List<Activity>):List<Similar> {
        val h=hash(source)
        val title=grams(f.title)
        return items.mapNotNull { a->
            val b=a.fields
            if (h!="" && h==a.sourceHash) return@mapNotNull Similar(a,100,"源文相同")
            if(f.title.isBlank())return@mapNotNull null
            val ref=grams(b.title)
            val similarity=(ref intersect title).size.toDouble()/(ref union title).size
            val day=f.time.isNotBlank() && b.time==f.time
            val place=f.place.isNotBlank() && normalized(f.place)==normalized(b.place)
            val score=(similarity*60).toInt()+(if(day)25 else 0)+(if(place)15 else 0)
            val reasons=buildList {
                if (similarity>=0.4) add(if(similarity==1.0)"标题相同" else "标题相近")
                if(day)add("同一天")
                if(place)add("地点相同")
            }
            if(score>=60) Similar(a,score,reasons.joinToString("、")) else null
        }.sortedByDescending { it.score }.take(3)
    }
}

object Changes {
    fun forDraft(d:Draft):List<Change> {
        val old=d.base?.fields ?: return emptyList()
        val new=d.merged()
        return Key.entries.filter { old[it]!=new[it] }.map { k->
            val evidence=when {
                !d.inferred.containsKey(k) || d.inferred[k]!=new[k] -> "人工核对"
                PatchGuard.concern(d,k)!=null -> "本人核对后采用　"+PatchGuard.concern(d,k)
                else -> Anchors.quote(k,new[k],d.lines()) ?: "本人选择采用"
            }
            Change(k,old[k],new[k],evidence)
        }
    }

    fun conflicts(d:Draft,current:Activity):List<Key> = Key.entries.filter { k->
        val old=d.base?.fields ?: return@filter false
        old[k]!=current.fields[k] && k in d.selected && d.candidate[k]!=current.fields[k]
    }

    // A later edit may have changed a value back. Checking its present value alone is insufficient.
    fun rollback(a:Activity,p:Patch,history:List<Patch>):Pair<Fields,List<Change>> {
        requireValid(p.activityId==a.id && p.reversesId==null,"只能撤销本场活动的补文或编辑")
        val newer=history.filter { it.activityId==a.id && it.revision>p.revision }
        requireValid(newer.none { it.reversesId==p.id },"这条修改已经撤销")
        val collision=p.changes.filter { c->
            a.fields[c.key]!=c.after || newer.any { later -> later.changes.any { it.key==c.key } }
        }
        requireValid(collision.isEmpty(),"后续已改动${collision.joinToString("、"){it.key.label}}，请核对最新记录后手动编辑")
        val reverse=p.changes.map { Change(it.key,it.after,it.before,"恢复第 ${p.revision} 版前的值") }
        val result=a.fields.applyPatch(reverse.associate { it.key to it.after })
        result.validate()
        return result to reverse
    }
}

object Anchors {
    private fun clean(t:String)=t.lowercase().replace(Regex("""[\s，,。:：\-_./年月日时分]"""),"")
    fun quote(key:Key,v:String?,evidence:List<String>):String? {
        if(key==Key.REMIND)return null
        for ((idx,body) in evidence.withIndex().reversed()) {
            val lines=body.split(Regex("""[；;。\n！]""")).filter { it.isNotBlank() }
            for (line in lines) {
                val token=when(key) {
                    Key.STATUS -> when(v) {
                        "CANCELLED"->Regex("取消|停办|作废|不再举行")
                        "TENTATIVE"->Regex("暂定|拟定|待定|待确认")
                        else->Regex("确定|如期|照常|恢复|正式")
                    }
                    else -> null
                }
                val matched=when {
                    key==Key.MINE -> LocalNotice.mine(line)?.toString()==v
                    key==Key.STATUS && v=="CANCELLED" && Regex("不取消|未取消|取消报名|仅取消").containsMatchIn(line) -> false
                    token!=null -> token.containsMatchIn(line.trim())
                    v==null -> key.clearable && line.contains(if(key==Key.START)"开始" else "结束") && Regex("清除|删除|取消|不设|去掉").containsMatchIn(line)
                    key==Key.DAY -> LocalNotice.dates(line).contains(v)
                    key==Key.START || key==Key.END -> LocalNotice.clocks(line).contains(v)
                    else -> clean(v).isNotEmpty() && clean(line).contains(clean(v))
                }
                if(matched) {
                    val cut=line.trim()
                    val at=v?.let { cut.indexOf(it) } ?: -1
                    val context=if(cut.length<=140)cut else if(at>30)"…"+cut.drop(at-25).take(137)+"…" else cut.take(138)+"…"
                    return (if(idx==0)"原文" else "答复 $idx")+"　"+context
                }
            }
        }
        return null
    }
}

class ConversationEngine {
    fun prepare(d:Draft):Draft {
        requireValid(d.guided && d.text.isNotBlank() && d.text.length<=MAX_INPUT,"请录入 1 至 $MAX_INPUT 字的通知")
        requireValid(d.step!=Step.Processing,"正在处理，请稍候")
        var msgs=d.state.messages
        if (msgs.lastOrNull()?.role=="assistant") {
            requireValid(d.state.reply.isNotBlank() && d.state.reply.length<=MAX_ANSWER,"请填写 1 至 $MAX_ANSWER 字的答复")
            msgs=msgs+AIMessage("user",d.state.reply.trim(),msgs.last().requested)
        }
        requireValid(msgs.size<=MAX_TURNS*2,"已达追问上限，请手动核对")
        return d.copy(state=ConversationState(Step.Processing,msgs))
    }

    fun accept(d:Draft,r:ModelReply,provider:String):Draft {
        requireValid(d.step==Step.Processing,"当前草稿已改变")
        if (!r.completed) {
            requireValid(!r.question.isNullOrBlank() && r.question.length<=400 && r.values.isEmpty(),"追问格式不正确，请重试")
            requireValid(d.state.messages.size<MAX_TURNS*2,"连续追问较多，请转手动核对")
            return d.copy(provider=provider,state=ConversationState(Step.AwaitingUserInput,
                d.state.messages+AIMessage("assistant",r.question!!,r.requested)))
        }
        requireValid(r.question==null,"完成结果不能包含追问")
        for((k,v)in r.values){requireValid(k!=Key.REMIND,"提醒由本人设置");validateValue(k,v)}
        if(!d.updating) requireValid(Key.mandatory.all { it in r.values },"源文结果缺少必要字段，请重试或手动核对")
        if(!d.updating && Anchors.quote(Key.MINE,r.values[Key.MINE],d.lines())==null &&
            d.state.messages.none { it.requested==Key.MINE && it.role=="user" }) {
            return accept(d,ModelReply(false,"这场活动与你有关吗？请回答“与我有关”或“与我无关”。",requested=Key.MINE),provider)
        }
        val values=r.values.toMutableMap()
        if(!d.updating) d.state.messages.lastOrNull { it.role=="user" && it.requested==Key.MINE }?.let {
            val mine=LocalNotice.mine(it.content)
            if (mine!=null) values[Key.MINE]=mine.toString()
            else return accept(d,ModelReply(false,"请选择“与我有关”或“与我无关”。",requested=Key.MINE),provider)
        }
        val base=d.base?.fields ?: Fields()
        val next=base.applyPatch(values)
        val proposed=d.copy(inferred=values,candidate=next)
        val alternatives=if(provider=="本机解析")emptyList() else SupplementReview.check(proposed)
        val trusted=values.keys.filter { k->next[k]!=base[k] && PatchGuard.concern(proposed,k)==null &&
            alternatives.none { it.key==k } }
        return d.copy(candidate=next,selected=trusted,inferred=values,alternatives=alternatives,
            provider=provider,state=d.state.copy(step=Step.ReviewRequired,error=""))
    }
}
