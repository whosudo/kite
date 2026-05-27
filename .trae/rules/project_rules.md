# MyApp — AI 聊天应用项目规则

## 项目概述

这是一个基于 Jetpack Compose 的 Android AI 聊天应用，支持多会话管理、流式对话、Markdown/LaTeX 渲染、联网搜索、Office 文档解析、表格全屏查看、外观自定义、记忆系统等功能。

---

## 项目结构速览

```
MyApp/
├── build.gradle.kts                    # 根构建配置 (AGP 8.1.1, Kotlin 1.8.10)
├── settings.gradle.kts                 # 仓库镜像配置 (阿里云/华为云/腾讯云/网易)
├── app/
│   ├── build.gradle.kts                # 模块构建配置 (Compose BOM 2023.03, OkHttp 4.12, Gson, Markwon, Apache POI)
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── res/                        # 资源文件 (drawable/values/xml/mipmap)
│       └── java/com/example/myapp/
│           ├── MainActivity.kt         # 应用入口，启动 ChatScreen
│           ├── Screens.kt              # 【核心】所有 UI 组件 (~4643行)
│           ├── Models.kt               # 数据模型 + SharedPreferences 持久化 (~338行)
│           ├── ApiService.kt           # 网络请求 (流式API/模型获取/连通测试/联网搜索) (~321行)
│           ├── DocumentParser.kt       # Office 文档解析 (Apache POI, ~179行)
│           ├── TableFullscreenActivity.kt  # 表格全屏查看 Activity (~227行)
│           └── ui/theme/
│               ├── Color.kt            # 颜色定义
│               ├── Theme.kt            # Material3 主题 (支持 Dynamic Color + 自定义主题)
│               └── Type.kt             # 字体排版
```

---

## 核心代码文件速查表

| 要修改的功能 | 对应的文件 | 关键函数/类 |
|------------|-----------|------------|
| **聊天界面布局** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `ChatScreen()` (主界面，~行31) |
| **消息气泡渲染** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `MessageBubble()` (~行1350) |
| **Markdown 渲染** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `MarkdownText()` (~行957)、`parseMarkdownBlocks()` |
| **代码块显示** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `CodeBlockView()` (~行1078) |
| **表格渲染** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `MarkdownTable()` (~行1820) — 含全屏查看按钮 |
| **输入栏** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `InputBar()` (~行1840) — 含文件附件、联网搜索切换、发送/停止按钮 |
| **文件附件** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `filePickerLauncher` (ActivityResultContracts.OpenMultipleDocuments, ~行260) |
| **文档解析** | [DocumentParser.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/DocumentParser.kt) | `DocumentParser.parseDocument()` — 支持 docx/doc/xlsx/xls/pptx/ppt |
| **表格全屏查看** | [TableFullscreenActivity.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/TableFullscreenActivity.kt) | `TableFullscreenActivity`、`TableFullscreenContent()`、`SelectableMarkdownCell()` |
| **侧边栏菜单** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `SessionSidebar()` (~行1875) — 系统时间开关、批量管理、置顶功能 |
| **外观设置** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `AppearanceSettingsDialog()` (~行2555) — 字体大小/代码块主题/表头颜色/头像/背景 |
| **记忆系统** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `MemorySettingsDialog()` — 全局记忆启用/编辑 |
| **使用教程** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `HelpDialog()` — 功能介绍弹窗 |
| **API 设置面板** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `SettingsDrawer()` (~行2555) — 含实时测试、停止测试、去重模型列表 |
| **搜索结果卡片** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `SearchResultsCard()` (~行1198) |
| **链接内容卡片** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `LinkContentCard()` — 内联链接内容展示 |
| **WebView 弹窗** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `UrlViewerDialog()` (~行1463) |
| **搜索设置弹窗** | [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | `SearchSettingsDialog()` (~行2247) |
| **数据模型定义** | [Models.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Models.kt) | `ChatSession`、`ChatMessage`、`ApiProvider`、`ThinkingMode`、`SearchConfig`、`AppConfig`、`ThemePreset`、`CodeBlockThemeColors`、`MessageAttachment`、`AttachedFile`、`TestResult` |
| **数据持久化** | [Models.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Models.kt) | `loadSessions()`、`saveSessions()`、`loadAppConfig()`、`saveAppConfig()`、`loadProviders()`/`saveProviders()` 等 |
| **流式聊天 API** | [ApiService.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ApiService.kt) | `streamChat()` (~行26) — SSE 流式请求，支持系统提示、温度、思考模式、max_tokens、追随问题 |
| **获取模型列表** | [ApiService.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ApiService.kt) | `fetchModels()` (~行137) |
| **测试模型连通** | [ApiService.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ApiService.kt) | `testModel()` (~行166) |
| **联网搜索** | [ApiService.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ApiService.kt) | `searchWeb()` (~行203) |
| **应用入口** | [MainActivity.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/MainActivity.kt) | `MainActivity.onCreate()` |
| **主题/颜色** | [Theme.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ui/theme/Theme.kt) | `MyAppTheme()` — 支持 Dynamic Color + 自定义主题色 + 暗色模式 |
| **构建配置** | [app/build.gradle.kts](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/build.gradle.kts) | 依赖版本、Compose 配置 |
| **项目配置** | [build.gradle.kts](file:///a:/1mycode/Myapp/build.gradle.kts) | AGP、Kotlin 版本 |

---

## 关键架构说明

### 1. 数据流 (单向数据流)

```
用户操作 → ChatScreen (Composable)
              ↓
         修改 mutableStateOf / SnapshotStateList
              ↓
         Compose 自动重组 UI
              ↓
         SharedPreferences 持久化 (saveAll() / saveAppConfig() 等)
```

- **无 ViewModel**：当前项目直接在 Composable 中管理状态（`remember` + `mutableStateOf`）
- **持久化**：全部通过 `SharedPreferences` + Gson JSON 序列化（`Models.kt` 中的 `load*`/`save*` 函数）
- **状态提升**：所有状态定义在 `ChatScreen()` 中，通过参数传递给子组件
- **AppConfig**：全局应用配置（主题、外观、记忆）通过 `loadAppConfig`/`saveAppConfig` 独立存为 `app_config` key

### 2. 网络请求

- **OkHttp** 发起 HTTP 请求
- **SSE 流式解析**：`streamChat()` 逐行读取 `data:` 事件，实时回调 `onChunk`
- **协程调度**：网络请求在 `Dispatchers.IO`，UI 更新切回 `Dispatchers.Main`
- **OpenAI 兼容 API**：支持任意兼容 OpenAI 格式的 API（DeepSeek 等）

### 3. 数据模型持久化

由于 Compose 的 `mutableStateOf` / `SnapshotStateList` 无法被 Gson 直接序列化：

- `ChatSession` 使用 Compose 状态包装属性（`by mutableStateOf`）
- 通过 `ChatSessionDto` DTO 中转进行序列化/反序列化
- `toDto()` / `toSession()` 扩展函数转换
- `AppConfig` 是纯 data class，可直接用 Gson 序列化，无需 DTO 中转

### 4. 核心 UI 组件树

```
MainActivity
  └─ MyAppTheme (支持 Dynamic Color + 自定义主题色 + 暗色模式)
       └─ ChatScreen (所有状态在此定义)
            ├─ filePickerLauncher (ActivityResultContracts.OpenMultipleDocuments 多文件选择)
            ├─ userAvatarLauncher / aiAvatarLauncher / backgroundLauncher (ActivityResultContracts.GetContent 图片选择)
            ├─ 弹窗层
            │    ├─ MemorySettingsDialog (记忆系统)
            │    ├─ HelpDialog (使用教程)
            │    ├─ AppearanceSettingsDialog (外观设置: 字体/代码块/头像/背景/表头颜色)
            │    └─ SearchSettingsDialog (搜索设置)
            ├─ ModalNavigationDrawer
            │    ├─ SessionSidebar (左侧菜单)
            │    │    ├─ 会话列表 (搜索/新建/批量管理/置顶/长按进入批量模式)
            │    │    ├─ 偏好设置 (温度/思考模式/最大Token/追随问题/自动滚动/系统时间/联网搜索)
            │    │    └─ 底部操作 (外观设置/API设置/记忆系统/使用教程/清空所有对话)
            │    └─ Scaffold
            │         ├─ TopAppBar (标题 + 模型/思考模式标签 + 新对话按钮)
            │         ├─ Token 统计 (约 X tokens · Y 条消息)
            │         ├─ LazyColumn (消息列表, 自动滚动)
            │         │    ├─ SearchResultsCard (搜索结果卡片)
            │         │    ├─ LinkContentCard (链接内容卡片)
            │         │    └─ MessageBubble (用户/AI消息)
            │         │         ├─ CodeBlockView (代码块, 支持暗色/Monokai/亮色主题)
            │         │         ├─ MarkdownText (Markdown渲染, 含表格/LaTeX)
            │         │         ├─ MarkdownTable (可展开全屏查看)
            │         │         └─ 追随问题按钮 (AI推荐追问)
            │         └─ InputBar (底部输入栏)
            │              ├─ 文件附件按钮 (选择任意文件, 支持Office文档自动解析)
            │              ├─ 已选文件列表 (可移除)
            │              ├─ 文本输入框
            │              ├─ 联网搜索切换按钮
            │              └─ 发送/停止按钮
            └─ SettingsDrawer (右侧API设置面板)
                 ├─ 提供商选择标签 (删除按钮独立在底部)
                 ├─ 名称/URL/APIKey 编辑
                 ├─ 模型列表 (自动去重, 获取/测试/停止测试)
                 └─ 保存/删除提供商按钮
```

### 5. 额外 Activity

```
TableFullscreenActivity (横屏)
  └─ TableFullscreenContent
       ├─ Markdown 表头行 (支持 Markdown/LaTeX 渲染 + 可选颜色)
       ├─ 数据行 (斑马纹)
       └─ SelectableMarkdownCell (可选中 + Markdown 渲染的单元格)
```

---

## 常用开发命令

```bash
# 构建调试版
./gradlew assembleDebug

# 安装到设备
./gradlew installDebug

# 查看依赖树
./gradlew :app:dependencies

# 清理并构建
./gradlew clean assembleDebug

# 查看构建错误详情
./gradlew assembleDebug --stacktrace
```

---

## 注意事项

1. **修改 Screens.kt 时注意**：此文件已超过 4600 行，所有 UI 组件都在一个文件中。新增组件请遵循已有的函数式 Composable 风格（无注释）。

2. **数据模型修改**：
   - 修改 `ChatSession` 或 `ChatMessage` 时，必须同步更新 `ChatSessionDto` 和 `toDto()`/`toSession()` 方法。`ChatSession` 新增字段需在构造函数、Dto、toDto()、toSession() 四处同步。
   - 修改 `AppConfig` 时直接修改 data class 即可（无需 DTO），但需同步更新 `loadAppConfig`/`saveAppConfig` 和所有读取新字段的地方。
   - `ChatSession` 当前 Compose 状态字段：`title`, `messages`, `temperature`, `thinkingMode`, `maxTokens`, `followupQuestions`, `pinned`, `createdAt`, `updatedAt`, `includeSystemTime`

3. **持久化键值**：SharedPreferences 的 key 有 `sessions`、`providers`、`search_config`、`app_config`、`active_session`、`selected_provider`、`selected_model`、`auto_scroll` 等。`AppConfig` 使用独立 key `app_config` 存储。

4. **自动滚动**：`LaunchedEffect(activeSession.messages.size, lastContent.length)` 同时监听消息数量变化和最后一条消息内容长度变化，确保流式输出时也能自动滚动到底部。

5. **系统时间发送**：每个会话的 `includeSystemTime` 字段决定是否在发送消息时将当前系统时间拼入 system prompt（格式："当前时间：yyyy年MM月dd日 HH:mm:ss (星期X)"）。

6. **新建对话继承**：所有新建会话的地方（侧边栏新建按钮、TopAppBar + 按钮、清空全部对话框）均继承当前会话的温度、思考模式、最大Token、追随问题、系统时间开关。

7. **输入栏和文件附件**：
   - `InputBar()` 使用 `ActivityResultContracts.OpenMultipleDocuments` 同时选择多个文件
   - 文件类型支持：任意文件（`*/*`），Office 文档（docx/doc/xlsx/xls/pptx/ppt）通过 `DocumentParser.parseDocument()` 用 Apache POI 自动解析为文本
   - 图片文件显示缩略图，其他文件显示文件名
   - 文件读取成功后内容拼入输入框，失败则显示文件名引用
   - 已选文件以芯片形式显示在输入框上方，支持逐个移除

8. **API 设置防手滑**：提供商删除按钮已从标签行移除，改为底部独立的"删除此提供商"按钮（红色 OutlinedButton），仅当 providers.size > 1 时显示。模型列表已添加 `.distinct()` 去重。模型测试改为逐个实时显示结果，支持"停止测试"取消。

9. **网络请求**：`streamChat()` 使用 SSE 流式解析，修改时注意保持 `onChunk` 回调的实时性。当前已支持 `max_tokens`、`followupQuestions`（追随问题）参数。

10. **Markdown 渲染**：使用 Markwon 库 + 自定义表格/代码块/LaTeX 解析，修改 `MarkdownText()` 时注意兼容已有格式。表格组件 `MarkdownTable()` 内置"全屏查看"按钮，通过 Intent 启动 `TableFullscreenActivity`。

11. **外观自定义系统**：
    - 所有外观配置存于 `AppConfig` data class
    - 支持：消息字体大小、代码字体大小、表格字体大小、字体缩放、状态栏颜色、AI 气泡颜色、代码块预设主题（dark/monokai/light）或自定义颜色、表头颜色、表格全屏背景色
    - 头像和聊天背景通过 `ActivityResultContracts.GetContent("image/*")` 选择，存储文件路径
    - 主题预设通过 `themePresets` 列表管理，支持浅色/深色主题

12. **会话管理**：
    - 长按会话进入批量管理模式，可多选后批量删除
    - 支持会话置顶（`pinned` 字段），置顶会话排在列表前面
    - 侧边栏顶部有会话搜索框
    - 支持重命名会话

13. **Token 统计**：在消息列表和输入栏之间显示当前会话约计 token 数（总字符数/3）和消息条数。

14. **追随问题**：AI 回复可附带推荐追问问题（`followupQuestions` 字段），用户点击后自动发送。追随问题数据存于 `followupQuestionsMap`（`Map<消息ID, 问题列表>`），不持久化。

15. **记忆系统**：`AppConfig.memoryEnabled` 控制开关，`AppConfig.globalMemory` 存储全局记忆文本。启用时在 system prompt 末尾拼入"全局记忆：{globalMemory}"。

16. **标记为 `@SerializedName("reasoning_content")`**：在 `StreamDelta` 中，思考内容字段使用 Gson 的 `@SerializedName` 注解映射 API 返回的 `reasoning_content` 字段。

17. **TableFullscreenActivity**：这是一个独立的 `ComponentActivity`，在 `AndroidManifest.xml` 中注册。用于在横屏模式下全屏查看表格，通过 Intent 传递 `headers`（ArrayList）、`alignments`（ArrayList<String>）、`rows`（JSON 字符串）三个参数。支持自定义表头颜色和背景色。

18. **DocumentParser**：使用 Apache POI 解析 Office 文档。`supportedExtensions` 定义了支持的格式。解析 docx 时保留标题层级（`#` 标记），解析 xlsx/xls 时保留表格格式（转 Markdown 表格），解析 pptx/ppt 时每页幻灯片输出标题。所有解析结果返回纯文本 + Markdown 格式。

19. **跳过构建验证**：代码修改完成后，不需要运行 `./gradlew assembleDebug` 构建验证，直接交付即可——用户自行测试编译。只有用户显式要求时才执行构建。

---

## 代码风格约定

- **语言**：Kotlin，使用 Compose 声明式 UI
- **包名**：`com.example.myapp`
- **命名**：函数使用 PascalCase（Composable）、变量使用 camelCase
- **状态管理**：`remember { mutableStateOf(...) }` 或 `mutableStateListOf<>()`
- **无注释**：不添加任何注释
- **无 ViewModel**：保持当前直接在 Composable 中管理状态的模式
- **主题**：使用 Material3，支持 Dynamic Color（Android 12+），支持自定义主题色和暗色模式
- **持久化**：统一使用 `SharedPreferences` + Gson，文件名 `"ai_chat_data"`
- **弹窗组件**：使用 `AlertDialog` 或全屏弹窗（`Dialog` + `Scaffold`），后者用于复杂设置界面（如 `AppearanceSettingsDialog`）