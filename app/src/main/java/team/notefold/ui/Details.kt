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
import androidx.compose.ui.unit.dp
import team.notefold.*
import team.notefold.domain.*
import team.notefold.reminders.Alarms

@Composable fun DetailPage(vm:NoteModel,a:Activity,history:List<Patch>){
    val f=a.fields
    val ctx=LocalContext.current
    var remove by remember{mutableStateOf(false)}
    var showSource by remember{mutableStateOf(false)}
    var focus by remember{mutableStateOf<Key?>(null)}
    var undo by remember {mutableStateOf<Patch?>(null)}
    ScrollPage("detail-"+a.id+"-"+a.revision) {
        Panel(color=Blue,inset=20) {
            RowLine{
                Badge("第 ${a.revision} 版",White,Blue)
                CopyText(f.status.label,color=White,size=14,bold=true)
                Spacer(Modifier.weight(1f))
                CopyText(if(f.aboutMe==true)"与我有关" else "与我无关",color=White,size=14)
            }
            CopyText(f.title,color=White,size=23,bold=true)
            CopyText(longDay(f.time),color=White,size=15)
            CopyText(f.period,color=White,size=24,bold=true)
            RowLine{Icon(Icons.Default.LocationOn,null,Modifier.size(18.dp),tint=White);CopyText(f.place,color=White)}
            RowLine{Icon(Icons.Default.Person,null,Modifier.size(18.dp),tint=White);CopyText(f.people,color=White)}
        }
        Solid("添加补文",Modifier.fillMaxWidth(),Icons.Default.Add){vm.patch(a)}
        Panel {
            RowLine{
                Icon(Icons.Default.Notifications,null,tint=Blue)
                CopyText(Key.REMIND.show(f.reminderMinutes.toString()),Modifier.weight(1f),bold=true)
                TextLink("调整"){vm.patch(a,true)}
            }
            if(f.reminderMinutes>=0) {
                val due=Alarms.trigger(f)
                Hint(when {
                    due==null->"活动未确定，提醒暂停。"
                    due<=System.currentTimeMillis()->"本次提醒时刻已过。"
                    !Alarms.appEnabled(ctx)->"应用提醒已关闭，请在设置中开启。"
                    !Alarms.systemEnabled(ctx)->"系统通知未开启，请在设置中授权。"
                    else->"预计在 ${stamp(due)} 提醒，系统省电策略可能延后送达。"
                })
            }
        }
        Panel{
            Heading("字段依据")
            Hint("点开任一项，查看它来自哪份通知或哪次修改。")
            Key.remote.forEach { k->
                val p=history.firstOrNull { p-> p.changes.any { it.key==k } }
                Row(Modifier.fillMaxWidth().clip(Small).clickable { focus=k }.padding(vertical=8.dp),
                    verticalAlignment=Alignment.CenterVertically){
                    Hint(k.label,Modifier.width(71.dp))
                    CopyText(k.show(f[k]),Modifier.weight(1f).padding(end=7.dp),size=14,lines=2)
                    Badge(if(p!=null)"第 ${p.revision} 版" else
                        if(a.sourceText.isBlank() || k in a.adjusted)"人工" else "第 1 版")
                }
            }
        }
        Panel {
            RowLine{
                Heading("首次登记",Modifier.weight(1f))
                TextLink(if(showSource)"收起" else "查看源文"){showSource=!showSource}
            }
            Hint("${stamp(a.createdAt)}　${a.origin}")
            if(showSource){
                if(a.sourceText.isNotBlank()) SelectionContainer { CopyText(a.sourceText) }
                else Hint("手动新建的活动没有附带通知。")
                a.answers.forEach { m->Hint((if(m.role=="assistant")"问　" else "答　")+m.content) }
                if(a.sourceHash.isNotBlank()) Hint("源文指纹　"+a.sourceHash.take(16)+"…")
            }
        }
        Heading("变更记录  ${history.size}")
        if(history.isEmpty())Panel {Hint("还没有补文或手动修改。收到更正时可点“添加补文”。")}
        history.forEach { p->
            key(p.id) {
                Panel {
                    RowLine{Badge("第 ${p.revision} 版");CopyText(p.kind,Modifier.weight(1f),bold=true);Hint(stamp(p.processedAt))}
                    if(p.supplementText.isNotBlank())SelectionContainer { CopyText(p.supplementText,size=14) }
                    p.answers.forEach { m->Hint((if(m.role=="assistant")"问　" else "答　")+m.content) }
                    p.changes.forEach { change->HorizontalDivider(color=Border);ChangeLine(change) }
                    when {
                        p.reversesId!=null-> Hint("本次恢复也保留在记录中。")
                        history.any { it.reversesId==p.id }->Badge("已撤销",Back,Sub)
                        else->TextLink("撤销这次修改",color=Bad){undo=p}
                    }
                }
            }
        }
        Hint("最后更新　${stamp(a.updatedAt)}")
        TextLink("删除活动",color=Bad){remove=true}
    }
    if(remove) Confirm("删除这场活动？","将删除“${f.title}”、源文、所有补文和相关草稿，并取消系统提醒。删除后无法恢复。",
        "确认删除",{remove=false},true){vm.remove(a)}
    undo?.let { p->
        val message=try{
            val back=Changes.rollback(a,p,history).second
            back.joinToString("\n\n"){ c->"${c.key.label}　${c.key.show(c.before)} → ${c.key.show(c.after)}" }+
                "\n\n其他字段保留当前值。此次撤销会新增一条记录。"
        }catch(e:Issue){
            AlertDialog(onDismissRequest={undo=null},containerColor=White,title={Heading("这条记录需要核对")},
                text={CopyText(e.userMessage)},confirmButton={TextLink("知道了"){undo=null}})
            null
        }
        if(message!=null)Confirm("撤销第 ${p.revision} 版？",message,"确认撤销",{undo=null}){vm.undo(a,p)}
    }
    focus?.let { k->
        AlertDialog(onDismissRequest={focus=null},containerColor=White,
            title={Heading(k.label+"的依据")},text={Column(Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement=Arrangement.spacedBy(10.dp)){
                Badge("当前值");CopyText(k.show(f[k]),bold=true,size=17)
                val chain=history.filter { p-> p.changes.any { it.key==k } }
                for(p in chain){
                    HorizontalDivider(color=Border)
                    CopyText("第 ${p.revision} 版　${p.kind}",color=Blue,bold=true)
                    ChangeLine(p.changes.first { it.key==k })
                    if(p.supplementText.isNotBlank())SelectionContainer {Hint(p.supplementText)}
                }
                HorizontalDivider(color=Border)
                CopyText("第 1 版　首次登记",color=Blue,bold=true)
                if(k in a.adjusted || a.sourceText.isBlank())Hint("首次保存时由本人核对或填写。")
                if(a.sourceText.isNotBlank())SelectionContainer {CopyText(a.sourceText,size=14)}
                a.answers.filter { it.role=="user" }.forEach { Hint("补充　"+it.content) }
            }},confirmButton={TextLink("关闭"){focus=null}})
    }
}
