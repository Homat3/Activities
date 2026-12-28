package team.notefold

import androidx.room.withTransaction
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import team.notefold.data.*
import team.notefold.domain.*

@RunWith(AndroidJUnit4::class)
class DeviceFlowTest {
    @get:Rule val rule=createAndroidComposeRule<MainActivity>()
    private val system=InstrumentationRegistry.getInstrumentation()
    private val app get()=system.targetContext.applicationContext as IsolatedApp
    private val vm get()=ViewModelProvider(rule.activity)[NoteModel::class.java]
    private val title="城市漫步摄影课"
    private val from="图书馆东厅"
    private val to="美术馆西厅"
    private val base=LocalNotice.example(LocalDate.now().plusDays(2))
    private fun seen(s:String,part:Boolean=false)=rule.onAllNodesWithText(s,substring=part)
        .fetchSemanticsNodes().isNotEmpty()
    private fun waitFor(s:String,part:Boolean=false){
        rule.waitUntil(12000){seen(s,part)}
    }
    private fun press(s:String,scroll:Boolean=true) {
        waitFor(s)
        val target=rule.onAllNodesWithText(s).onFirst()
        if(scroll)runCatching { target.performScrollTo() }
        target.performClick()
        rule.waitForIdle()
    }
    private fun field(tag:String,t:String) {
        val node=rule.onNodeWithTag(tag)
        runCatching{node.performScrollTo()}
        node.performTextReplacement(t)
        rule.waitForIdle()
        rule.runOnUiThread {
            val a=rule.activity
            a.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(a.window.decorView.windowToken,0)
        }
        rule.waitForIdle()
    }
    private fun shot(name:String) {
        rule.waitForIdle();Thread.sleep(300)
        val bitmap=system.uiAutomation.takeScreenshot() ?: error("No screenshot")
        File(app.filesDir,"shot-$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
        bitmap.recycle()
    }
    private fun closeBanner() {
        rule.waitForIdle()
        if(rule.onAllNodesWithContentDescription("关闭提示").fetchSemanticsNodes().isNotEmpty())
            rule.onNodeWithContentDescription("关闭提示").performClick()
    }
    @Before fun setup() {
        app.db.clearAllTables()
        app.ai.clear();app.forcedPatch=null;app.fakeDelay=0;app.rejectFirst=false;app.calls.set(0)
        app.updateResult=null;app.updateError=null
        app.settings.save(ClientConfig(),"",true)
        rule.runOnIdle { vm.go(Page.LIST);vm.query="";vm.scope=Scope.ALL }
        waitFor("录入第一份活动")
    }
    @After fun reset() {
        rule.runOnIdle { vm.cancel();vm.go(Page.LIST) }
        app.settings.save(ClientConfig(),"",true)
        app.getSharedPreferences("nf-test-prefs",0).edit().clear().commit()
        app.getSharedPreferences(app.sessionName,0).edit().clear().commit()
        app.ai.clear()
    }
    private fun openFirstSaved() {
        rule.waitUntil(12000){runBlocking {app.store.guideNow().pendingActivityId!=null}}
        val id=runBlocking {app.db.activities().all().single().id}
        assertTrue(runBlocking {app.store.guideNow().baseDone})
        assertEquals(id,runBlocking {app.store.guideNow().pendingActivityId})
        rule.waitUntil(12000){rule.onAllNodesWithTag("event-$id").fetchSemanticsNodes().isNotEmpty()}
        val card=rule.onNodeWithTag("event-$id")
        card.performScrollTo()
        card.performClick()
        waitFor("添加补文")
    }
    private fun enterExample(ask:Boolean=false){
        press("录入第一份活动",false)
        field("notice",if(ask) LocalNotice.example(ask=true) else base)
    }
    private fun create(){
        enterExample()
        press("生成活动草稿")
        waitFor("核对活动")
        press("查看保存预览");press("确认保存",false)
        openFirstSaved()
        closeBanner()
    }
    @Test fun emptyActivitiesShowsOnlyFirstNoticeCard() {
        rule.runOnIdle { vm.query="旧搜索";vm.scope=Scope.MINE }
        rule.onNodeWithText("录入第一份活动").assertIsDisplayed()
        rule.onNodeWithTag("activityList").onChildren().assertCountEquals(1)
        rule.onNodeWithText("使用指引").assertDoesNotExist()
        rule.onNodeWithText("当前使用本机解析。可在设置中启用云端 AI。").assertDoesNotExist()
        rule.onNodeWithText("云端模式已选，发送前会展示本次内容。").assertDoesNotExist()
        rule.onNodeWithText("试一试").assertDoesNotExist()
        rule.onNodeWithText("也可以自己填").assertDoesNotExist()
        press("录入第一份活动",false)
        waitFor("从一份通知开始")
        rule.onNodeWithText("手动填写").assertExists()
    }
    @Test fun pageTransitionsSlideForNavigationAndScaleForButtons() {
        rule.mainClock.autoAdvance=false
        try {
            rule.onNodeWithText("月历").performClick()
            rule.mainClock.advanceTimeBy(48)
            val slide=rule.onNodeWithTag("pageTransition").getUnclippedBoundsInRoot()
            rule.mainClock.advanceTimeBy(400)
            val settled=rule.onNodeWithTag("pageTransition").getUnclippedBoundsInRoot()
            assertTrue(slide.left.value>settled.left.value+5f)
            rule.onNodeWithText("活动").performClick()
            rule.mainClock.advanceTimeBy(48)
            val reverse=rule.onNodeWithTag("pageTransition").getUnclippedBoundsInRoot()
            rule.mainClock.advanceTimeBy(400)
            assertTrue(reverse.left.value<settled.left.value-5f)
            rule.onNodeWithText("月历").performClick()
            rule.mainClock.advanceTimeBy(400)
            rule.onNodeWithText("新建").performClick()
            rule.mainClock.advanceTimeBy(48)
            val scaled=rule.onNodeWithTag("pageTransition").getUnclippedBoundsInRoot()
            rule.mainClock.advanceTimeBy(400)
            val expanded=rule.onNodeWithTag("pageTransition").getUnclippedBoundsInRoot()
            assertTrue("scaled=$scaled expanded=$expanded",scaled.left.value>expanded.left.value+5f &&
                scaled.top.value>expanded.top.value+5f)
            rule.onNodeWithText("从一份通知开始").assertExists()
        } finally {
            rule.mainClock.autoAdvance=true
        }
    }
    @Test fun pasteOriginalAndReviewBeforeSaving() {
        shot("home")
        press("录入第一份活动",false)
        rule.runOnIdle {
            app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("sample",base))
        }
        press("粘贴")
        rule.onNodeWithTag("notice").assertTextContains(title,substring=true)
        shot("input")
        press("生成活动草稿");waitFor("核对活动")
        assertTrue(runBlocking { app.db.activities().all().isEmpty() })
        shot("review")
        field("place","艺术馆东厅")
        press("核对并保存");press("确认保存",false)
        openFirstSaved()
        assertEquals("艺术馆东厅",runBlocking { app.db.activities().all().single().place })
    }
    @Test fun followUpRecreateAndContinue(){
        enterExample(ask=true);press("生成活动草稿")
        waitFor("活动在哪里",true);shot("firstQuestion")
        assertFalse(runBlocking {app.store.guideNow().questionDone})
        field("answer","图书馆东厅")
        press("提交补充")
        waitFor("第 2 次核对");press("与我有关")
        rule.waitUntil(5000){runBlocking {app.store.guideNow().questionDone}}
        rule.activityRule.scenario.recreate()
        waitFor("第 2 次核对");shot("secondQuestion")
        rule.onNodeWithTag("answer").assertTextContains("与我有关")
        press("提交补充");waitFor("核对活动")
        rule.onNodeWithTag("place").assertTextContains(from)
        press("查看保存预览");press("确认保存",false);openFirstSaved()
        val entity=runBlocking{app.db.activities().all().single()}
        assertEquals(from,entity.place)
        assertTrue(entity.answers_json.contains("与我有关"))
    }
    @Test fun updateOneFieldInspectAndUndo(){
        create();shot("detail")
        assertFalse(runBlocking {app.store.guideNow().supplementDone})
        press("添加补文");press("加载地点变更");press("整理补文")
        waitFor("核对变更");waitFor(to)
        assertEquals(from,runBlocking{app.db.activities().all().single().place})
        shot("difference")
        rule.onNodeWithTag("adopt-place").performClick()
        waitFor("采用 0 项")
        rule.onNodeWithTag("adopt-place").performClick()
        press("预览最终变更");waitFor("确认更新");shot("confirm")
        press("确认更新",false);waitFor("添加补文");closeBanner()
        assertTrue(runBlocking {app.store.guideNow().supplementDone})
        val entity=runBlocking {app.db.activities().all().single()}
        assertEquals(to,entity.place)
        assertEquals("09:30",entity.time_start)
        assertEquals("摄影社全体成员",entity.people)
        waitFor("撤销这次修改")
        rule.onNodeWithText("撤销这次修改").performScrollTo()
        shot("history")
        press("撤销这次修改");press("确认撤销",false)
        rule.waitUntil(5000){runBlocking{app.db.activities().all().single().revision==3}}
        val restored=runBlocking{app.db.activities().all().single()}
        assertEquals(from,restored.place)
        assertEquals(2,runBlocking{app.db.activities().versions(restored.id).size})
    }
    @Test fun changingLargeSearchShowsOnlyLastQuery(){
        runBlocking {
            app.db.withTransaction {
                repeat(150) { i->
                    app.db.activities().create(ActivityEntity("test$i","课程 $i","2027-01-08","09:00","11:00",
                        if(i==78)"蓝色报告厅" else "旧教室","全体人员",true,"课程","",Status.SCHEDULED.name,1,1))
                }
            }
        }
        waitFor("150 场活动")
        field("search","课程 9")
        field("search","蓝色")
        waitFor("1 场活动");waitFor("课程 78")
        assertFalse(seen("课程 9"))
    }
    @Test fun searchFilterEmptyAndCalendar(){
        create();rule.onNodeWithContentDescription("返回").performClick()
        waitFor("1 场活动")
        field("search","不存在的安排")
        waitFor("没有符合条件的活动")
        press("重置筛选",false);waitFor(title)
        press("已取消",false);waitFor("没有符合条件的活动");press("重置筛选",false)
        field("search","摄影 东厅");waitFor(title);shot("list")
        press("月历",false);waitFor("当天新建")
        val target=LocalDate.now().plusDays(2)
        if(target.month!=LocalDate.now().month)rule.onNodeWithContentDescription("下个月").performClick()
        rule.onNodeWithTag("day-$target").performClick()
        waitFor(title);shot("month")
        press(title,false);waitFor("添加补文")
    }
    @Test fun manualCreateEditAndDelete(){
        press("录入第一份活动",false);press("手动填写",false);waitFor("核对活动")
        field("title","月末读书会");field("time","2027-01-15")
        field("place","校园书店");field("people","读书会成员")
        press("与我无关")
        press("核对并保存");press("确认保存",false);openFirstSaved()
        closeBanner();press("编辑",false)
        field("place","书店二层");press("核对并更新");press("确认更新",false)
        waitFor("添加补文");closeBanner()
        assertEquals("书店二层",runBlocking { app.db.activities().all().single().place })
        press("删除活动");press("确认删除",false)
        waitFor("录入第一份活动")
        assertTrue(runBlocking { app.db.activities().all().isEmpty() })
    }
    @Test fun duplicatePromptsBeforeSaving(){
        create()
        rule.onNodeWithContentDescription("返回").performClick()
        press("新建",false)
        field("notice",base)
        press("生成活动草稿");waitFor("可能是同一场活动")
        waitFor("源文相同")
        assertEquals(1,runBlocking { app.db.activities().all().size })
    }
    @Test fun draftsSurviveLeavingAndReopening(){
        press("新建",false)
        field("notice","城市音乐讲座")
        press("存草稿",false)
        rule.waitUntil(5000){vm.drafts.value.isNotEmpty()}
        rule.onNodeWithTag("activityList").onChildren().assertCountEquals(1)
        rule.onNodeWithText("草稿待处理",substring=true).assertDoesNotExist()
        press("草稿",false)
        waitFor("继续处理");press("继续处理",false)
        rule.onNodeWithTag("notice").assertTextContains("城市音乐讲座")
        press("存草稿",false)
        press("删除草稿",false);press("确认删除",false)
        waitFor("没有未完成的草稿")
    }
    private fun cloud(){
        rule.runOnIdle { vm.storeConfig(ClientConfig(cloud=true,endpoint="https://fixture.invalid"),UUID.randomUUID().toString(),false){} }
        val m=rule.runOnIdle {vm}
        rule.waitUntil(5000){m.hasKey && !m.writing}
        closeBanner()
    }
    @Test fun reconcileFieldsMissingFromTheRemoteCandidate(){
        create();cloud()
        app.forcedPatch=ModelReply(true,values=mapOf(Key.PLACE to "阶梯教室"))
        press("添加补文");field("notice","地点改为阶梯教室，活动时间改为 09:40–11:30。")
        press("整理补文");press("同意并发送",false);waitFor("核对变更")
        waitFor("填入开始时间");waitFor("填入结束时间")
        shot("reconcile")
        assertEquals("09:30",runBlocking { app.db.activities().all().single().time_start })
        press("填入开始时间");press("填入结束时间");waitFor("采用 3 项")
        press("预览最终变更");press("确认更新",false);waitFor("添加补文")
        val a=runBlocking {app.db.activities().all().single()}
        assertEquals("09:40",a.time_start);assertEquals("11:30",a.time_end)
        assertEquals("阶梯教室",a.place)
    }
    @Test fun remoteConfirmationTimeoutAndRetry(){
        cloud();app.rejectFirst=true
        enterExample();press("生成活动草稿")
        waitFor("确认本次发送");assertEquals(0,app.calls.get())
        press("暂不发送",false);assertEquals(0,app.calls.get())
        press("生成活动草稿");press("同意并发送",false)
        waitFor("请求超时",true)
        shot("retry")
        press("重新尝试");press("同意并发送",false);waitFor("核对活动")
        assertEquals(2,app.calls.get())
    }
    @Test fun cloudConfirmationPreferenceCanBeCancelledPersistedAndRestored(){
        cloud();app.rejectFirst=true
        enterExample();press("生成活动草稿")
        waitFor("确认本次发送")
        rule.onNodeWithTag("skipCloudConfirmation").performScrollTo().performClick()
        press("暂不发送",false)
        assertEquals(0,app.calls.get())
        assertFalse(app.settings.skipCloudConfirmation())
        press("生成活动草稿")
        rule.onNodeWithTag("skipCloudConfirmation").assertIsOff()
        rule.onNodeWithTag("skipCloudConfirmation").performScrollTo().performClick()
        press("同意并发送",false)
        waitFor("请求超时",true)
        assertTrue(app.settings.skipCloudConfirmation())
        rule.activityRule.scenario.recreate()
        waitFor("重新尝试")
        press("重新尝试")
        waitFor("核对活动")
        assertEquals(2,app.calls.get())
        rule.runOnIdle { vm.go(Page.SETTINGS) }
        press("通知整理方式")
        rule.onNodeWithTag("cloudConfirmation").performClick()
        waitFor("已恢复每次发送前确认")
        assertFalse(app.settings.skipCloudConfirmation())
        rule.runOnIdle { vm.go(Page.LIST) }
        enterExample();press("生成活动草稿")
        waitFor("确认本次发送")
        assertEquals(2,app.calls.get())
    }
    @Test fun cancelStopsProcessing(){
        cloud();app.fakeDelay=6000
        enterExample();press("生成活动草稿");press("同意并发送",false)
        waitFor("取消处理");press("取消处理",false);waitFor("已取消请求",true)
        assertTrue(runBlocking {app.db.activities().all().isEmpty()})
        press("改用本机解析")
        waitFor("核对活动")
    }
    @Test fun settingsPreventScreenshotsAndBlockMissingKey(){
        press("设置",false);press("通知整理方式");press("云端 AI");waitFor("云端处理还需填写密钥",true);closeBanner()
        rule.onNodeWithContentDescription("返回").performClick()
        press("云端AI配置")
        rule.onNodeWithTag("apiToken").assertExists()
        val secure=android.view.WindowManager.LayoutParams.FLAG_SECURE
        rule.runOnIdle {assertTrue(rule.activity.window.attributes.flags and secure!=0)}
        press("保存设置");waitFor("云端处理还需填写密钥",true);closeBanner()
        assertFalse(app.settings.cloudGuideDone())
        rule.onNodeWithContentDescription("返回").performClick()
        press("活动",false);waitFor("录入第一份活动")
        rule.runOnIdle {assertEquals(0,rule.activity.window.attributes.flags and secure)}
        enterExample();press("生成活动草稿");waitFor("尚未设置密钥",true)
        assertEquals(0,app.calls.get())
    }
    @Test fun cloudSetupReturnsToOriginalReviewWithoutSending() {
        enterExample();press("生成活动草稿");waitFor("核对活动")
        field("place","自行核对的地点")
        press("本机解析不准确？配置云端 AI")
        press("继续本机处理",false)
        rule.onNodeWithTag("place").assertTextContains("自行核对的地点")
        press("本机解析不准确？配置云端 AI");press("配置云端 AI",false)
        waitFor("API 地址")
        assertFalse(app.settings.cloudGuideDone())
        field("endpoint","https://fixture.invalid")
        field("apiToken","fixture-token")
        press("保存设置")
        waitFor("核对活动")
        rule.onNodeWithTag("place").assertTextContains("自行核对的地点")
        assertTrue(app.settings.cloudGuideDone())
        assertEquals(0,app.calls.get())
        press("用云端重新整理");press("生成活动草稿")
        waitFor("确认本次发送")
        assertEquals(0,app.calls.get())
        press("暂不发送",false)
    }
    @Test fun settingsSectionsAndReminderPreference() {
        press("设置",false)
        waitFor("活动提醒");waitFor("通知整理方式");waitFor("云端AI配置");waitFor("关于活动筏")
        rule.onNodeWithText("使用提示").assertDoesNotExist()
        val secure=android.view.WindowManager.LayoutParams.FLAG_SECURE
        rule.runOnIdle {assertEquals(0,rule.activity.window.attributes.flags and secure)}
        press("活动提醒")
        rule.onNodeWithTag("remindersEnabled").assertIsOn().performClick()
        waitFor("应用提醒已关闭")
        assertFalse(app.settings.remindersEnabled())
        assertFalse(team.notefold.reminders.Alarms.enabled(app))
        rule.onNodeWithText("系统通知设置").assertDoesNotExist()
        rule.activityRule.scenario.recreate()
        rule.runOnIdle { vm.go(Page.SETTINGS);vm.openSettings(SettingsSection.REMINDERS) }
        rule.onNodeWithTag("remindersEnabled").assertIsOff().performClick()
        waitFor("应用提醒已开启")
        assertTrue(app.settings.remindersEnabled())
        rule.onNodeWithContentDescription("返回").performClick()
        press("云端AI配置")
        waitFor("API 地址")
        rule.runOnIdle {assertTrue(rule.activity.window.attributes.flags and secure!=0)}
        rule.onNodeWithContentDescription("返回").performClick()
        rule.runOnIdle {assertEquals(0,rule.activity.window.attributes.flags and secure)}
        press("关于活动筏")
        waitFor("检查更新")
        press("使用引导");waitFor("在活动页点击",true)
        rule.onNodeWithContentDescription("返回").performClick()
        press("数据与隐私");waitFor("通知、答复、活动和草稿",true)
    }
    @Test fun settingsBannerOverlaysContentWithoutMovingIt() {
        press("设置",false);press("活动提醒")
        val toggle=rule.onNodeWithTag("remindersEnabled")
        val before=toggle.fetchSemanticsNode().boundsInRoot
        toggle.performClick()
        waitFor("应用提醒已关闭")
        val after=toggle.fetchSemanticsNode().boundsInRoot
        val banner=rule.onNodeWithTag("flashBanner").fetchSemanticsNode().boundsInRoot
        assertEquals(before,after)
        assertTrue(banner.top<after.bottom && banner.bottom>after.top)
        closeBanner()
        rule.onNodeWithTag("flashBanner").assertDoesNotExist()
        toggle.assertIsOff().performClick()
        waitFor("应用提醒已开启")
    }
    @Test fun updateCheckOnlyOffersDownloadForNewerRelease() {
        press("设置",false);press("关于活动筏")
        val version=rule.activity.packageManager.getPackageInfo(rule.activity.packageName,0).versionName
        val versionBottom=rule.onNodeWithText("版本 $version").fetchSemanticsNode().boundsInRoot.bottom
        val checkBounds=rule.onNodeWithText("检查更新").fetchSemanticsNode().boundsInRoot
        val guideTop=rule.onNodeWithText("使用引导").fetchSemanticsNode().boundsInRoot.top
        assertTrue(versionBottom<checkBounds.top && checkBounds.bottom<guideTop)
        press("检查更新")
        waitFor("当前已是最新版本。")
        rule.onNodeWithText("下载更新").assertDoesNotExist()
        app.updateResult=ReleaseUpdate("v0.9.1","https://github.com/Homat3/Activities/releases/tag/v0.9.1",false)
        press("检查更新")
        waitFor("发现新版本 v0.9.1")
        rule.onNodeWithText("下载更新").assertExists()
        app.updateError="检查更新失败，请检查网络后重试"
        press("检查更新")
        waitFor("检查更新失败，请检查网络后重试")
        rule.onNodeWithText("下载更新").assertDoesNotExist()
    }
    @Test fun localParseFailureOffersCloudWithoutCompletingGuides() {
        create()
        press("添加补文")
        rule.runOnIdle {vm.replaceText("活动名称：城市\u0001漫步摄影课")}
        press("整理补文")
        waitFor("试试云端 AI？")
        press("继续本机处理",false)
        waitFor("重新尝试")
        assertFalse(runBlocking {app.store.guideNow().supplementDone})
        assertFalse(runBlocking {app.store.guideNow().questionDone})
        assertFalse(app.settings.cloudGuideDone())
    }
    @Test fun activityHintCanBeDismissedAndStaysDismissed() {
        enterExample();press("生成活动草稿");waitFor("核对活动")
        press("查看保存预览");press("确认保存",false)
        rule.waitUntil(12000){runBlocking {app.store.guideNow().pendingActivityId!=null}}
        waitFor("点击这场活动进入详情",true)
        press("关闭提示")
        rule.waitUntil(5000){runBlocking {app.store.guideNow().pendingActivityId==null}}
        rule.activityRule.scenario.recreate()
        assertNull(runBlocking {app.store.guideNow().pendingActivityId})
    }

    @androidx.test.filters.SdkSuppress(minSdkVersion=29)
    @Test fun importUtf16SharedFile(){
        val ctx=rule.activity
        val meta=ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME,"event-"+UUID.randomUUID()+".txt")
            put(MediaStore.Downloads.MIME_TYPE,"text/plain")
        }
        val uri=ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,meta)!!
        try {
            ctx.contentResolver.openOutputStream(uri)!!.use { it.write(base.toByteArray(Charsets.UTF_16)) }
            rule.runOnUiThread {
                ctx.startActivity(Intent(ctx,MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
            waitFor("已导入文本",true);closeBanner()
            rule.onNodeWithTag("notice").assertTextContains(title,substring=true)
            press("生成活动草稿");waitFor("核对活动")
            rule.onNodeWithTag("title").assertTextContains(title,substring=true)
        } finally {ctx.contentResolver.delete(uri,null,null)}
    }

    @Test fun shareImagePreviewAndOcr(){
        val ctx=rule.activity
        val file=ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME,"notefold-fixture-${UUID.randomUUID()}.png")
            put(MediaStore.Images.Media.MIME_TYPE,"image/png")
        }
        val uri=ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,file)!!
        try {
            ctx.contentResolver.openOutputStream(uri)!!.use { stream->
                system.context.assets.open("notice.png").use { it.copyTo(stream) }
            }
            rule.runOnUiThread {
                ctx.startActivity(Intent(ctx,MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("image/png")
                    .putExtra(Intent.EXTRA_STREAM,uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
            }
            press("识别图片文字");waitFor("已识别",true);closeBanner()
            rule.onNodeWithTag("notice").assertTextContains("摄影课",substring=true)
            shot("ocr")
            val cmp=rule.runOnIdle {vm.active?.comparison}
            if(cmp!=null) {
                val list=cmp.differences()
                require(list.isNotEmpty())
                rule.onNodeWithText("完成文字核对").performScrollTo()
                shot("ocrChoices")
                list.forEachIndexed { i,row->
                    if(row.second.contains(title) || row.second.contains("我已报名")) {
                        rule.onNodeWithTag("reading-$i-1").performScrollTo().performClick()
                    }
                }
                press("完成文字核对")
            }
            press("生成活动草稿")
            val m=rule.runOnIdle {vm}
            rule.waitUntil(12000){m.busy.isBlank()}
            shot("ocrResult")
            val observed=m.active!!
            File(app.filesDir,"ocr-fixture.txt").writeText(observed.text+"\n---\n"+observed.step.name+"\n"+
                observed.state.messages.joinToString { it.content }+"\n"+observed.state.error)
            assertEquals(Step.ReviewRequired,observed.step)
            rule.onNodeWithTag("place").assertTextContains(from,substring=true)
            rule.onNodeWithTag("title").assertTextContains(title,substring=true)
        }finally{ctx.contentResolver.delete(uri,null,null)}
    }
}
