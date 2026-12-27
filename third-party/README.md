# 技术来源与组件说明

## 本项目的实现

活动领域模型、源文/补文会话、字段证据检查、本机候选复核、差异核对、撤销冲突判断、版本事务、提醒联动、界面与回归用例在本项目中实现，结合了开发计划和 AI 辅助编程。示例海报、应用图标和演示通知为本项目制作。项目封面和章节依据大赛模板。开发辅助过程见 [说明](../docs/开发辅助记录.md)。

## 开源软件与工具

[发布依赖明细](release-runtime.tsv) 从本次 Release 的 Gradle 解析结果导出，共 103 个实际制品，列出坐标、版本、文件名和 POM 声明。清单覆盖直接与传递依赖，开源声明和使用条款以各上游的许可证为准。Gradle Wrapper 的许可和声明已附在本目录。[Apache License 2.0 全文](Gradle-LICENSE.txt) 和 [Gradle NOTICE](Gradle-NOTICE.txt) 可离线阅读。

|依赖|本项目用途|上游|
|---|---|---|
|Kotlin、Coroutines|语言、异步、Flow 与任务取消|[Kotlin](https://github.com/JetBrains/kotlin)、[Coroutines](https://github.com/Kotlin/kotlinx.coroutines)|
|AndroidX、Compose、Material 3、Room、ExifInterface|界面、生命周期、持久化和图片方向|[AndroidX](https://android.googlesource.com/platform/frameworks/support/)|
|Retrofit、OkHttp、Okio|HTTP 请求、超时、限长和取消|[Retrofit](https://github.com/square/retrofit)、[OkHttp](https://github.com/square/okhttp)、[Okio](https://github.com/square/okio)|
|Gson、Guava listenablefuture|JSON 编解码及传递依赖的异步接口|[Gson](https://github.com/google/gson)、[Guava](https://github.com/google/guava)|
|JUnit 4、MockK、MockWebServer、AndroidX Test|开发时的单元测试、服务模拟和真组件测试|[JUnit](https://github.com/junit-team/junit4)、[MockK](https://github.com/mockk/mockk)、[AndroidX Test](https://github.com/android/android-test)|

声明文件中 listenablefuture 1.0 的单项 POM 没有独立列出许可证，可沿 [Guava 上游许可](https://github.com/google/guava/blob/master/COPYING) 查阅。工程使用 Gradle 8.10.2、AGP 8.7.3、Kotlin 2.0.21、KSP 2.0.21-1.0.28 及 Android SDK。测试库、开发机 JDK、构建缓存不打包进源码。

## 第三方模型、SDK 和服务

- `com.google.mlkit:text-recognition-chinese:16.0.1` 及相关运行组件提供中文识别。本项目调用公开 SDK，以两种输入尺寸对照并设计文字核对交互。组件、模型和权重由提供方维护，遵循 [ML Kit 条款](https://developers.google.com/ml-kit/terms) 与相关 [Android SDK 条款](https://developer.android.com/studio/terms)。模型随 Android 应用正常集成，源码压缩包不另附模型文件。
- DeepSeek 或用户指定的兼容服务通过 HTTPS 调用。本项目实现客户端、提示语约束、格式校验、缓存、重试及字段判断。服务端模型由服务商提供，使用需另行授权并受其条款约束。没有把自有训练或模型权重作为本项目成果。
- 本机中文通知解析采用日期、字段和句子规则。无需网络和密钥。测试中模拟的云端回复用于复现错误场景，发布版不含测试替身。

## 公开案例

三条回归样例分别依据[开幕式更换会场](https://xsc.gdut.edu.cn/info/1034/3915.htm)、[培训同时调整时间地点](https://www2.scut.edu.cn/graduate/2025/1117/c14562a610019/page.htm)和[讲座延后但保留时刻及地点](https://ias.nju.edu.cn/60/3a/c13161a548922/page.htm)改写。测试作者将后两条拆分为单场输入，补全日期、统一时刻与标签。案例只用于检查字段取舍，不计为整篇网页自动理解的成绩。
