<div align="center">
  <img src="fork-assets/hero.png" width="100%" alt="OpenClaw X — 全新一代移动端 AI 智能体" />
</div>

# OpenClaw X

**把 AI 助手装进自己的手机。** 你的 Gateway、你的模型、你的设备。

OpenClaw X 是 [OpenClaw](https://github.com/openclaw/openclaw) 的个人 Android 客户端分支。它在与 Control UI 完全同源的数据之上，把移动端的材质、动效、排版和信息层级重排一遍，并补齐 Android 侧长期缺失的能力：新会话放置、收件箱、在线状态、文档预览、过程可视化与系统级运行状态。

[功能特性](#功能特性) · [技术栈](#技术栈) · [构建](#构建) · [仓库范围](#仓库范围)

## 项目简介

OpenClaw 是开源的个人 AI 助手框架：网关跑在你自己的机器上，负责模型接入、消息渠道、记忆与工具；客户端负责对话与设备能力。

**OpenClaw X 是它的 Android 客户端分支。** 与「另起一套」的客户端不同，这里的会话、项目、通知和在线状态全部来自同一个 Gateway：你在 Control UI 看到的工作区、分组、收件箱与在线名单，手机上看到的是同一份数据。在此之上，客户端把移动端的玻璃材质、非线性动效、Markdown 与公式排版、文档预览和通知体验做到了原生级别。

仓库只保留 Android 相关工程，iOS / macOS / 服务端请去上游。

## 功能特性

### 新会话：设备、工作区、工作树一次选定

- 输入栏上方一排玻璃胶囊：**设备 · 工作区 · 工作树**，会话分类胶囊排在最前，点按弹出与工作区同款的底部卡片
- 设备区分本机与节点，只列出在线且开启会话托管的设备；节点会话要求先创建工作树
- 工作区与 Control UI 同源：**最近**来自会话历史，**本地项目**来自网关项目注册表；支持粘贴 Git URL 克隆仓库
- 新建工作区可直接浏览网关目录，顶部路径面包屑可逐级回退；选中的文件夹临时进入「最近」并保持选中
- 会话分类支持新建、改名、删除与自定义图标（仅本地保存、随改名迁移），选中后记住，下次新建默认沿用
- 工作树可选择基准分支、命名并校验；非 Git 仓库会明确提示

### 收件箱：把网关通知收进手机

- 侧边栏底部入口，玻璃按键 + 按压拉扯反馈；有未读时右上角显示红点
- **网关 / 节点**两栏：滑块切换，页面同步横向滑过；滑块为半透明材质
- 覆盖 Gateway 的通知族：执行审批、待回答问题、后台任务失败/超时、定时任务失败与逾期、网关有可用更新、回复完成
- 网关事件实时入账并弹出真实 Android 通知；审批、提问、失败任务、逾期定时任务等可从网关状态重建的事项，会在下次连上或打开收件箱时补发，同一事件只提醒一次
- 左滑或右滑删除通知，下方列表以非线性曲线自然上移；删除的条目不会被补发复活
- 点按通知直达对应位置：审批 → 应用内审批页，自动化和逾期 → 自动化页，回复与提问 → 对应会话；手机端没有的页面（任务、活动、网关更新）用内置 Control UI WebView 打开
- 通知卡片支持整卡按压、拖动拉伸与震动反馈；大圆角光滑矩形、实色图标底

### 在线状态

- 侧边栏搜索框旁的小胶囊显示 Gateway 在线人数：只有自己时显示「在线」，多人时显示数字
- 点开卡片按人展示：头像、名称、名下会话数；头像走网关认证的用户头像通道，会话数与 Control UI 的在线名单同源（`sessions.list` 人员统计）
- 客户端会把当前正在查看的会话上报为观看状态，与网页端的观看会话合并计算
- 在线人数变化或收件箱来了新通知时，对话页的侧边栏按钮会缓慢忽明忽暗，点一下侧边栏立即恢复

### 文档预览

- 聊天里的文件卡片点开即用全屏预览：**Markdown / 纯文本、DOCX（分页渲染）、PDF、PPTX、XLSX、图片、Mermaid**
- DOCX 按页切分，长文档翻页不卡顿，表格跨页保持完整
- 预览页复用网关认证与同一套玻璃顶栏，退出后回到原对话位置

### 流式对话，跟手且不糊

- 时间基准的打字机输出，配合 60ms 采样节流：长回复逐字浮现，不会成团卡顿或整屏突跳
- Markdown 全量排版：标题层级、嵌套列表、表格、代码块、行内代码、删除线、高亮、链接与折叠详情
- 数学公式**原生渲染**（不走 WebView）：行内与块级、矩阵与长公式都跟随主题颜色，无白块闪烁
- 消息气泡分层清晰，时间戳外置；长按唤出玻璃操作菜单，位置跟随手指；离开底部较远时浮现「回到底部」
- 每次回复结束都有复制 / 分享 / 重试操作条；本轮提问会以玻璃胶囊停在输入栏上方

### 把 agent 的过程摊开给你看

- 思考链与工具链完整呈现：思考段落、命令执行、文件读写、工具结果各自成行并保留状态词
- 长任务自动聚合为「多个步骤 N」，可逐条展开；少量工具不强行折叠
- 渐进模糊折叠：折叠区从清晰到模糊再到清晰，滚动经过时不闪不跳
- 思考预览可展开收起，行出现带块级模糊入场，间距按正文节奏对齐

### 材质与动效

- 全局毛玻璃体系：顶栏渐进式模糊并延伸到状态栏；浮动卡片实时取背景作为模糊源
- 液态玻璃菜单：从触发按钮的锚点展开、内容缩放与模糊过渡、收尾回弹，过冲部分裁切干净
- 非线性 spring 与长尾减速曲线：位移先快后慢收住，按压时整块表面微微膨胀并沿拖动轴拉伸
- 圆形高光按钮统一尺寸与图标比例，按下时整片玻璃参与反馈

### 推挤式侧边栏

- 抽屉滑出时页面整体平移并随进度压暗；页面切换只做淡入，不再叠加第二条横向动画
- 会话分组与最近会话统一圆角、内边距与宽度；分组头显示分类图标，支持改名、删除与折叠
- 长按会话唤出玻璃菜单：置顶、未读、添加到分组、重命名、删除；删除走「先归档再删除」
- 新建会话、切换智能体、切换页面都有明确的选中态与交接动画

### 模型、上下文与思考强度

- 点输入栏的模型位弹出模型卡片：最近使用、按供应商分组、收藏星标
- 「更多信息」进入上下文卡：窗口占用、最近运行的输入 / 输出 token 与预估费用、权限策略、思考强度
- 选择模型不打断输入法状态，不会误弹键盘

### 系统级运行状态

- Agent 运行时发出实时通知：**响应中 / 思考中 / 生成中 / 已完成**，在小米超级岛与 Android 16 Live Updates 上直接可见
- 运行期间这条通知就是前台保活本体，回复生成全程连接稳定；空闲自动收起
- 断线重连期间运行状态保留，网络抖动不会让通知凭空消失；回复完成的后台通知带快捷回复

### 主题与个性化

- 深色 / 浅色 / 跟随系统，主题色、字号、输入栏样式与启动页均可调
- 外观与网关同步；全局震动反馈开关，冷启动直达对话
- 按网关记住上次选择的智能体；切后台返回不自动弹起输入法

### 细节与稳定

- 冷启动遮罩不再吞掉第一次点击；抽屉偏移在首帧前完成初始化
- 断线重连对账修复：已结束的运行不再卡在「运行中」，停止按钮不再失效
- 应用内更新走 Gitee 发布源，检查、下载、安装一条链路
- 会话先归档再删除，列表不跳动；加载指示放在标题旁，减少布局抖动

## 技术栈

| 方向 | 选型 |
| --- | --- |
| 语言 / UI | Kotlin 2.4 · Jetpack Compose（BOM 2026.08）· Material 3 |
| 材质 | Haze 2.1（实时背景模糊）· 自绘液态玻璃 |
| 动效 | Compose `Animatable` + 自定义非线性 spring |
| Markdown | commonmark-java → `AnnotatedString` 直排 |
| 公式 | 原生 LaTeX 渲染（Canvas 直绘，无 WebView） |
| 文档预览 | 全屏 WebView（DOCX 分页 fork / PDF / PPTX / XLSX / Markdown） |
| 数据 | Room 3 · kotlinx-serialization · DataStore 偏好 |
| 网络 | OkHttp 5.5（Gateway WebSocket 长连接） |
| 媒体 | Media3（语音播放与采集）· Coil 3.6（图片） |
| 字体 | MiSans 可变字重（Variable Font） |
| 并发 | kotlinx-coroutines + StateFlow |
| 构建 | Gradle 9.7.1 · AGP 9.4 · compileSdk 37 / targetSdk 36 / minSdk 31 |

## 构建

```bash
cd apps/android

# Debug
./gradlew app:assemblePlayDebug

# Release（单 ABI 打包，产物在 app/build/outputs/apk/play/release/）
./gradlew app:assemblePlayRelease \
  -PopenclawAbiFilters=arm64-v8a \
  -PopenclawBuildCommit=$(git rev-parse HEAD) \
  -PopenclawBuildTimestamp=$(date -u +%Y-%m-%dT%H:%M:%SZ)
```

需要 JDK 17+ 与 Android SDK（`apps/android/local.properties` 配 `sdk.dir`）。

**签名**：仓库不含任何密钥。发行构建通过 `-POPENCLAW_ANDROID_STORE_PASSWORD=...` / `-POPENCLAW_ANDROID_KEY_PASSWORD=...` 或 `~/.gradle/gradle.properties` 提供；`.gitignore` 已忽略 `*.keystore` / `*.jks` / `signing/`。

## 仓库范围

本仓库是上游 monorepo 的 **Android 子集快照**（不含上游历史）：

```
apps/android/                     # Android 应用（Kotlin + Jetpack Compose）
apps/shared/                      # 构建期共享资源（tool-display、mermaid 产物）
packages/mermaid-renderer/        # 构建期依赖
packages/normalization-core/      # 构建期依赖
patches/                          # 构建补丁
LICENSE  THIRD_PARTY_NOTICES.md   # 上游许可与第三方声明（原样保留）
```

`apps/android/app/build.gradle.kts` 直接引用 `apps/shared`、`ui/public/provider-icons` 与 `packages/mermaid-renderer`，这些目录不可删。

## 许可与声明

- 代码沿用上游 **MIT License**，版权声明、许可文本与 `THIRD_PARTY_NOTICES.md` 完整保留。
- 本项目为**个人非官方分支**，与 OpenClaw Foundation 无关联；"OpenClaw" 名称与标志的商标权利归原项目所有。
- 上游：https://github.com/openclaw/openclaw