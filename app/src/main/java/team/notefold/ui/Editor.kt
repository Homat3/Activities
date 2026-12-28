package team.notefold.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.unit.dp
import team.notefold.*
import team.notefold.data.NetworkRules
import team.notefold.data.Prompts
import team.notefold.domain.*

@Composable fun Editor(vm:NoteModel,d:Draft,events:List<Activity>){
    val live=d.base?.let { base->events.firstOrNull { it.id==base.id } }
    if(d.step==Step.ReviewRequired) Review(vm,d,events,live)
    else InputFlow(vm,d,events,live)
}

@Composable fun SnapshotAlert(vm:NoteModel,d:Draft,live:Activity?){
    if(d.base!=null && live!=null && d.base.revision!=live.revision){
        val lost=Changes.conflicts(d,live)
        Panel(color=Peach) {
            CopyText("活动已从第 ${d.base.revision} 版更新到第 ${live.revision} 版",color=Warm,bold=true)
            val msg=if(lost.isEmpty())"请按最新记录重新核对。原补文会保留。" else
                "两次都改到了${lost.joinToString("、"){it.label}}。请重新核对新值。"
            CopyText(msg,color=Warm,size=14)
            TextLink("载入最新版本"){vm.refreshSnapshot(live)}
        }
    }
}

@Composable private fun InputFlow(vm:NoteModel,d:Draft,items:List<Activity>,live:Activity?){
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    val clip=LocalClipboardManager.current
    val guide by vm.guide.collectAsState()
    var consent by remember(d.id) { mutableStateOf(false) }
    var replacing by remember(d.id) { mutableStateOf<Pair<Uri,Boolean>?>(null) }
    var sample by remember { mutableStateOf<String?>(null) }
    var move by remember { mutableStateOf(false) }
    val textFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri->
        if(uri!=null)if(d.text.isNotBlank())replacing=uri to false else vm.importFile(uri,false)
    }
    val imageFile=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {uri->
        if(uri!=null)if(d.text.isNotBlank())replacing=uri to true else vm.importFile(uri,true)
    }
    fun hide(){keyboard?.hide();focus.clearFocus()}
    fun set(value:String){
        if(d.text.isNotEmpty() && d.text!=value)sample=value else vm.replaceText(value)
    }
    fun submit(useCloud:Boolean) {
        hide()
        when {
            d.waiting && d.state.reply.isBlank()->vm.flash="请先回复当前问题"
            d.text.isBlank()->vm.flash="请先输入源文或补文"
            useCloud && !vm.hasKey->vm.flash="尚未设置密钥。可先存草稿，在设置中补充密钥，或直接用本机解析"
            useCloud && !vm.skipCloudConfirmation->consent=true
            useCloud->vm.process(true,d.id)
            else->vm.process(false,d.id)
        }
    }
    ScrollPage(d.id+"-"+d.step.name+"-"+d.state.messages.size){
        when {
            d.waiting && guide?.questionDone==false ->
                GuideHint("阅读问题，填写或选择答复，再点击“提交补充”。")
            d.kind==FlowKind.SUPPLEMENT && guide?.supplementDone==false ->
                GuideHint("粘贴补充或更正通知，整理后核对变更并确认更新。")
            d.kind==FlowKind.SOURCE && guide?.baseDone==false ->
                GuideHint("录入或粘贴通知源文，然后点击“生成活动草稿”。")
        }
        SnapshotAlert(vm,d,live)
        if(d.base!=null) {
            Panel(color=Soft,inset=14) {
                RowLine {
                    CopyText(d.base.fields.title,Modifier.weight(1f),Blue,16,true)
                    Badge("第 ${d.base.revision} 版",White,Blue)
                }
                Hint("${d.base.fields.time}   ${d.base.fields.period}\n${d.base.fields.place}   /   ${d.base.fields.people}")
            }
        }
        if(d.state.error.isNotBlank())Info(d.state.error,true)
        if(!d.waiting && d.step!=Step.Processing && d.state.messages.isEmpty()){
            RowLine{
                Heading(if(d.updating)"这次改了什么？" else "从一份通知开始",Modifier.weight(1f))
                if(!d.updating)TextLink("手动填写"){
                    vm.manualFromInput()
                }
            }
            Panel {
                RowLine{
                    Secondary("粘贴",Modifier.weight(1f)){
                        val text=runCatching { clip.getText()?.text }.getOrNull()
                        if(text.isNullOrBlank())vm.flash="剪贴板没有可用文字" else set(text)
                    }
                    Secondary("文本文件",Modifier.weight(1.23f)){
                        runCatching { textFile.launch(arrayOf("text/plain","text/markdown","text/*")) }
                            .onFailure {vm.flash="设备没有可用的文件选择器"}
                    }
                    Secondary("选图片",Modifier.weight(1.03f)){
                        runCatching { imageFile.launch(arrayOf("image/*")) }
                            .onFailure {vm.flash="设备没有可用的图片选择器"}
                    }
                }
                vm.picture?.let { image->
                    Image(image.asImageBitmap(),"所选通知图",Modifier.fillMaxWidth().heightIn(max=240.dp).clip(Small)
                        .background(Back),contentScale=ContentScale.Fit)
                    RowLine{
                        TextLink("移除图片"){vm.resetPhoto()}
                        Spacer(Modifier.weight(1f))
                        Secondary("识别图片文字"){vm.recognize()}
                    }
                    Hint("处理后仅保存文字，退出页面前请完成识别。")
                }
                d.comparison?.let { ReadingChoices(it,d.text,vm) }
                Input(if(d.updating)"补文原文" else "通知源文",d.text,hint=if(d.updating)"粘贴主办方的补充或更正通知" else "粘贴活动通知，或从上方导入",
                    min=5,max=10,tag="notice",edit=vm::replaceText)
                RowLine{
                    Hint("${d.text.length} / $MAX_INPUT",Modifier.weight(1f))
                    if(d.text.isNotBlank())TextLink("清空"){set("")}
                    TextLink("收起键盘"){hide()}
                }
            }
            if(!d.updating && items.isNotEmpty() && d.text.isNotBlank())TextLink("这是一份补文，选择已有活动"){move=true}
        } else {
            Panel {
                RowLine{
                    Heading(if(d.updating)"补文" else "源文",Modifier.weight(1f))
                    TextLink("重新编辑"){vm.inputAgain()}
                }
                CopyText(d.text,color=Sub,size=14,lines=4)
            }
            val q=d.state.messages.lastOrNull()
            if(d.waiting && q!=null){
                Panel {
                    Badge("第 ${(d.state.messages.size+1)/2} 次核对")
                    Heading(q.content)
                    if(q.requested==Key.MINE || q.content.contains("有关")) {
                        RowLine{
                            Choice("与我有关",d.state.reply=="与我有关",Modifier.weight(1f)){vm.reply("与我有关")}
                            Choice("与我无关",d.state.reply=="与我无关",Modifier.weight(1f)){vm.reply("与我无关")}
                        }
                        if(d.provider=="本机解析")TextLink("本机解析不准确？配置云端 AI"){vm.offerCloud()}
                    }
                    Input("我的补充",d.state.reply,hint="只补充与活动有关的信息",max=3,tag="answer",edit=vm::reply)
                    Hint("请勿填写联系方式、证件号码或账户密钥。")
                }
            }
        }
        if(d.step!=Step.Processing && d.comparison==null) {
            val caption=when {
                d.step==Step.Failed->"重新尝试"
                d.waiting->"提交补充"
                d.updating->"整理补文"
                else->"生成活动草稿"
            }
            val cloud=vm.config.cloud
            Solid(caption,Modifier.fillMaxWidth(),enabled=vm.busy.isEmpty() && d.text.isNotBlank() &&
                (!d.waiting || d.state.reply.isNotBlank())) {submit(cloud)}
            if(cloud){
                Hint("已选择 ${vm.config.model}。确认后发送通知文字和相关问答，图片留在本机。")
                Secondary("改用本机解析",Modifier.fillMaxWidth()){submit(false)}
            } else Hint("本机解析会按常见通知格式整理。需使用云端 AI 时，可在设置中开启。")
            if(d.text.isNotBlank())TextLink("转为手动核对"){vm.manualReview()}
            if(d.state.messages.size>1) {
                Panel {
                    CopyText("问答记录",bold=true)
                    d.state.messages.dropLast(if(d.waiting)1 else 0).forEach { m->
                        Hint((if(m.role=="assistant")"问　" else "答　")+m.content)
                    }
                }
                if(!d.waiting)TextLink("返回原文重新整理"){vm.inputAgain()}
            }
            if(d.state.messages.isEmpty()) {
                Panel {
                    CopyText("试用示例",bold=true)
                    if(d.updating) {
                        TextLink("加载地点变更"){set(LocalNotice.patchExample)}
                        TextLink("加载时间变更"){set("活动时间改为 14:00–16:00。地点不变。")}
                    } else{
                        TextLink("载入完整通知"){set(LocalNotice.example())}
                        TextLink("载入缺少信息的通知"){set(LocalNotice.example(ask=true))}
                    }
                }
            }
        }
    }
    if(consent) {
        var skipNext by remember { mutableStateOf(false) }
        val actual=runCatching { ConversationEngine().prepare(d) }.getOrNull()
        AlertDialog(onDismissRequest={consent=false},containerColor=White,title={Heading("确认本次发送")},
            text={Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                CopyText(NetworkRules.url(vm.config.endpoint).toString(),color=Blue,bold=true)
                Hint("模型 ${vm.config.model}，单次超时 ${vm.config.timeout} 秒，失败最多自动重试 ${vm.config.retries} 次。平台可能计费。")
                CopyText(if(d.updating)"将发送当前活动字段、补文、已有问答及模板偏好。" else "将发送通知文字、已有问答及模板偏好。")
                Hint("识别原图、历史补文和提醒设置留在手机上。请先移除个人隐私，平台按其政策处理所选材料。")
                if(actual!=null) SelectionContainer { Hint(Prompts.payload(actual)) }
                Hint(if(d.updating)vm.config.patchHint else vm.config.sourceHint)
                RowLine {
                    Checkbox(skipNext,{skipNext=it},Modifier.testTag("skipCloudConfirmation"))
                    CopyText("下次不再显示",Modifier.weight(1f))
                }
                Hint("勾选并同意后，向当前接口发送时将不再逐次确认。可在设置中恢复。")
            }},
            dismissButton={TextLink("暂不发送"){consent=false}},
            confirmButton={Solid("同意并发送"){consent=false;vm.process(true,d.id,skipNext)}})
    }
    replacing?.let { pair->Confirm("替换当前内容？","导入的新文件将用于本次整理。核对后再保存。","继续导入",{replacing=null}){
        vm.importFile(pair.first,pair.second)
    }}
    sample?.let { s-> Confirm(if(s.isBlank())"清空文字？" else "替换当前文字？","只影响这份未保存的草稿。","确认",{sample=null}){vm.replaceText(s)} }
    if(move)AlertDialog(onDismissRequest={move=false},containerColor=White,title={Heading("补充到哪场活动？")},
        text={Column(Modifier.verticalScroll(rememberScrollState())){
            Hint("原始通知草稿仍在草稿箱中。")
            items.forEach { a->TextLink("${a.fields.title}   ${a.fields.time}"){move=false;vm.patch(a,raw=d.text)} }
        }},confirmButton={TextLink("返回"){move=false}})
}
