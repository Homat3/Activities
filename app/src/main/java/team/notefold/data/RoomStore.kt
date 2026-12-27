package team.notefold.data

import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import team.notefold.domain.*

private val json=GsonBuilder().serializeNulls().create()
fun ActivityEntity.model()=Activity(id,Fields(title,time,time_start.orEmpty(),time_end.orEmpty(),place,
    people,about_me,Status.valueOf(status),reminder_minutes),source_text,source_hash,created_at,updated_at,
    revision,json.fromJson(answers_json,Array<AIMessage>::class.java).toList(),origin,json.fromJson(adjusted_json,Array<Key>::class.java).toList())
private fun Activity.row()=with(fields) {
    ActivityEntity(id,title,time,timeStart.ifBlank { null },timeEnd.ifBlank { null },place,people,
        requireNotNull(aboutMe),sourceText,sourceHash,status.name,createdAt,updatedAt,revision,
        reminderMinutes,json.toJson(answers),origin,json.toJson(adjusted))
}
private fun PatchEntity.model()=Patch(id,activity_id,supplement_text,json.fromJson(changes_json,Array<Change>::class.java).toList(),processed_at,revision,
    kind,reverses_id,json.fromJson(answers_json,Array<AIMessage>::class.java).toList())
private fun Patch.row()=PatchEntity(id,activityId,supplementText,json.toJson(changes),processedAt,revision,
    kind,reversesId,json.toJson(answers))

class RoomStore(private val db:NoteDatabase):ActivityRepository {
    private val dao=db.activities()
    val guide=dao.observeGuide().map { it ?: GuideState() }
    suspend fun guideNow()=dao.guide() ?: GuideState()
    override val activities=dao.observe().map { rows -> rows.map { it.model() } }.flowOn(Dispatchers.Default)
    override val drafts=dao.drafts().map { rows->rows.map { row ->
        runCatching { json.fromJson(row.content,Draft::class.java).recover() }.getOrElse {
            Draft(id=row.id,kind=FlowKind.SOURCE,updatedAt=row.updated_at).failure("草稿内容异常，请在草稿箱重新录入")
        }
    } }.flowOn(Dispatchers.Default)
    override fun history(activityId:String)=dao.history(activityId).map { rows -> rows.map { it.model() } }.flowOn(Dispatchers.Default)
    override suspend fun get(id:String)=dao.get(id)?.model()
    override suspend fun record(draft:Draft) {
        dao.saveDraft(DraftEntity(draft.id,draft.base?.id,json.toJson(draft),draft.updatedAt))
    }
    override suspend fun discard(draftId:String)=dao.deleteDraft(draftId)
    suspend fun recordAnswered(draft:Draft)=db.withTransaction {
        dao.saveDraft(DraftEntity(draft.id,draft.base?.id,json.toJson(draft),draft.updatedAt))
        val state=guideNow()
        if(!state.questionDone)dao.saveGuide(state.copy(questionDone=true))
    }
    suspend fun dismissActivityGuide(id:String)=db.withTransaction {
        val state=guideNow()
        if(state.pendingActivityId==id)dao.saveGuide(state.copy(pendingActivityId=null))
    }

    private suspend fun checked(id:String,revision:Int):Activity {
        val a=get(id) ?: throw Issue("活动已被删除，请重新选择")
        requireValid(a.revision==revision,"活动已有新版本，请先核对最新内容")
        return a
    }

    override suspend fun commit(draft:Draft):Activity=db.withTransaction {
        SaveActivityUseCase.verifyDraft(draft)
        val now=System.currentTimeMillis()
        val saved=if (!draft.updating) {
            val source=draft.text
            val adjusted=Key.remote.filter { draft.candidate[it]!=draft.inferred[it] && draft.candidate[it]!=null }
            val event=Activity(draft.id,draft.merged(),source,Duplicates.hash(source),now,now,answers=draft.state.messages,
                origin=draft.provider.ifBlank { "手动" },adjusted=adjusted)
            requireValid(dao.get(event.id)==null,"这份草稿已保存")
            dao.create(event.row())
            event
        } else {
            val base=requireNotNull(draft.base)
            val live=checked(base.id,base.revision)
            requireValid(live.fields==base.fields,"快照已改变，请重新核对")
            val changes=Changes.forDraft(draft)
            val event=live.copy(fields=draft.merged(),updatedAt=now,revision=live.revision+1)
            val kind=if(draft.kind==FlowKind.SUPPLEMENT)"补文" else "手动编辑"
            val patch=Patch(newId(),event.id,draft.text,changes,now,event.revision,kind,answers=draft.state.messages)
            requireValid(dao.change(event.row())==1,"最新活动未能写入")
            dao.addPatch(patch.row())
            event
        }
        val guide=guideNow()
        if(!draft.updating && !guide.baseDone)
            dao.saveGuide(guide.copy(baseDone=true,pendingActivityId=saved.id))
        else if(draft.kind==FlowKind.SUPPLEMENT && !guide.supplementDone)
            dao.saveGuide(guide.copy(supplementDone=true))
        dao.deleteDraft(draft.id)
        saved
    }
    override suspend fun revert(id:String,patchId:String,expected:Int):Activity=db.withTransaction {
        val live=checked(id,expected)
        val history=dao.versions(id).map { it.model() }
        val target=history.firstOrNull { it.id==patchId } ?: throw Issue("找不到这条记录")
        val result=Changes.rollback(live,target,history)
        val event=live.copy(fields=result.first,updatedAt=System.currentTimeMillis(),revision=live.revision+1)
        requireValid(dao.change(event.row())==1,"未能撤销")
        dao.addPatch(Patch(newId(),id,"撤销第 ${target.revision} 版",result.second,event.updatedAt,
            event.revision,"撤销",target.id).row())
        event
    }
    override suspend fun remove(id:String,expected:Int) = db.withTransaction {
        checked(id,expected)
        dao.deleteRelated(id)
        requireValid(dao.delete(id)==1,"未找到活动")
        val state=guideNow()
        if(state.pendingActivityId==id)dao.saveGuide(state.copy(pendingActivityId=null))
    }
}
