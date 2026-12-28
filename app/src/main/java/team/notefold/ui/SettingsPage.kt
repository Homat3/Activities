package team.notefold.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import team.notefold.NoteModel
import team.notefold.R
import team.notefold.SettingsSection
import team.notefold.UpdateStatus
import team.notefold.data.*
import team.notefold.domain.Issue
import team.notefold.reminders.Alarms

@Composable fun SettingsPage(vm:NoteModel) {
    when(vm.settingsSection) {
        SettingsSection.HOME -> SettingsHome(vm)
        SettingsSection.REMINDERS -> ReminderSettings(vm)
        SettingsSection.MODE -> ProcessingSettings(vm)
        SettingsSection.CLOUD -> CloudSettings(vm)
        SettingsSection.ABOUT -> AboutSettings(vm)
        SettingsSection.GUIDE -> GuidePage()
        SettingsSection.PRIVACY -> PrivacyPage()
    }
}

@Composable private fun SettingsEntry(title:String,click:()->Unit) {
    Panel(Modifier.clickable(onClick=click)) {
        RowLine {
            CopyText(title,Modifier.weight(1f),bold=true)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight,null,tint=Sub)
        }
    }
}

@Composable private fun SettingsHome(vm:NoteModel) {
    ScrollPage("settings-home") {
        SettingsEntry("活动提醒"){vm.openSettings(SettingsSection.REMINDERS)}
        SettingsEntry("通知整理方式"){vm.openSettings(SettingsSection.MODE)}
        SettingsEntry("云端AI配置"){vm.openSettings(SettingsSection.CLOUD)}
        SettingsEntry("关于活动筏"){vm.openSettings(SettingsSection.ABOUT)}
    }
}

@Composable private fun ReminderSettings(vm:NoteModel) {
    val context=LocalContext.current
    val systemEnabled=remember(vm.permissionEpoch){Alarms.systemEnabled(context)}
    ScrollPage("settings-reminders") {
        Panel {
            RowLine {
                CopyText("开启应用提醒",Modifier.weight(1f),bold=true)
                Switch(vm.remindersEnabled,{vm.updateRemindersEnabled(it)},Modifier.testTag("remindersEnabled"),enabled=!vm.writing)
            }
            Hint("提醒跟随最新活动时间。待定、已取消或删除的活动不会继续提醒。按当前设备时区计算。")
            if(vm.remindersEnabled && !systemEnabled) {
                Hint("系统通知未开启，请在系统设置中授权。",color=Warm)
                TextLink("系统通知设置") {
                    runCatching { context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE,context.packageName)) }
                        .onFailure { vm.flash="请在系统设置中开启通知" }
                }
            } else if(vm.remindersEnabled)Hint("已允许系统通知。系统省电设置可能使提醒延后。",color=Good)
        }
    }
}

@Composable private fun ProcessingSettings(vm:NoteModel) {
    ScrollPage("settings-mode") {
        Panel {
            RowLine {
                Choice("本机解析",!vm.config.cloud,Modifier.weight(1f)){vm.storeConfig(vm.config.copy(cloud=false),"",false){}}
                Choice("云端 AI",vm.config.cloud,Modifier.weight(1f)){vm.storeConfig(vm.config.copy(cloud=true),"",false){}}
            }
            Hint(if(vm.config.cloud)"通过 HTTPS 请求模型。发送通知可能产生平台费用。" else
                "使用设备上的日期、时刻、地点和对象规则。格式复杂时，可补充信息或手动核对。")
            if(vm.config.cloud) {
                RowLine {
                    CopyText("向云端AI发送消息前是否通知",Modifier.weight(1f))
                    Switch(!vm.skipCloudConfirmation,{vm.setCloudConfirmation(it)},
                        Modifier.testTag("cloudConfirmation"),enabled=!vm.writing)
                }
                Hint("关闭后，向当前接口发送时不再逐次确认。更换接口地址后会恢复确认。")
            }
        }
    }
}

@Composable private fun CloudSettings(vm:NoteModel) {
    val initial=vm.config
    val window=(LocalContext.current as? Activity)?.window
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    var endpoint by remember { mutableStateOf(initial.endpoint) }
    var model by remember { mutableStateOf(initial.model) }
    var timeout by remember { mutableStateOf(initial.timeout.toString()) }
    var retries by remember { mutableIntStateOf(initial.retries) }
    var temp by remember { mutableStateOf(initial.temperature.toString()) }
    var sourceHint by remember { mutableStateOf(initial.sourceHint) }
    var patchHint by remember { mutableStateOf(initial.patchHint) }
    var jsonMode by remember { mutableStateOf(initial.jsonMode) }
    var key by remember { mutableStateOf("") }
    var forget by remember { mutableStateOf(false) }
    var template by remember { mutableStateOf(false) }
    var advanced by remember { mutableStateOf(false) }
    DisposableEffect(window) {
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { key="";window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
    fun save(){
        keyboard?.hide()
        focus.clearFocus()
        val value=initial.copy(cloud=initial.cloud || vm.cloudFromDraft,endpoint=endpoint.trim(),model=model.trim(),
            timeout=timeout.toIntOrNull() ?: -1,retries=retries,temperature=temp.toDoubleOrNull() ?: -1.0,
            sourceHint=sourceHint,patchHint=patchHint,jsonMode=jsonMode)
        try { NetworkRules.validate(value) }catch(e:Issue){ vm.flash=e.userMessage;return }
        vm.storeConfig(value,key.trim(),forget){key="";forget=false}
    }
    ScrollPage("settings-cloud") {
        if(vm.cloudFromDraft)TextLink("返回草稿"){vm.returnToDraft()}
        Panel {
            Hint("目前仅支持 DeepSeek 接口。")
            Input("API 地址",endpoint,tag="endpoint",type=KeyboardType.Uri){endpoint=it.take(360)}
            Hint("可输入接口完整地址，或输入以 /v1 结尾的根地址。更换请求地址时会清除旧密钥。")
            Input("模型名称",model,tag="model"){model=it.take(90)}
            Input("API 密钥",key,hint=if(vm.hasKey)"已保存，留空沿用" else "仅保存在当前设备",tag="apiToken",
                type=KeyboardType.Password,secure=true){key=it.take(512);forget=false}
            if(vm.hasKey)RowLine{
                Checkbox(forget,{forget=it;if(it)key=""})
                CopyText("保存时清除已有密钥")
            }
            Hint("此页已禁止系统截屏。密钥由 Android Keystore 保护。请只在自己的设备配置可信接口。")
            TextLink(if(advanced)"收起模型参数" else "超时、重试与模型参数"){advanced=!advanced}
            if(advanced){
                RowLine{
                    Input("超时（秒）",timeout,Modifier.weight(1f),type=KeyboardType.Number){timeout=it.take(3)}
                    Input("温度 0–1",temp,Modifier.weight(1f),type=KeyboardType.Decimal){temp=it.take(5)}
                }
                Hint("单次超时可设 5 至 120 秒。温度越低，输出通常越稳定。")
                CopyText("失败后自动重试",bold=true)
                RowLine{ for(i in 0..2)Choice("$i 次",i==retries,Modifier.weight(1f)){retries=i} }
                RowLine{Switch(jsonMode,{jsonMode=it});CopyText("请求 JSON 模式")}
                Hint("只对暂时性网络或服务错误重试。格式校验始终开启。")
            }
            TextLink(if(template)"收起模板" else "提示词模板"){template=!template}
            if(template){
                Hint("可编辑整理偏好。固定的 JSON 协议和字段范围保持有效。")
                Input("源文模板",sourceHint,min=2,max=5){sourceHint=it.take(400)}
                Input("补文模板",patchHint,min=2,max=5){patchHint=it.take(400)}
                TextLink("恢复默认模板"){sourceHint=ClientConfig().sourceHint;patchHint=ClientConfig().patchHint}
            }
            Solid("保存设置",Modifier.fillMaxWidth(),enabled=!vm.writing){save()}
        }
    }
}

@Composable private fun AboutSettings(vm:NoteModel) {
    val context=LocalContext.current
    val version=remember { context.packageManager.getPackageInfo(context.packageName,0).versionName.orEmpty() }
    ScrollPage("settings-about") {
        Panel {
            Column(Modifier.fillMaxWidth(),horizontalAlignment=Alignment.CenterHorizontally) {
                Image(painterResource(R.drawable.ic_note),"活动筏应用图标",Modifier.size(72.dp))
                Heading("活动筏")
                Hint("版本 $version")
            }
        }
        SettingsEntry("检查更新"){vm.checkForUpdates(version)}
        when(val status=vm.updateStatus) {
            UpdateStatus.Idle -> Unit
            UpdateStatus.Checking -> Hint("正在检查更新…")
            UpdateStatus.Current -> Hint("当前已是最新版本。",color=Good)
            is UpdateStatus.Failed -> Info(status.message,true)
            is UpdateStatus.Available -> Panel {
                CopyText("发现新版本 ${status.release.version}",bold=true)
                if(!status.release.apkAvailable)Hint("发布页未提供已签名 APK，请前往发布页查看。")
                Solid("下载更新",Modifier.fillMaxWidth()) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(status.release.url))) }
                        .onFailure {vm.flash="无法打开下载地址，请检查浏览器"}
                }
            }
        }
        SettingsEntry("使用引导"){vm.openSettings(SettingsSection.GUIDE)}
        SettingsEntry("数据与隐私"){vm.openSettings(SettingsSection.PRIVACY)}
    }
}

@Composable private fun GuidePage() {
    ScrollPage("settings-guide") {
        Panel {
            Heading("使用引导")
            CopyText("1. 在活动页点击“新建”或“录入第一份活动”，粘贴通知或导入文件，整理后核对并保存。")
            CopyText("2. 打开活动详情，选择“添加补文”，核对并确认通知中的变更。")
            CopyText("3. 在活动详情查看字段依据和变更记录；必要时可撤销某次修改。")
            CopyText("4. 在月历查看活动，在草稿箱继续处理未完成的通知。")
        }
    }
}

@Composable private fun PrivacyPage() {
    ScrollPage("settings-privacy") {
        Panel {
            Heading("数据与隐私")
            CopyText("通知、答复、活动和草稿保存在应用私有数据库中，关闭云备份与换机迁移。删除活动时会移除其补文记录和关联草稿。",size=14)
            CopyText("图片用随包中文识别模型在设备上转成文字，图片仅作预览。ML Kit 可能收集运行性能与使用指标。",size=14)
            CopyText("云端接收通知文字、问答、模板偏好及本次活动字段。可在发送确认中选择不再逐次提示，并在设置中恢复。发送前请核对地址并去掉不必要的个人信息。平台按其政策处理提交内容。",size=14)
            Hint("本机短期缓存最多保存 8 份结构化结果，有效期 2 分钟。修改设置或保存、删除活动会清空缓存。")
        }
    }
}
