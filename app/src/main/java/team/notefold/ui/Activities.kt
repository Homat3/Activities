package team.notefold.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import team.notefold.*
import team.notefold.domain.*
import java.time.*
import java.time.temporal.ChronoUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable fun PaperArt(modifier:Modifier){
    Canvas(modifier) {
        val r=size.minDimension/150f
        scale(r,r,pivot=Offset.Zero){
            val orange=Color(0xffFFAE73)
            drawCircle(Color(0xff5961D5),64f,Offset(82f,78f))
            rotate(15f,pivot=Offset(77f,74f)){
                drawRoundRect(Color(0xffACAFFF),Offset(39f,25f),Size(96f,101f),CornerRadius(14f))
                drawRoundRect(Color(0xffE4E6FF),Offset(42f,25f),Size(93f,91f),CornerRadius(14f))
            }
            rotate(-10f,pivot=Offset(65f,80f)){
                drawRoundRect(White,Offset(20f,32f),Size(99f,99f),CornerRadius(15f))
                drawRoundRect(orange,Offset(20f,32f),Size(99f,26f),CornerRadius(13f))
                drawRect(orange,Offset(20f,47f),Size(99f,12f))
                for(x in listOf(42f,94f))drawLine(Ink,Offset(x,24f),Offset(x,43f),7f,StrokeCap.Round)
                for(i in 0..2)for(j in 0..3){
                    val x=34f+j*20f;val y=70f+i*17f
                    drawRoundRect(if(j==1 && i==1)Blue else Color(0xffD5D9F5),Offset(x,y),Size(12f,10f),CornerRadius(3f))
                }
            }
            drawCircle(Color(0xffB7F2CB),23f,Offset(114f,112f))
            val path=Path().apply { moveTo(103f,112f);lineTo(111f,120f);lineTo(125f,104f) }
            drawPath(path,Ink,style=Stroke(5.4f,cap=StrokeCap.Round,join=StrokeJoin.Round))
            drawCircle(orange,4f,Offset(19f,123f))
            drawCircle(White,3f,Offset(134f,21f))
            for (point in listOf(Offset(12f,21f),Offset(139f,69f))) {
                drawLine(White,point-Offset(6f,0f),point+Offset(6f,0f),2.5f,StrokeCap.Round)
                drawLine(White,point-Offset(0f,6f),point+Offset(0f,6f),2.5f,StrokeCap.Round)
            }
        }
    }
}
@Composable private fun Welcome(vm:NoteModel) {
    val today=LocalDate.now()
    Column(Modifier.fillMaxWidth().clip(Round).background(Brush.linearGradient(listOf(Color(0xff353DB8),Color(0xff545CDC))))
        .padding(horizontal=20.dp,vertical=19.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
        RowLine {
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(10.dp)){
                CopyText("${today.short()}  ${today.week()}",color=Color(0xffE0E2FF),size=14)
                CopyText("把通知收好，\n变更也记清。",size=23,bold=true,color=White)
            }
            PaperArt(Modifier.size(117.dp))
        }
        Button(onClick={vm.begin()},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),shape=Small,
            colors=ButtonDefaults.buttonColors(containerColor=White,contentColor=Blue)){
            Icon(Icons.Default.Add,null);Spacer(Modifier.width(5.dp));CopyText("录入第一份通知",color=Blue,bold=true)
        }
    }
}
@Composable private fun Search(vm:NoteModel){
    val keyboard=LocalSoftwareKeyboardController.current
    OutlinedTextField(vm.query,{ vm.query=it.take(150) },Modifier.fillMaxWidth().testTag("search"),
        placeholder={CopyText("搜索活动、地点和源文",color=Sub,size=14)},
        leadingIcon={Icon(Icons.Default.Search,null,tint=Sub)},
        trailingIcon={if(vm.query.isNotEmpty()) IconButton(onClick={vm.query=""}){Icon(Icons.Default.Close,"清空搜索")}},
        singleLine=true,shape=Small,keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),
        keyboardActions=KeyboardActions(onSearch={keyboard?.hide()}),
        colors=OutlinedTextFieldDefaults.colors(unfocusedContainerColor=White,focusedContainerColor=White,unfocusedBorderColor=Border))
}
@Composable fun StatusTag(f:Fields) {
    when(f.status){
        Status.SCHEDULED->if(f.aboutMe==true) Badge("与我有关",Mint,Good) else Badge("仅记录",Back,Sub)
        Status.TENTATIVE->Badge("待定",Peach,Warm)
        Status.CANCELLED->Badge("已取消",Rose,Bad)
    }
}
@Composable fun EventCard(a:Activity,highlight:Boolean=false,dismiss:()->Unit={},click:()->Unit) {
    val f=a.fields
    val dt=dateOrNull(f.time) ?:return
    val days=ChronoUnit.DAYS.between(LocalDate.now(),dt)
    val outline=if(highlight) {
        val transition=rememberInfiniteTransition(label="guide-highlight")
        transition.animateFloat(.25f,1f,infiniteRepeatable(tween(1000),RepeatMode.Reverse),label="guide-alpha").value
    } else 0f
    Panel(Modifier.testTag("event-${a.id}").border(if(highlight)2.dp else 0.dp,Blue.copy(alpha=outline),Round).clickable(onClick=click)){
        if(highlight) {
            GuideHint("点击这场活动进入详情，之后可以添加补文继续更新。")
            TextLink("关闭提示",click=dismiss)
        }
        RowLine {
            val bg=if(days==0L)Blue else Soft
            Column(Modifier.width(60.dp).clip(Small).background(bg).padding(vertical=7.dp),
                horizontalAlignment=Alignment.CenterHorizontally) {
                CopyText("${dt.monthValue} 月",color=if(days==0L)White else Blue,size=12,bold=true)
                CopyText(dt.dayOfMonth.toString().padStart(2,'0'),color=if(days==0L)White else Blue,size=23,bold=true)
            }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                CopyText(f.title,size=17,bold=true,lines=2)
                val distance=when(days){0L->"今天";1L->"明天";2L->"后天";else-> if(dt.year!=LocalDate.now().year)"${dt.year} 年" else dt.week()}
                CopyText("$distance   ${f.period}",size=14,color=if(days<0)Sub else Blue,bold=true)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Sub)
        }
        RowLine {
            Icon(Icons.Default.LocationOn,null,Modifier.size(17.dp),tint=Sub)
            CopyText(f.place,Modifier.weight(1f),Sub,14,lines=2)
        }
        RowLine{
            Icon(Icons.Default.Person,null,Modifier.size(17.dp),tint=Sub)
            CopyText(f.people,Modifier.weight(1f),Sub,14,lines=1)
            if(f.reminderMinutes>=0 && f.status==Status.SCHEDULED)Icon(Icons.Default.Notifications,"有提醒",Modifier.size(17.dp),tint=Blue)
        }
        HorizontalDivider(color=Border)
        RowLine {
            StatusTag(f)
            if(f.status!=Status.SCHEDULED)Hint(if(f.aboutMe==true)"与我有关" else "仅记录")
            Spacer(Modifier.weight(1f))
            Hint(if(a.revision==1)"初始记录" else "已更新至第 ${a.revision} 版")
        }
    }
}
@Composable private fun EmptyExamples(vm:NoteModel) {
    Panel {
        RowLine { Badge("试一试",Peach,Warm); CopyText("城市漫步摄影课",Modifier.weight(1f),bold=true) }
        Hint("原通知安排在图书馆东厅。收到新通知后，检查只有地点改到了美术馆西厅。")
        RowLine {
            Secondary("试用完整源文",Modifier.weight(1f)){vm.begin(LocalNotice.example())}
            Secondary("体验连续追问",Modifier.weight(1f)){vm.begin(LocalNotice.example(ask=true))}
        }
    }
    Spacer(Modifier.height(12.dp))
    Panel {
        RowLine {
            Icon(Icons.Default.Edit,null,tint=Blue)
            CopyText("也可以自己填",Modifier.weight(1f),bold=true)
            TextLink("手动创建"){vm.begin(manual=true)}
        }
        Hint("支持粘贴、导入纯文本和识别图片。所有活动都要经过你核对后才保存。")
    }
}
@Composable fun ActivityList(vm:NoteModel,items:List<Activity>,drafts:List<Draft>){
    val query=vm.query
    val scope=vm.scope
    val guide by vm.guide.collectAsState()
    val pending=guide?.pendingActivityId
    val listState=rememberLazyListState()
    val filtered=if(items.size<120) remember(items,query,scope){vm.filter(items,query,scope)}
    else {
        // Keep larger searches off the UI thread. A new query cancels the previous delivery.
        var result by remember(items) { mutableStateOf<List<Activity>>(emptyList()) }
        LaunchedEffect(items,query,scope) {
            result=withContext(Dispatchers.Default){vm.filter(items,query,scope)}
        }
        result
    }
    LaunchedEffect(pending,filtered) {
        val index=filtered.indexOfFirst { it.id==pending }
        if(pending!=null && index>=0)listState.animateScrollToItem(index+4)
    }
    LazyColumn(Modifier.fillMaxSize().testTag("activityList"),state=listState,contentPadding=PaddingValues(start=18.dp,end=18.dp,top=6.dp,bottom=22.dp),
        verticalArrangement=Arrangement.spacedBy(13.dp)){
        if(items.isEmpty() && vm.query.isBlank() && vm.scope==Scope.ALL){
            if(guide?.baseDone==false)item{GuideHint("点击“新建”或“录入第一份通知”，从一份活动通知开始。")}
            item{Welcome(vm)}
            if(drafts.isNotEmpty())item {
                Panel(Modifier.clickable{vm.go(Page.DRAFTS)},Mint,14){
                    RowLine{CopyText("有 ${drafts.size} 份草稿待处理",Modifier.weight(1f),Good,14,true)
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Good)}
                }
            }
            item{EmptyExamples(vm)}
            item{Hint(if(vm.config.cloud)"云端模式已选，发送前会展示本次内容。" else "当前使用本机解析。可在设置中启用云端 AI。")}
        }else{
            if(guide?.baseDone==false)item{GuideHint("点击“新建”，从一份活动通知开始。")}
            item{Search(vm)}
            item{Strip{Scope.entries.forEach { s->Choice(s.caption,s==vm.scope){vm.scope=s} }}}
            item {
                RowLine {
                    CopyText("${filtered.size} 场活动",Modifier.weight(1f),size=17,bold=true)
                    TextLink("手动创建"){vm.begin(manual=true)}
                }
            }
            if(pending!=null)item {
                Panel(color=Soft) {
                    CopyText("活动已录入",color=Blue,bold=true)
                    Hint("点击高亮的活动进入详情，之后可以添加补文继续更新。")
                    RowLine {
                        if(filtered.none { it.id==pending })TextLink("显示全部活动"){vm.query="";vm.scope=Scope.ALL}
                        TextLink("关闭提示"){vm.dismissActivityGuide(pending)}
                    }
                }
            }
            if(filtered.isEmpty())item{
                Panel {Heading("没有符合条件的活动");Hint("试试其他关键词，或查看全部活动。")
                    TextLink("重置筛选"){vm.query="";vm.scope=Scope.ALL}}
            }
            items(filtered,key={it.id}) { a -> EventCard(a,highlight=a.id==pending,dismiss={vm.dismissActivityGuide(a.id)}){
                if(a.id==pending)vm.dismissActivityGuide(a.id)
                vm.detail(a.id)
            } }
            item{TextLink("从示例开始"){vm.begin(LocalNotice.example())}}
        }
    }
}

@Composable fun MonthPage(vm:NoteModel,items:List<Activity>){
    val month=vm.month
    val week=listOf("一","二","三","四","五","六","日")
    val first=month.atDay(1)
    val shift=first.dayOfWeek.value-1
    val byDay=remember(items){items.groupBy { it.fields.time }}
    val selected=byDay[vm.day.toString()].orEmpty().sortedBy { it.fields.timeStart }
    fun move(n:Long){
        vm.month=month.plusMonths(n)
        vm.day=vm.month.atDay(1)
    }
    LazyColumn(modifier=Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=18.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        item{
            Panel(inset=12) {
                RowLine {
                    IconButton(onClick={move(-1)}){Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft,"上个月")}
                    CopyText("${month.year} 年 ${month.monthValue} 月",Modifier.weight(1f),size=18,bold=true)
                    TextLink("今天"){vm.month=YearMonth.now();vm.day=LocalDate.now()}
                    IconButton(onClick={move(1)}){Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,"下个月")}
                }
                Row(Modifier.fillMaxWidth()){week.forEach { Box(Modifier.weight(1f),contentAlignment=Alignment.Center){Hint(it)} }}
                for(row in 0 until (shift+month.lengthOfMonth()+6)/7){
                    Row(Modifier.fillMaxWidth()) {
                        for(col in 0..6){
                            val number=row*7+col-shift+1
                            if(number !in 1..month.lengthOfMonth())Spacer(Modifier.weight(1f))
                            else {
                                val d=month.atDay(number)
                                val chosen=d==vm.day
                                val today=d==LocalDate.now()
                                val count=byDay[d.toString()].orEmpty().size
                                Column(Modifier.weight(1f).heightIn(min=40.dp).clip(Small)
                                    .background(if(chosen)Blue else if(today)Soft else White)
                                    .testTag("day-$d").clickable { vm.day=d }.padding(vertical=3.dp),
                                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center){
                                    CopyText(number.toString(),color=if(chosen)White else if(today)Blue else Ink,bold=chosen||today)
                                    Row(Modifier.height(6.dp),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                                        repeat(minOf(3,count)){ Box(Modifier.size(4.dp).clip(CircleShape)
                                            .background(if(chosen)White else Blue)) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        item{RowLine{CopyText("${vm.day.short()}  ${vm.day.week()}",Modifier.weight(1f),size=16,bold=true)
            TextLink("当天新建"){vm.begin(manual=true,forDay=vm.day)}}}
        if(selected.isEmpty())item{Panel{Hint("当天还没有活动")}}
        items(selected,key={it.id}){a-> EventCard(a){vm.detail(a.id)} }
    }
}
@Composable fun DraftPage(vm:NoteModel,items:List<Draft>){
    var remove by remember { mutableStateOf<Draft?>(null) }
    LazyColumn(Modifier.fillMaxSize(),contentPadding=PaddingValues(horizontal=18.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(12.dp)){
        if(items.isEmpty())item{ Panel { Heading("没有未完成的草稿");Hint("录入和追问时会自动保存在手机上，网络中断也能继续。")
            Solid("录入源文"){vm.begin()} } }
        items(items,key={it.id}) { d->
            Panel {
                RowLine {
                    Badge(stepLabel(d),if(d.step==Step.Failed)Peach else Soft,if(d.step==Step.Failed)Warm else Blue)
                    Hint(d.label,Modifier.weight(1f));Hint(stamp(d.updatedAt))
                }
                CopyText(d.candidate.title.ifBlank { d.text.lineSequence().firstOrNull().orEmpty().ifBlank { "未命名草稿" } },
                    bold=true,lines=2)
                val desc=d.state.error.ifBlank { d.state.messages.lastOrNull()?.content ?: d.text }
                if(desc.isNotBlank())CopyText(desc,color=Sub,size=14,lines=3)
                RowLine { TextLink("删除草稿",color=Bad){remove=d};Spacer(Modifier.weight(1f))
                    Secondary("继续处理"){vm.resume(d)} }
            }
        }
    }
    remove?.let { Confirm("删除草稿？","这份草稿和其中的答复将被移除。已保存的活动不受影响。","确认删除",{remove=null},true){vm.discard(it)} }
}
