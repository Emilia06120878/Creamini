# Creamini

> 一款为个人日常打磨的原生 Android 轻量化极简记事与灵感空间——温柔克制、离线优先，在约 5.3 MB 的轻量体积内将备忘录、AI 聊天归档、待办清单与农历日历融为一体。
>
> *A calm, lightweight, offline-first native Android personal notebook crafted for daily use — bringing memos, AI chat archives, todos, and a Chinese lunar calendar together into one minimal space (~5.3 MB release APK).*

![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026--35)-3DDC84?style=flat-square&logo=android&logoColor=white)
![Language](https://img.shields.io/badge/Kotlin-2.1%20%2B%20Jetpack%20Compose-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Version](https://img.shields.io/badge/Version-v0.1.1-B8791E?style=flat-square)
![Offline](https://img.shields.io/badge/Offline--First-100%25%20Local-4A6FA5?style=flat-square)

---

## 设计气质 · 三套原生主题与 6 色高亮

Creamini 以 **软糯奶黄**、**纯净冷灰白**、**护眼炭灰** 三套独立调校的视觉主题为核心，支持手动切换、顶部快捷切换与跟随系统（可自定义日间使用浅色或奶油色），并提供 6 色自适应对比度高亮色板（默认奶油黄，可选樱花粉 / 绯红 / 抹茶绿 / 晴空蓝 / 丁香紫，支持一键同步为全 App 主题强调色）。

| 主题 | 背景色 | 卡片表面 | 主强调色 | 正文字色 |
| :--- | :---: | :---: | :---: | :---: |
| **奶油色 (Cream)** | `#FDF6DF` | `#FFFBEF` | `#B8791E` | `#3A2E21` |
| **浅色 (Light)** | `#F7F8FA` | `#FFFFFF` | `#4A6FA5` | `#181C24` |
| **深色 (Dark)** | `#121214` | `#1C1C1F` | `#D9A75A` | `#ECEEF2` |

- 支持 **简体中文 / English** 全界面零闪烁即时切换。
- 内置清爽无衬线、人文衬线、书卷体，并支持通过系统文件选择器导入本地 `.ttf` / `.otf` 字体。

---

## 核心功能一览

### 1. 备忘录（Memos）
- **所见即所得富文本 + Markdown 双模式**：支持 13 种内容块与无损 `.md` 互转导出。
- **安心书写体验**：防误触阅读模式、50 步撤销/重做、自动保存、崩溃草稿恢复、页内查找替换、字数统计、内置与自定义模板。
- **全媒体记录**：图片插入（支持原图默认不压缩 / 可选压缩、全屏双指缩放查看）、前台服务不中断语音录制与变速播放、可二次编辑矢量手绘板、链接预览卡片（含隐私开关）、通用文件附件、行内可编辑表格。
- **有序收纳**：单层文件夹、`#标签`、置顶/星标、6 色自适应卡片标记、双列瀑布流/单列切换、归档箱、30 天回收站与多选批量整理。

### 2. AI 聊天记录离线阅读与知识库（AI Chats）
- **多渠道快速导入**：支持单/多 `.md` 文件及整目录 SAF 扫描导入、系统「分享/打开方式」直达、剪贴板快建；自动识别 UTF-8 / BOM / GB18030 编码，基于 SHA-256 去重提醒。
- **自定义 AI 模型标签**：内置 Gemini / ChatGPT / Claude / DeepSeek / Kimi / Grok，支持自由新增、管理与筛选自定义 AI 标签。
- **100% 离线专业排版**：内置离线 `markdown-it` + `highlight.js` + `KaTeX`（含完整字体）+ `Mermaid`，支持代码块一键复制、代码自动换行、代码行号、引号内高亮、思考过程折叠（`<think>` / `<details>`）、LaTeX 公式开关、Mermaid 图表全屏缩放及 H1–H6 层级折叠。
- **深度阅读与摘录**：TOC 目录大纲、页内检索、阅读进度记忆、无损 6 色选区高亮与批注、一键摘录转备忘录或待办。

### 3. 待办清单（Todos）
- 智能视图（今天 / 未来 7 天 / 收集箱 / 全部 / 已完成）+ 自定义清单。
- 优先级、子任务、重复规则（含农历重复）、右滑推迟、左滑删除、手动排序、触感勾选与折叠已完成分组，支持一键升级为备忘录。
- 直接复用内嵌迷你农历月历选择器，与日历页实时双向同步。

### 4. 日历与精准提醒（Calendar）
- **流畅手势交互**：月/周视图支持上下拖拽折叠与左右滑动切月/切周；日轴与周轴支持双指捏合无级缩放时间轴高度。
- **离线中国万年历**：1900–2100 年离线农历、24 节气、传统节日，内置 2025–2027 年国务院法定节假日与调休（`休` / `班`）并支持导入自定义 JSON 覆盖。
- **多源聚合与精准提醒**：在同一视图聚合日程、到期待办（带具体时间的待办同步呈现在日/周时间轴）及可选记录轨迹；支持 AlarmManager 精准通知（完成 / 延后 10 分钟 / 延后 1 小时）与荣耀/国产 ROM 提醒健康检查。

### 5. 全局搜索、桌面小组件、隐私保护与同步
- **跨模块中文检索**：基于 SQLite FTS + 中文 Unigram/Bigram 分词，支持按类型、颜色、AI 模型、文件夹与媒体附件多维筛选。
- **4 款 Jetpack Glance 桌面小组件**：今日待办（桌面直接勾选）、置顶便签、近期日程、快速记录栏，自动同步三套主题。
- **隐私与安全**：独立私密空间（对搜索和小组件完全不可见）、6 位 PBKDF2 加盐 PIN + 生物识别解锁、防截屏（`FLAG_SECURE`）、后台多任务隐私遮罩与自动锁定。
- **数据完全属于你**：支持 WebDAV 云同步（坚果云 / Nextcloud / NAS / Alist，并发限流与 429 退避，默认明文可读 `.md` 目录并可选 AES-256-GCM 端到端加密，三方哈希合并保留冲突副本）；支持本地全量 `.zip` 备份/恢复、滚动自动备份、批量纯净 `.md` 导出以及单篇矢量 PDF 打印导出。

---

## 模块架构

```text
Creamini/
├── core/
│   ├── model/         # 纯 Kotlin 领域模型与序列化协议
│   ├── lunar/         # 1900–2100 离线农历、节气、法定节假日与重复规则引擎
│   ├── designsystem/  # 三套主题、6 色高亮色板、字体排版、双语系统与基础组件
│   └── data/          # Room + FTS、DataStore、WebDAV/E2E 同步、本地备份、离线 Markdown 渲染包
└── app/               # Jetpack Compose UI、Hilt DI、Glance 小组件、录音前台服务与导出器
```

---

## 本地编译指南

### 环境要求
- **JDK 21**
- **Android SDK**（`compileSdk = 35`，`minSdk = 26`，`build-tools 35.0.0`）

### 编译与测试
```bash
# 运行全部单元测试（107 项：农历引擎 + 设计系统 + 数据/同步/分词）
./gradlew :core:lunar:test :core:designsystem:testDebugUnitTest :core:data:testDebugUnitTest

# 构建 Debug APK
./gradlew :app:assembleDebug

# 构建正式签名 Release APK（通过环境变量传入你的签名证书）
export CREAMINI_KEYSTORE_PATH="/path/to/your-release.jks"
export CREAMINI_KEYSTORE_PASSWORD="your-store-password"
export CREAMINI_KEY_ALIAS="your-alias"
export CREAMINI_KEY_PASSWORD="your-key-password"
./gradlew :app:assembleRelease
```

---

## 更新日志

### v0.1.1
- 修复英文切换仍残留中文的问题，实现全界面响应式双语切换
- 插入图片自动压缩改为默认关闭（旧版升级自动无损迁移）
- 日历月/周视图新增左右滑动切月/切周手势，日/周时间轴新增双指捏合缩放
- 待办接入内嵌迷你农历月历选择器，实现日历与待办实时双向同步（含时间轴待办显示）
- 设置页重构为清爽的二级分层导航，新增「Markdown 与阅读」排版设置（引号高亮、代码换行、代码行号、LaTeX/Mermaid 开关、默认折叠思考过程）
- 修复 Markdown H1–H6 折叠仅折叠空白行及 `<details>` 折叠失效问题
- 新增 6 色高亮色板（默认奶油黄），支持点亮文字高亮、UI 重点标识及可选同步全 App 强调色
- AI 记录支持自定义 AI 模型标签管理
- 新增首次进入单页权限引导与荣耀等国产机型电池优化放行适配
- 新增主界面点击「Creamini」轻交互治愈气泡与长按/连点 3 次「灵感名片」彩蛋，支持版本升级后自动展示更新说明
