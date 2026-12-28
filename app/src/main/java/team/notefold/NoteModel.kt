package team.notefold

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import team.notefold.data.*
import team.notefold.domain.*
import team.notefold.reminders.Alarms

enum class Page { LIST, MONTH, DRAFTS, SETTINGS, DETAIL, EDITOR }
enum class SettingsSection { HOME, REMINDERS, MODE, CLOUD, ABOUT, GUIDE, PRIVACY }
sealed interface UpdateStatus {
    data object Idle:UpdateStatus
    data object Checking:UpdateStatus
    data object Current:UpdateStatus
    data class Available(val release:ReleaseUpdate):UpdateStatus
    data class Failed(val message:String):UpdateStatus
}

class NoteModel(application:android.app.Application):AndroidViewModel(application) {
    private val app=application as NoteApp
    private val repo=app.store
    private val engine=ConversationEngine()
    private val saveUseCase=SaveActivityUseCase(repo)
    private val search=SearchActivitiesUseCase()
    private val create=CreateActivityUseCase()
    private val update=UpdateActivityUseCase()
    private val startup=app.getSharedPreferences(app.sessionName,0)
    val activities=repo.activities.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val drafts=repo.drafts.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val guide=repo.guide.stateIn<GuideState?>(viewModelScope,SharingStarted.Eagerly,null)
    val focusId=MutableStateFlow("")
    @OptIn(ExperimentalCoroutinesApi::class)
    val history=focusId.flatMapLatest { id ->
        if(id.isBlank())flowOf(emptyList()) else repo.history(id)
    }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())

    var page by mutableStateOf(Page.LIST)
        private set
    var settingsSection by mutableStateOf(SettingsSection.HOME)
        private set
    var active by mutableStateOf<Draft?>(null)
        private set
    var picture by mutableStateOf<Bitmap?>(null)
        private set
    var busy by mutableStateOf("")
        private set
    var flash by mutableStateOf("")
    var writing by mutableStateOf(false)
        private set
    var config by mutableStateOf(app.settings.read())
        private set
    var hasKey by mutableStateOf(app.settings.hasToken())
        private set
    var cloudGuideDone by mutableStateOf(app.settings.cloudGuideDone())
        private set
    var skipCloudConfirmation by mutableStateOf(app.settings.skipCloudConfirmation())
        private set
    var remindersEnabled by mutableStateOf(app.settings.remindersEnabled())
        private set
    var updateStatus by mutableStateOf<UpdateStatus>(UpdateStatus.Idle)
        private set
    var cloudOffer by mutableStateOf(false)
        private set
    var cloudFromDraft by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    var scope by mutableStateOf(Scope.ALL)
    var month by mutableStateOf(YearMonth.now())
    var day by mutableStateOf(LocalDate.now())
    var permissionEpoch by mutableIntStateOf(0)
    private var origin=Page.LIST
    private var editorFrom=Page.LIST
    private var job:Job?=null
    private var action=0L
    private var visited=false
    private var savingError=false

    private data class Write(val draft:Draft?,val done:CompletableDeferred<Boolean>?=null)
    private val queue=Channel<Write>(Channel.UNLIMITED)
    init {
        // All draft writes pass through one queue. A barrier precedes deletion or transaction commit.
        app.worker.launch {
            for (w in queue) {
                val ok=runCatching { w.draft?.let { repo.record(it) } }.isSuccess
                if(w.draft!=null)withContext(Dispatchers.Main.immediate) {
                    savingError=!ok
                    if(!ok) flash="草稿未能保存，请检查设备剩余空间"
                }
                w.done?.complete(ok)
            }
        }
        val remembered=startup.getString("editing",null)
        if(remembered!=null)viewModelScope.launch {
            val item=repo.drafts.first().firstOrNull { it.id==remembered }
            if(item!=null && !visited) {
                openEditor(item,Page.DRAFTS)
                flash=if(item.step==Step.Failed)item.state.error else "已恢复上次的草稿"
            }
        }
    }
    override fun onCleared() { queue.close();super.onCleared() }
    private suspend fun persist(d:Draft?=null) {
        val done=CompletableDeferred<Boolean>()
        queue.send(Write(d,done))
        requireValid(done.await() && (d==null || !savingError),"无法保存本机草稿，请检查存储空间")
    }
    private fun setDraft(value:Draft) {
        val d=value.copy(updatedAt=System.currentTimeMillis())
        active=d
        queue.trySend(Write(d))
    }
    private fun clearEditor() {
        startup.edit().remove("editing").apply()
        active=null
        picture=null
    }
    fun filter(items:List<Activity>,term:String,group:Scope)=search(items,term,group)

    fun go(to:Page) {
        if(writing || busy.isNotEmpty())return
        visited=true
        flash=""
        if(page==Page.SETTINGS && cloudFromDraft) {
            cloudFromDraft=false
            clearEditor()
        }
        if(page==Page.EDITOR && to!=Page.EDITOR)clearEditor()
        if(to!=Page.SETTINGS || page!=Page.SETTINGS)settingsSection=SettingsSection.HOME
        page=to
    }
    fun openSettings(section:SettingsSection) {
        if(!writing && busy.isEmpty())settingsSection=section
    }
    fun detail(id:String,from:Page=page) {
        if(writing || busy.isNotEmpty())return
        focusId.value=id
        origin=if(from in listOf(Page.LIST,Page.MONTH,Page.DRAFTS))from else Page.LIST
        go(Page.DETAIL)
    }
    fun back() {
        if(writing)return
        if(busy.isNotEmpty()){cancel();return}
        when(page) {
            Page.SETTINGS -> when {
                settingsSection==SettingsSection.GUIDE || settingsSection==SettingsSection.PRIVACY -> openSettings(SettingsSection.ABOUT)
                cloudFromDraft -> returnToDraft()
                settingsSection!=SettingsSection.HOME -> openSettings(SettingsSection.HOME)
                else -> go(Page.LIST)
            }
            Page.EDITOR-> {
                val d=active
                if(d?.step==Step.ReviewRequired && d.guided){ inputAgain();return }
                val empty=d!=null && d.text.isBlank() && d.candidate==(d.base?.fields ?: Fields()) && d.state.messages.isEmpty()
                go(editorFrom)
                if(empty)discard(d) else flash="已保存到草稿箱"
            }
            Page.DETAIL -> go(origin)
            else -> go(Page.LIST)
        }
    }
    fun keepDraft(){
        if(busy.isNotEmpty() || writing)return
        go(editorFrom);flash="已保存到草稿箱"
    }
    private fun openEditor(d:Draft,from:Page=page) {
        if(writing || busy.isNotEmpty())return
        visited=true
        editorFrom=if(from==Page.EDITOR)Page.DRAFTS else from
        picture=null;flash=""
        page=Page.EDITOR
        startup.edit().putString("editing",d.id).apply()
        setDraft(d.recover())
    }
    fun begin(text:String="",manual:Boolean=false,forDay:LocalDate?=null) {
        var d=create(text,manual)
        if(forDay!=null && manual)d=d.update(Key.DAY,forDay.toString())
        openEditor(d)
    }
    fun patch(a:Activity,manual:Boolean=false,raw:String="") {
        focusId.value=a.id
        if(page==Page.EDITOR)origin=Page.LIST
        openEditor(update(a,raw,manual),Page.DETAIL)
    }
    fun resume(d:Draft) {
        d.base?.let { focusId.value=it.id }
        openEditor(d,Page.DRAFTS)
    }
    fun refreshSnapshot(now:Activity) {
        val d=active ?: return
        setDraft(update.reload(d,now))
        flash="已载入第 ${now.revision} 版，请重新核对"
    }
    fun replaceText(value:String) {
        if(busy.isNotBlank() || writing)return
        if(value.length>MAX_INPUT){flash="文字最多 12,000 字，未覆盖当前内容";return}
        val d=active ?: return
        if(value==d.text)return
        setDraft(d.copy(text=value,state=ConversationState(),comparison=null,alternatives=null,inferred=emptyMap(),selected=emptyList(),candidate=d.base?.fields ?: Fields(),provider=""))
    }
    fun reply(value:String) {
        val d=active ?: return
        if(value.length<=MAX_ANSWER && busy.isBlank())setDraft(d.copy(state=d.state.copy(reply=value)))
        else flash="每次答复最多 $MAX_ANSWER 字"
    }
    fun inputAgain(){
        val d=active ?: return
        setDraft(d.copy(state=ConversationState(),provider="",inferred=emptyMap(),selected=emptyList(),candidate=d.base?.fields ?: Fields()))
        flash=""
    }
    fun manualReview(){
        val d=active ?: return
        if(d.guided && d.text.isBlank()){flash="请先填入通知，或返回录入页选择手动填写";return}
        setDraft(d.copy(state=d.state.copy(step=Step.ReviewRequired,error=""),provider="人工整理",
            candidate=d.base?.fields ?: Fields(),selected=emptyList(),inferred=emptyMap(),alternatives=null))
        flash=""
    }
    fun prepareCloudRetry() {
        val d=active ?: return
        if(writing || busy.isNotEmpty())return
        setDraft(d.copy(state=d.state.copy(step=Step.Idle,error="")))
        flash="请确认后使用云端重新整理"
    }
    fun field(key:Key,value:String?) {
        val d=active ?:return
        if(writing || busy.isNotEmpty())return
        if((value?.length ?: 0)>key.max){flash="${key.label}最多 ${key.max} 字";return}
        setDraft(d.update(key,value))
    }
    fun choose(key:Key,on:Boolean) {
        val d=active ?:return
        if(!writing)setDraft(d.copy(selected=if(on)(d.selected+key).distinct() else d.selected-key))
    }
    fun resetPhoto(){ picture=null }
    fun chooseReading(row:Difference,second:Boolean) {
        val d=active ?: return
        val comparison=d.comparison ?:return
        try {setDraft(d.copy(text=comparison.select(d.text,row,second)))}
        catch(e:Issue){ flash=e.userMessage }
    }
    fun finishReading(){
        active?.let { setDraft(it.copy(comparison=null)) }
    }
    fun manualFromInput(){
        val d=active ?: return
        if(d.text.isBlank())setDraft(create(manual=true).copy(id=d.id))
        else manualReview()
    }

    private fun launchTask(name:String,block:suspend (Long)->Unit) {
        if(busy.isNotEmpty() || writing)return
        val ticket=++action
        busy=name;flash=""
        job=viewModelScope.launch {
            try {block(ticket)}
            catch(e:CancellationException){throw e}
            catch(e:Exception){
                if(ticket==action) {
                    val msg=(e as? Issue)?.userMessage ?: "未能完成操作，请检查输入或文件权限后重试"
                    val current=active
                    if(current?.step==Step.Processing)setDraft(current.failure(msg)) else flash=msg
                }
            } finally { if(ticket==action)busy="" }
        }
    }
    fun cancel(){
        ++action
        job?.cancel();busy=""
        val d=active
        if(d?.step==Step.Processing)setDraft(d.failure("已取消请求，草稿已保留，可重试"))
        else flash="已取消操作"
    }
    fun process(cloud:Boolean,expectedId:String,rememberCloudConsent:Boolean=false){
        val d=active?.takeIf { it.id==expectedId } ?:return
        launchTask(if(cloud)"等待云端回复" else "本机正在整理") { ticket->
            requireValid(d.comparison==null,"请先核对两次识别间的差异")
            val pending=engine.prepare(d).copy(provider=if(cloud)config.model else "本机解析")
            if(cloud && rememberCloudConsent) {
                withContext(Dispatchers.IO){app.settings.setSkipCloudConfirmation(true)}
                skipCloudConfirmation=true
            }
            setDraft(pending)
            persist(pending)
            val next=try {
                val response=app.ai.execute(pending,config,cloud,d.step==Step.Failed)
                withContext(Dispatchers.Default){engine.accept(pending,response,pending.provider)}
            } catch(e:CancellationException){throw e}
            catch(e:Exception) {
                if(!cloud && ticket==action && active?.id==pending.id)cloudOffer=true
                throw e
            }
            if(ticket==action && active?.id==pending.id) {
                if(pending.state.messages.lastOrNull()?.role=="user") {
                    persist()
                    repo.recordAnswered(next.copy(updatedAt=System.currentTimeMillis()))
                }
                if(ticket==action && active?.id==pending.id)setDraft(next)
            }
        }
    }
    fun offerCloud(){cloudOffer=true}
    fun dismissCloudOffer(){cloudOffer=false}
    fun openCloudSettings() {
        val d=active ?: return
        cloudOffer=false
        write {
            persist(d)
            cloudFromDraft=true
            settingsSection=SettingsSection.CLOUD
            page=Page.SETTINGS
        }
    }
    fun returnToDraft() {
        if(writing || busy.isNotEmpty())return
        if(active!=null) {
            cloudFromDraft=false
            page=Page.EDITOR
            flash=""
        } else go(Page.DRAFTS)
    }
    fun dismissActivityGuide(id:String) {
        viewModelScope.launch {
            try {repo.dismissActivityGuide(id)}
            catch(e:CancellationException) {throw e}
            catch(e:Exception) {flash="无法保存引导状态，请检查设备空间"}
        }
    }
    fun importFile(uri:Uri,photo:Boolean) {
        launchTask(if(photo)"读取图片" else "读取文件"){ ticket->
            if(photo) {
                val result=Imports.image(app,uri)
                if(action==ticket)picture=result
            } else {
                val t=Imports.text(app,uri)
                if(action==ticket){busy="";replaceText(t);flash="已导入文本，请检查内容"}
            }
        }
    }
    fun recognize(){
        val img=picture ?:return
        launchTask("本机正在识别图片") {ticket->
            val check=Imports.compare(img)
            if(action==ticket){
                busy="";replaceText(check.first)
                val compare=check.alternate.isNotBlank() && check.alternate!=check.first
                if(compare)active?.let{setDraft(it.copy(comparison=check))}
                flash=when{compare->"已识别，有不同读法，请对照原图选择"
                    check.alternate.isBlank()->"已识别，第二次读图不清晰，请核对文字"
                    else->"两次识别结果相同，请核对后继续"}
            }
        }
    }
    fun incoming(intent:Intent) {
        if(writing)return
        if(intent.action==Intent.ACTION_SEND){
            if(busy.isNotEmpty())cancel()
            val text=intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
            @Suppress("DEPRECATION") val file=intent.getParcelableExtra<android.os.Parcelable>(Intent.EXTRA_STREAM) as? Uri
            if(file!=null && file.scheme=="content"){
                begin()
                importFile(file,intent.type?.startsWith("image/")==true)
            } else if(text.isNotBlank()){
                if(text.length<=MAX_INPUT)begin(text) else flash="分享文字超过 12,000 字，请分段录入"
            }
        } else if(intent.action!=Intent.ACTION_MAIN) {
            intent.getStringExtra(Alarms.OPEN_EVENT)?.takeIf { it.length==36 }?.let { detail(it,Page.LIST) }
        }
    }

    private fun write(block:suspend ()->Unit) {
        if(writing || busy.isNotEmpty())return
        writing=true;flash=""
        viewModelScope.launch {
            try { block() }
            catch(e:CancellationException){ throw e }
            catch(e:Exception){ flash=(e as? Issue)?.userMessage ?: "保存失败，请检查设备空间后重试" }
            finally { writing=false }
        }
    }
    fun discard(d:Draft)=write {
        persist()
        repo.discard(d.id)
        if(active?.id==d.id){clearEditor();page=editorFrom}
        flash="草稿已删除"
    }
    private fun alarms(a:Activity):String {
        val at=Alarms.trigger(a.fields)
        return runCatching {
            Alarms.cancel(app,a.id)
            Alarms.schedule(app,a)
            when {
                a.fields.reminderMinutes<0->""
                at==null->"。待定或取消时暂停提醒"
                at<=System.currentTimeMillis()->"。提醒时刻已过"
                !app.settings.remindersEnabled()->"。应用提醒已关闭"
                !Alarms.systemEnabled(app)->"。通知权限未开启"
                else->"。已安排提醒"
            }
        }.getOrDefault("。请在系统设置中核对提醒权限")
    }
    fun commit(expected:Draft)=write {
        val d=active ?: throw Issue("请重新打开草稿")
        requireValid(d==expected,"草稿已经改变，请重新核对")
        persist(d)
        val saved=saveUseCase(d)
        active=d.copy(state=d.state.copy(step=Step.Saved))
        app.ai.clear()
        if(editorFrom!=Page.DETAIL)origin=if(editorFrom==Page.MONTH)Page.MONTH else Page.LIST
        clearEditor()
        focusId.value=saved.id
        page=if(!d.updating && repo.guideNow().pendingActivityId==saved.id)Page.LIST else Page.DETAIL
        query="";scope=Scope.ALL
        flash=(if(d.updating)"已更新到第 ${saved.revision} 版" else "活动已保存")+alarms(saved)
    }
    fun undo(a:Activity,p:Patch)=write {
        val result=repo.revert(a.id,p.id,a.revision)
        app.ai.clear()
        flash="已撤销第 ${p.revision} 版，保留后续独立修改"+alarms(result)
    }
    fun remove(a:Activity)=write {
        persist()
        repo.remove(a.id,a.revision)
        runCatching { Alarms.cancel(app,a.id) }
        app.ai.clear()
        page=Page.LIST;focusId.value=""
        flash="活动与相关记录已删除"
    }
    fun storeConfig(value:ClientConfig,token:String,forget:Boolean,done:()->Unit)=write {
        val before=hasKey
        withContext(Dispatchers.IO){ app.settings.save(value,token,forget) }
        app.ai.clear()
        config=value;hasKey=app.settings.hasToken();done()
        cloudGuideDone=app.settings.cloudGuideDone()
        skipCloudConfirmation=app.settings.skipCloudConfirmation()
        flash=when{
            before && !hasKey && !forget -> "接口已变，旧密钥已移除"
            value.cloud && !hasKey -> "已保存设置。云端处理还需填写密钥"
            else->"设置已保存"
        }
        if(cloudFromDraft && value.cloud && cloudGuideDone && hasKey) {
            cloudFromDraft=false
            page=Page.EDITOR
        }
    }
    fun setCloudConfirmation(enabled:Boolean)=write {
        withContext(Dispatchers.IO){app.settings.setSkipCloudConfirmation(!enabled)}
        skipCloudConfirmation=!enabled
        flash=if(enabled)"已恢复每次发送前确认" else "已关闭当前接口的逐次发送确认"
    }
    fun updateRemindersEnabled(enabled:Boolean)=write {
        withContext(Dispatchers.IO){app.settings.setRemindersEnabled(enabled)}
        remindersEnabled=enabled
        withContext(Dispatchers.IO){Alarms.reschedule(app)}
        permissionEpoch++
        flash=if(enabled)"应用提醒已开启" else "应用提醒已关闭"
    }
    fun checkForUpdates(currentVersion:String) {
        if(updateStatus==UpdateStatus.Checking)return
        updateStatus=UpdateStatus.Checking
        viewModelScope.launch {
            try {
                val release=app.updates.check(currentVersion)
                updateStatus=if(release==null)UpdateStatus.Current else UpdateStatus.Available(release)
            } catch(e:CancellationException) {throw e}
            catch(e:Issue) {updateStatus=UpdateStatus.Failed(e.userMessage)}
            catch(e:Exception) {updateStatus=UpdateStatus.Failed("检查更新失败，请稍后重试")}
        }
    }
    fun refreshReminders(){
        permissionEpoch++
        app.worker.launch { Alarms.reschedule(app) }
    }
}
