package team.notefold.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import team.notefold.*
import team.notefold.domain.*
import team.notefold.reminders.Alarms

@Composable fun ChangeLine(c:Change) {
    Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(4.dp)){
        CopyText(c.key.label,size=14,bold=true)
        RowLine {
            CopyText(c.key.show(c.before),Modifier.weight(1f),Sub,14)
            CopyText("→",color=Sub,size=16)
            CopyText(c.key.show(c.after),Modifier.weight(1f),Good,14,true)
        }
        if(c.evidence.isNotBlank())Hint(c.evidence)
    }
}
@Composable private fun CandidateDiff(vm:NoteModel,d:Draft){
    val before=d.base?.fields ?:return
    val keys=Key.entries.filter { d.candidate[it]!=before[it] }
    val count=keys.count { it in d.selected }
    Panel {
        RowLine { Heading("这次改动",Modifier.weight(1f));Badge("采用 $count 项",Mint,Good) }
        if(keys.isEmpty()) Hint("当前内容和原活动一致，可在下方手动修改。")
        keys.forEach { k->
            val on=k in d.selected
            val evidence=if(k !in d.inferred || d.candidate[k]!=d.inferred[k])"人工核对"
                else Anchors.quote(k,d.candidate[k],d.lines())
            HorizontalDivider(color=Border)
            Row(verticalAlignment=Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { ChangeLine(Change(k,before[k],d.candidate[k],evidence.orEmpty())) }
                Checkbox(checked=on,onCheckedChange={vm.choose(k,it)},Modifier.testTag("adopt-${k.wire}"))
            }
            PatchGuard.concern(d,k)?.let { CopyText(it,color=Warm,size=13) }
            if(!on)Hint("保留原值。",color=Sub)
        }
        val unchanged=Key.remote.filter { it !in keys || it !in d.selected }
        if(unchanged.isNotEmpty())CopyText("保留　"+unchanged.joinToString("、"){it.label},
            Modifier.fillMaxWidth().clip(Small).background(Back).padding(12.dp),Sub,13)
    }
}

@Composable private fun FieldEditor(vm:NoteModel,d:Draft){
    val f=d.candidate
    @Composable fun edit(k:Key,hint:String="",modifier:Modifier=Modifier,lines:Int=1) {
        Input(k.label,f[k].orEmpty(),modifier,hint=hint,max=lines,tag=k.wire){vm.field(k,it)}
    }
    Panel {
        Heading(if(d.updating)"字段与修正" else "活动信息")
        if(d.updating)Hint("这里显示候选值。改动后会勾选相应字段，保存前可再次核对。")
        edit(Key.TITLE,"例如 城市漫步摄影课",lines=2)
        edit(Key.DAY,"YYYY-MM-DD")
        RowLine {
            edit(Key.START,"09:30",Modifier.weight(1f))
            edit(Key.END,"11:00",Modifier.weight(1f))
        }
        Hint("时刻可留空。只填日期时会保留日历标记，不设置提醒。")
        edit(Key.PLACE,"线下地点或线上会议室",lines=2)
        edit(Key.PEOPLE,"通知面向哪些人",lines=2)
        CopyText("与你有关吗？",size=14,bold=true)
        RowLine {
            Choice("与我有关",f.aboutMe==true,Modifier.weight(1f)){vm.field(Key.MINE,"true")}
            Choice("与我无关",f.aboutMe==false,Modifier.weight(1f)){vm.field(Key.MINE,"false")}
        }
        CopyText("活动状态",size=14,bold=true)
        RowLine { Status.entries.forEach { s->
            Choice(s.label,s==f.status,Modifier.weight(1f)){vm.field(Key.STATUS,s.name)}
        }}
    }
    Panel {
        RowLine{Icon(Icons.Default.Notifications,null,Modifier.size(20.dp),tint=Blue);Heading("系统提醒")}
        Strip {
            reminderChoices.forEach { n->
                Choice(Key.REMIND.show(n.toString()),f.reminderMinutes==n){vm.field(Key.REMIND,n.toString())}
            }
        }
        if(f.reminderMinutes>=0) {
            PermissionButton(vm)
            if(f.status!=Status.SCHEDULED)Hint("待定或取消时暂停提醒，恢复确定后重新安排。",color=Warm)
            else if(f.timeStart.isBlank())Hint("请先填写开始时间。",color=Warm)
            else Alarms.trigger(f)?.let { whenMs->
                Hint(if(whenMs<=System.currentTimeMillis())"提醒时刻已过，请调整活动时间或提醒选项。" else
                    "预计在 ${stamp(whenMs)} 提醒，采用设备本地时间。",color=if(whenMs<=System.currentTimeMillis())Warm else Good)
            }
        }else Hint("提醒由本人设置。活动变更后会按最新时刻重新安排。")
    }
}

@Composable fun Review(vm:NoteModel,d:Draft,items:List<Activity>,live:Activity?){
    val guide by vm.guide.collectAsState()
    var preview by remember(d.id){mutableStateOf<Draft?>(null)}
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    val similar=remember(d.candidate,d.text,items){
        if(d.updating)emptyList()else Duplicates.find(d.candidate,d.text,items)
    }
    val issue=try{SaveActivityUseCase.verifyDraft(d);null}catch(e:Issue){e.userMessage}
    val stale=d.updating && (live==null || d.base?.revision!=live.revision)
    fun show(){
        focus.clearFocus();keyboard?.hide()
        if(issue!=null){vm.flash=issue;return}
        if(stale){vm.flash="原活动已改变，请重新核对";return}
        preview=d
    }
    ScrollPage("review-"+d.id) {
        if(d.kind==FlowKind.SUPPLEMENT && guide?.supplementDone==false)
            GuideHint("核对本次变更，选择要采用的字段，预览后确认更新。")
        else if(!d.updating && guide?.baseDone==false)
            GuideHint("核对并修改活动信息，预览后确认保存。")
        SnapshotAlert(vm,d,live)
        if(d.updating && live==null)Info("未找到原活动，请回到列表重新选择。",true)
        if(d.updating) {
            val a=requireNotNull(d.base)
            CopyText("${a.fields.title}　/　第 ${a.revision} 版",color=Sub,bold=true)
            if(d.text.isNotBlank())Panel(color=Soft,inset=13) {
                CopyText("补文原文",color=Blue,size=13,bold=true)
                SelectionContainer {CopyText(d.text,color=Ink,size=14)}
            }
            val missed=SupplementReview.unresolved(d)
            if(missed.isNotEmpty())Panel(color=Peach) {
                CopyText("原文还有不同的说法",color=Warm,bold=true)
                Hint("本机读到的内容与云端结果不同。请核对原句，点选后才填入。",color=Warm)
                missed.forEach { option->
                    HorizontalDivider(color=Border)
                    CopyText(option.key.label+"　"+option.key.show(option.value),bold=true,size=15)
                    Hint(option.quote,color=Warm)
                    TextLink("填入"+option.key.label){vm.field(option.key,option.value)}
                }
            }
            CandidateDiff(vm,d)
        } else {
            Panel(color=Soft,inset=14) {
                RowLine {
                    Badge(d.provider.ifBlank { "手动创建" }.take(28),White,Blue)
                    if(d.state.messages.isNotEmpty())Hint("已补充 ${d.state.messages.count { it.role=="user" }} 次")
                }
                CopyText("请核对日期、地点和个人相关性，保存后才会加入月历。",color=Blue,size=14)
            }
        }
        if(similar.isNotEmpty()){
            Panel(color=Peach) {
                CopyText("可能是同一场活动",color=Warm,bold=true)
                similar.forEach { s ->
                    CopyText("${s.item.fields.title}　${s.item.fields.time}",bold=true,size=14)
                    Hint(s.reason,color=Warm)
                    if(d.text.isNotBlank())TextLink("将这段文字作为它的补文"){vm.patch(s.item,raw=d.text)}
                }
                Hint("仍可选择另存。转作补文会保留当前草稿。",color=Warm)
            }
        }
        if(d.guided && issue==null)Solid(if(d.updating)"预览最终变更" else "查看保存预览",Modifier.fillMaxWidth(),enabled=!stale){show()}
        FieldEditor(vm,d)
        if(!d.updating && d.text.isNotBlank()){
            Panel {
                Heading("核对源文")
                SelectionContainer {CopyText(d.text,size=14)}
                d.state.messages.filter { it.role=="user" }.forEach {Hint("答复　"+it.content)}
            }
        }
        if(issue!=null)Info(issue,true)
        if(d.provider=="本机解析")TextLink("本机解析不准确？配置云端 AI"){vm.offerCloud()}
        if(d.guided && vm.config.cloud && vm.hasKey)TextLink("用云端重新整理"){vm.prepareCloudRetry()}
        Solid(if(d.updating)"核对并更新" else "核对并保存",Modifier.fillMaxWidth().testTag("reviewSubmit"),Icons.Default.Check,enabled=!stale){show()}
        if(d.guided)TextLink("重新编辑通知"){vm.inputAgain()}
        Spacer(Modifier.height(12.dp))
    }
    preview?.let { expected->
        val f=expected.merged()
        AlertDialog(onDismissRequest={preview=null},containerColor=White,
            title={Heading(if(expected.updating)"将更新 ${Changes.forDraft(expected).size} 项" else "确认这份活动")},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
                if(similar.isNotEmpty())Info("已有相似活动，继续保存将建立一条新记录。",true)
                if(expected.updating) {
                    CopyText(expected.base?.fields?.title.orEmpty(),bold=true)
                    Changes.forDraft(expected).forEach { c->HorizontalDivider(color=Border);ChangeLine(c) }
                    val pending=SupplementReview.unresolved(expected)
                    if(pending.isNotEmpty())Info("原文另有说法的字段　"+pending.joinToString("、"){it.key.label}+"。请按上方清单确认。",true)
                    Hint("仅更新上面列出的字段。其他信息保持原值，可在详情页查看和撤销。")
                } else {
                    Key.entries.forEach { k->
                        Row(Modifier.fillMaxWidth()) {
                            Hint(k.label,Modifier.width(80.dp))
                            CopyText(k.show(f[k]),Modifier.weight(1f),size=15,bold=true)
                        }
                    }
                }
                if(f.status==Status.CANCELLED)Info("此活动将标记为已取消，系统提醒会暂停。",true)
                if(f.reminderMinutes>=0)Hint("系统将根据最终时间重新计算提醒。")
            }},
            dismissButton={TextLink("继续修改"){preview=null}},
            confirmButton={Solid(when{
                expected.updating->"确认更新";similar.isNotEmpty()->"仍然另存";else->"确认保存"
            }){preview=null;vm.commit(expected)}})
    }
}
