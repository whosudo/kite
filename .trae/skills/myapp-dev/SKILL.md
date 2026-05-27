---
name: "myapp-dev"
description: "Android Jetpack Compose AI chat app development guide. Invoke when working on this project to follow conventions: no comments, no ViewModel, state in Composable, SharedPreferences+Gson persistence, Material3 theming."
---

# MyApp Android 开发指南

本项目是一个基于 Jetpack Compose + Material3 的 AI 聊天应用。本指南帮助 AI 助手遵循项目约定，编写风格一致、架构正确的代码。

## 核心约定 (必须遵守)

### 1. 代码风格

- **语言**：Kotlin，使用 Jetpack Compose 声明式 UI
- **命名**：Composable 函数使用 `PascalCase`，变量/函数使用 `camelCase`
- **注释**：不添加任何注释（代码即文档）
- **包名**：`com.example.myapp`

### 2. 架构模式

- **无 ViewModel**：所有状态直接在 Composable 中用 `remember { mutableStateOf(...) }` 或 `mutableStateListOf<>()` 管理
- **单向数据流**：状态定义在顶层 `ChatScreen()` 中，通过参数向下传递给子组件
- **持久化统一**：全部使用 `SharedPreferences` + Gson，文件名 `"ai_chat_data"`

### 3. 弹窗组件

- 简单弹窗：使用 `AlertDialog`
- 复杂设置界面：使用 `Dialog` + `DialogProperties(usePlatformDefaultWidth = false)` + `Scaffold` 实现全屏弹窗（`AppearanceSettingsDialog`、`MemorySettingsDialog` 等）

---

## 数据模型修改规则

### ChatSession / ChatMessage 修改

修改 `ChatSession` 或 `ChatMessage` 时，必须同时更新以下 **4 处**：

```
ChatSession 构造函数参数 → ChatSessionDto 字段 → toDto() → toSession()
```

当前 `ChatSession` Compose 状态字段（新增时参考）：
`title`, `messages`, `temperature`, `thinkingMode`, `maxTokens`, `followupQuestions`, `pinned`, `createdAt`, `updatedAt`, `includeSystemTime`

**新增字段步骤**：
1. 在 `ChatSession` 构造函数添加参数（`val` + `by mutableStateOf`）
2. 在 `ChatSessionDto` 添加对应字段
3. 在 `ChatSession.toDto()` 中序列化新字段
4. 在 `ChatSessionDto.toSession()` 中反序列化新字段
5. 在所有新建会话的地方传入新字段（TopAppBar + 按钮、侧边栏新建按钮、清空全部对话框）

### AppConfig 修改

`AppConfig` 是纯 data class，直接修改即可，无需 DTO 中转。但需同步：
1. 在 `loadAppConfig()` / `saveAppConfig()` 中处理新字段
2. 在所有读取新字段的地方更新代码
3. 考虑是否需要默认值（注意兼容旧数据）

---

## 常见修改场景速查

| 要做什么 | 在哪里改 | 注意事项 |
|---------|---------|---------|
| 修改聊天界面 | `ChatScreen()` 在 Screens.kt | 所有状态在此定义 |
| 修改消息气泡 | `MessageBubble()` | 支持 Markdown/代码块/表格 |
| 添加新的设置项 | `SettingsHubDialog` → 具体弹窗 | 设置逻辑在弹窗内完成 |
| 修改侧边栏 | `SessionSidebar()` | 注意函数签名参数较多 |
| 修改网络请求 | `ApiService.kt` - `streamChat()` | SSE 流式解析，保持 `onChunk` 实时回调 |
| 添加数据持久化 | `Models.kt` 的 `load*`/`save*` 函数 | 注意 Gson 序列化兼容性 |
| 添加文件类型支持 | `DocumentParser.kt` | 使用 Apache POI |
| 修改主题/颜色 | `ui/theme/` 下文件 | Material3 + Dynamic Color |
| 新建全屏页面 | `AndroidManifest.xml` 注册 + Activity | 参考 `TableFullscreenActivity` |

---

## 各文件核心职责

| 文件 | 职责 | 行数参考 |
|------|------|---------|
| [Screens.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Screens.kt) | 所有 UI 组件 + 状态管理 | ~4643 行 |
| [Models.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/Models.kt) | 数据模型 + SharedPreferences 持久化 | ~338 行 |
| [ApiService.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ApiService.kt) | 网络请求（流式/模型获取/搜索） | ~321 行 |
| [DocumentParser.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/DocumentParser.kt) | Office 文档解析（Apache POI） | ~179 行 |
| [TableFullscreenActivity.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/TableFullscreenActivity.kt) | 表格全屏查看 Activity | ~227 行 |
| [MainActivity.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/MainActivity.kt) | 应用入口 | - |
| [ui/theme/Theme.kt](file:///a:/1mycode/Myapp/app/src/main/java/com/example/myapp/ui/theme/Theme.kt) | Material3 主题（Dynamic Color + 自定义） | - |

---

## 持久化键值参考

SharedPreferences key 列表（避免冲突）：

- `sessions` — 所有会话数据
- `providers` — API 提供商列表
- `search_config` — 联网搜索配置
- `app_config` — 全局应用配置（外观、记忆等）
- `active_session` — 当前活动会话 ID
- `selected_provider` — 当前选中的提供商索引
- `selected_model` — 当前选中的模型名
- `auto_scroll` — 自动滚动开关

---

## 构建相关

- **AGP**: 8.1.1
- **Kotlin**: 1.8.10
- **Compose BOM**: 2023.03
- **主要依赖**: OkHttp 4.12, Gson, Markwon, Apache POI
- **构建命令**: `./gradlew assembleDebug`
- **安装命令**: `./gradlew installDebug`

注意：代码修改完成后，除非用户显式要求，否则不需要运行构建验证。