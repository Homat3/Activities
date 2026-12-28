package team.notefold.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import team.notefold.*
import team.notefold.R
import team.notefold.domain.*
import team.notefold.reminders.Alarms
import java.time.*
import java.time.format.DateTimeFormatter

val Ink=Color(0xff171D36)
val Sub=Color(0xff56617B)
val Soft=Color(0xffEEF0FD)
val Border=Color(0xffDFE3EF)
val Blue=Color(0xff404AC5)
val Back=Color(0xffF5F6FA)
val Good=Color(0xff116553)
val Mint=Color(0xffE0F4ED)
val Warm=Color(0xff914016)
val Peach=Color(0xffFFF0DF)
val Bad=Color(0xffAD3138)
val Rose=Color(0xffFDE9E8)
val Cream=Color(0xffFAF8FC)
val Round=RoundedCornerShape(20.dp)
val Small=RoundedCornerShape(13.dp)
val Sem=FontWeight.SemiBold
val White=Color.White

fun LocalDate.short():String="${monthValue} 月 ${dayOfMonth} 日"
fun LocalDate.week():String="周"+"一二三四五六日"[dayOfWeek.value-1]
fun longDay(s:String):String=dateOrNull(s)?.let { "${it.year} 年 ${it.short()}  ${it.week()}" } ?: s
fun stamp(t:Long):String=Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("MM-dd HH:mm"))
fun stepLabel(d:Draft)=when(d.step) {
    Step.Idle->"待整理";Step.Processing->"处理中";Step.Failed->"可重试"
    Step.AwaitingUserInput->"待答复";Step.ReviewRequired->"待核对";Step.Saved->"已保存"
}
@Composable fun CopyText(t:String,modifier:Modifier=Modifier,color:Color=Ink,size:Int=15,bold:Boolean=false,lines:Int=Int.MAX_VALUE) {
    Text(t,modifier,color=color,fontSize=size.sp,lineHeight=(size*1.47f).sp,
        fontWeight=if(bold)Sem else FontWeight.Normal,maxLines=lines,overflow=TextOverflow.Ellipsis)
}
@Composable fun Hint(t:String,modifier:Modifier=Modifier,color:Color=Sub)=CopyText(t,modifier,color,13)
@Composable fun Heading(t:String,modifier:Modifier=Modifier)=CopyText(t,modifier,size=18,bold=true)
@Composable fun TextLink(t:String,modifier:Modifier=Modifier,color:Color=Blue,click:()->Unit) {
    TextButton(onClick=click,modifier=modifier.heightIn(min=42.dp),contentPadding=PaddingValues(horizontal=9.dp,vertical=6.dp)){
        CopyText(t,color=color,size=14,bold=true)
    }
}
@Composable fun Solid(t:String,modifier:Modifier=Modifier,icon:ImageVector?=null,enabled:Boolean=true,color:Color=Blue,click:()->Unit){
    Button(onClick=click,modifier=modifier.heightIn(min=49.dp),enabled=enabled,shape=Small,
        colors=ButtonDefaults.buttonColors(containerColor=color,contentColor=White),
        contentPadding=PaddingValues(horizontal=14.dp,vertical=10.dp)){
        if(icon!=null){Icon(icon,null,Modifier.size(20.dp));Spacer(Modifier.width(5.dp))}
        Text(t,fontSize=15.sp,fontWeight=Sem)
    }
}
@Composable fun Secondary(t:String,modifier:Modifier=Modifier,icon:ImageVector?=null,enabled:Boolean=true,click:()->Unit){
    OutlinedButton(onClick=click,modifier=modifier.heightIn(min=46.dp),enabled=enabled,shape=Small,
        colors=ButtonDefaults.outlinedButtonColors(containerColor=White,contentColor=Blue),
        border=BorderStroke(1.dp,Border),contentPadding=PaddingValues(horizontal=10.dp,vertical=8.dp)){
        if(icon!=null){Icon(icon,null,Modifier.size(18.dp));Spacer(Modifier.width(5.dp))}
        Text(t,fontWeight=Sem,fontSize=14.sp)
    }
}
@Composable fun Panel(modifier:Modifier=Modifier,color:Color=White,inset:Int=16,body:@Composable ColumnScope.()->Unit){
    Column(modifier.fillMaxWidth().clip(Round).background(color).padding(inset.dp),
        verticalArrangement=Arrangement.spacedBy(10.dp),content=body)
}
@Composable fun Badge(t:String,bg:Color=Soft,fg:Color=Blue,modifier:Modifier=Modifier) {
    CopyText(t,modifier.clip(RoundedCornerShape(8.dp)).background(bg).padding(horizontal=9.dp,vertical=4.dp),
        fg,12,true,1)
}
@Composable fun Choice(t:String,on:Boolean,modifier:Modifier=Modifier,action:()->Unit){
    Box(modifier.heightIn(min=42.dp).clip(Small).background(if(on)Blue else White)
        .border(1.dp,if(on)Blue else Border,Small)
        .semantics { selected=on }.clickable(onClick=action)
        .padding(horizontal=12.dp,vertical=9.dp),contentAlignment=Alignment.Center){
        CopyText(t,color=if(on)White else Sub,size=14,bold=on,lines=1)
    }
}
@Composable fun Strip(content:@Composable RowScope.()->Unit){
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp),
        verticalAlignment=Alignment.CenterVertically,content=content)
}
@Composable fun RowLine(content:@Composable RowScope.()->Unit) {
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp),content=content)
}
@Composable fun Info(t:String,warning:Boolean=false){
    CopyText(t,Modifier.fillMaxWidth().clip(Small).background(if(warning)Peach else Soft).padding(13.dp),if(warning)Warm else Blue,14)
}
@Composable fun GuideHint(t:String) {
    Column(Modifier.fillMaxWidth().clip(Small).background(Soft).padding(13.dp)
        .semantics { liveRegion=LiveRegionMode.Polite }) {
        CopyText("使用指引",color=Blue,size=13,bold=true)
        CopyText(t,color=Ink,size=14)
    }
}
@Composable fun Input(label:String,value:String,modifier:Modifier=Modifier,hint:String="",min:Int=1,max:Int=1,tag:String=label,
                      type:KeyboardType=KeyboardType.Text,secure:Boolean=false,edit:(String)->Unit){
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    OutlinedTextField(value,edit,modifier.fillMaxWidth().testTag(tag),
        label=if(label.isNotEmpty())({ Text(label,maxLines=1,fontSize=14.sp) })else null,
        placeholder=if(hint.isNotEmpty())({ Text(hint,fontSize=14.sp,color=Sub) })else null,
        singleLine=max==1,minLines=min,maxLines=max,shape=Small,
        visualTransformation=if(secure)PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=type,imeAction=if(max==1)ImeAction.Done else ImeAction.Default,autoCorrectEnabled=false),
        keyboardActions=KeyboardActions(onDone={keyboard?.hide();focus.clearFocus()}),
        textStyle=LocalTextStyle.current.copy(fontSize=16.sp,lineHeight=24.sp,color=Ink),
        colors=OutlinedTextFieldDefaults.colors(unfocusedBorderColor=Color(0xffBBC1D5),
            focusedBorderColor=Blue,focusedContainerColor=White,unfocusedContainerColor=White,unfocusedLabelColor=Sub))
}
@Composable fun Confirm(title:String,message:String,yes:String,close:()->Unit,danger:Boolean=false,ok:()->Unit){
    AlertDialog(onDismissRequest=close,containerColor=White,title={Heading(title)},
        text={Column(Modifier.verticalScroll(rememberScrollState())){CopyText(message)}},
        dismissButton={TextLink("返回",click=close)},
        confirmButton={Solid(yes,color=if(danger)Bad else Blue){close();ok()}})
}
@Composable fun ScrollPage(id:Any,body:@Composable ColumnScope.()->Unit){
    key(id) { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start=18.dp,end=18.dp,top=8.dp,bottom=32.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp),content=body) }
}
@Composable fun PermissionButton(vm:NoteModel){
    val context=LocalContext.current
    val launcher=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()){
        vm.refreshReminders()
        vm.flash=if(it)"已开启系统通知" else "通知未开启，活动仍可保存在本机"
    }
    val enabled=remember(vm.permissionEpoch){Alarms.enabled(context)}
    if(!vm.remindersEnabled)Hint("应用提醒已关闭，可在设置中开启。",color=Warm)
    else if(enabled)Hint("已允许系统通知。系统省电设置可能使提醒延后。",color=Good)
    else {
        Hint("提醒需要系统通知权限。未授权仍可保存活动。",color=Warm)
        Strip {
            if(android.os.Build.VERSION.SDK_INT>=33)TextLink("允许通知"){
                launcher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
            TextLink("系统通知设置"){
                runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)) }.onFailure { vm.flash="请在系统设置中开启通知" }
            }
        }
    }
}

@Composable fun NoteFold(vm:NoteModel) {
    val scheme=lightColorScheme(primary=Blue,onPrimary=White,surface=White,onSurface=Ink,background=Back,
        onBackground=Ink,outline=Border,secondary=Good,error=Bad,surfaceTint=White,primaryContainer=Soft)
    MaterialTheme(colorScheme=scheme){
        val events by vm.activities.collectAsStateWithLifecycle()
        val drafts by vm.drafts.collectAsStateWithLifecycle()
        val id by vm.focusId.collectAsStateWithLifecycle()
        val history by vm.history.collectAsStateWithLifecycle()
        val current=events.firstOrNull { it.id==id }
        val editor=vm.active
        val topLevel=vm.page!=Page.EDITOR && vm.page!=Page.DETAIL &&
            (vm.page!=Page.SETTINGS || vm.settingsSection==SettingsSection.HOME)
        val nav=listOf(Triple(Page.LIST,"活动",Icons.Default.Home),Triple(Page.MONTH,"月历",Icons.Default.DateRange),
            Triple(Page.DRAFTS,"草稿",Icons.Default.Edit),Triple(Page.SETTINGS,"设置",Icons.Default.Settings))
        var previousPage by remember { mutableStateOf(vm.page) }
        var navMove by remember { mutableStateOf<Pair<Page,Page>?>(null) }
        val page=vm.page
        val transition=remember(page) {
            val direction=if(navMove==(previousPage to page)) {
                if(nav.indexOfFirst { it.first==page }>nav.indexOfFirst { it.first==previousPage }) 1 else -1
            } else 0
            direction to Animatable(if(page==previousPage)1f else 0f)
        }
        SideEffect { previousPage=page;navMove=null }
        LaunchedEffect(page) { transition.second.animateTo(1f,tween(260,easing=FastOutSlowInEasing)) }
        BackHandler(enabled=vm.page!=Page.LIST || vm.busy.isNotEmpty() || vm.writing){ vm.back() }
        LaunchedEffect(vm.flash) {
            if(vm.flash.isNotBlank()){delay(6500);vm.flash=""}
        }
        Column(Modifier.fillMaxSize().background(Back).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()){
            Row(Modifier.fillMaxWidth().heightIn(min=65.dp).padding(horizontal=if(topLevel)18.dp else 7.dp),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                if(topLevel) Image(painterResource(R.drawable.ic_note),null,Modifier.size(33.dp))
                else IconButton(onClick=vm::back){Icon(Icons.AutoMirrored.Filled.ArrowBack,"返回",tint=Ink)}
                val heading=when(vm.page){
                    Page.LIST->"活动笺";Page.MONTH->"活动月历";Page.DRAFTS->"草稿箱"
                    Page.SETTINGS->when(vm.settingsSection) {
                        SettingsSection.HOME->"设置";SettingsSection.REMINDERS->"活动提醒"
                        SettingsSection.MODE->"通知整理方式";SettingsSection.CLOUD->"云端AI配置"
                        SettingsSection.ABOUT->"关于活动筏";SettingsSection.GUIDE->"使用引导"
                        SettingsSection.PRIVACY->"数据与隐私"
                    };Page.DETAIL->"活动详情"
                    Page.EDITOR->when(editor?.step) {
                        Step.ReviewRequired->if(editor.updating)"核对变更" else "核对活动"
                        Step.AwaitingUserInput ->"补充信息"
                        else->editor?.label.orEmpty()
                    }
                }
                CopyText(heading,Modifier.weight(1f),size=if(topLevel)23 else 20,bold=true,lines=1)
                when(vm.page) {
                    Page.LIST,Page.MONTH -> Solid("新建",icon=Icons.Default.Add){vm.begin()}
                    Page.DRAFTS -> Badge("${drafts.size} 份")
                    Page.EDITOR -> TextLink("存草稿"){vm.keepDraft()}
                    Page.DETAIL -> if(current!=null) TextLink("编辑"){vm.patch(current,true)}
                    Page.SETTINGS -> if(topLevel)Badge("Beta 0.9.0")
                }
            }
            if(vm.busy.isNotEmpty() || vm.writing) {
                Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=6.dp),verticalAlignment=Alignment.CenterVertically){
                    CircularProgressIndicator(Modifier.size(19.dp),strokeWidth=2.dp)
                    CopyText(vm.busy.ifBlank { "正在保存" },Modifier.weight(1f).padding(start=12.dp),Blue,14)
                    if(!vm.writing)TextLink("取消处理",click=vm::cancel)
                }
            }
            Box(Modifier.weight(1f)) {
                key(page) {
                    Box(Modifier.fillMaxSize().graphicsLayer {
                        val progress=transition.second.value
                        alpha=progress
                        if(transition.first!=0)translationX=size.width*transition.first*(1f-progress)
                        else {
                            scaleX=.94f+.06f*progress
                            scaleY=scaleX
                        }
                    }.testTag("pageTransition")) {
                        when(page) {
                            Page.LIST->ActivityList(vm,events)
                            Page.MONTH->MonthPage(vm,events)
                            Page.DRAFTS->DraftPage(vm,drafts)
                            Page.DETAIL->if(current!=null)DetailPage(vm,current,history.filter { it.activityId==id })
                                else ScrollPage("loading"){Info("正在读取活动。如已删除，请返回活动列表。")}
                            Page.EDITOR->if(editor!=null)Editor(vm,editor,events)
                            Page.SETTINGS->SettingsPage(vm)
                        }
                    }
                }
                if(vm.busy.isNotEmpty()||vm.writing)Box(Modifier.matchParentSize().background(Back.copy(alpha=.54f))
                    .clickable(interactionSource=remember { androidx.compose.foundation.interaction.MutableInteractionSource() },indication=null){})
                if(vm.flash.isNotBlank()) {
                    Row(Modifier.align(Alignment.TopCenter).fillMaxWidth().padding(horizontal=16.dp,vertical=4.dp)
                        .clip(Small).background(Ink.copy(alpha=.92f))
                        .clickable { vm.flash="" }.padding(horizontal=12.dp,vertical=9.dp)
                        .testTag("flashBanner").semantics { liveRegion=LiveRegionMode.Polite },
                        verticalAlignment=Alignment.CenterVertically){
                        CopyText(vm.flash,Modifier.weight(1f),White,14)
                        Icon(Icons.Default.Close,"关闭提示",Modifier.size(20.dp),tint=White)
                    }
                }
            }
            if(topLevel) {
                HorizontalDivider(color=Border)
                Row(Modifier.background(White).fillMaxWidth().padding(horizontal=9.dp,vertical=5.dp)){
                    nav.forEach { (p,t,i)->
                        val chosen=p==vm.page
                        Column(Modifier.weight(1f).clip(Small).semantics { selected=chosen }.clickable {
                            val from=vm.page
                            vm.go(p)
                            if(from!=p && vm.page==p)navMove=from to p
                        }
                            .padding(vertical=4.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                            Box(Modifier.clip(CircleShape).background(if(chosen)Soft else White)
                                .padding(horizontal=16.dp,vertical=4.dp)){
                                Icon(i,null,Modifier.size(23.dp),tint=if(chosen)Blue else Sub)
                                if(p==Page.DRAFTS && drafts.isNotEmpty()) Box(Modifier.size(7.dp).align(Alignment.TopEnd)
                                    .clip(CircleShape).background(Color(0xffF08343)))
                            }
                            CopyText(t,color=if(chosen)Blue else Sub,size=12,bold=chosen)
                        }
                    }
                }
            }
        }
        if(vm.cloudOffer) AlertDialog(
            onDismissRequest=vm::dismissCloudOffer,
            title={Heading("试试云端 AI？")},
            text={CopyText("本机解析可能不符合预期。可以配置云端 AI，或继续在本机修改和核对。云端发送遵循你选择的确认设置。")},
            dismissButton={TextLink("继续本机处理",click=vm::dismissCloudOffer)},
            confirmButton={Solid("配置云端 AI",click=vm::openCloudSettings)}
        )
    }
}
