# Kite

本地优先的多服务商 AI 聊天客户端，Android 原生实现（Kotlin + Jetpack Compose，单模块 `app/`）。

支持接入多家大模型服务商、流式对话、Agent 工具调用、长期记忆、联网搜索、文档解析与 Markdown/LaTeX 渲染。所有会话与配置都保存在本机。

> 本项目由作者与 AI 编程助手协作完成（Made by me and my agent）。

## 功能

- **多服务商**：13 个内置模板，可自定义 baseUrl / 协议 / 模型
- **三种线协议**：OpenAI Chat Completions、Anthropic Messages、OpenAI Responses
- **多 API Key**：自动轮换、失败转移、冷却退避、可用性体检
- **思考模式**：按供应商"方言"下发开启 / 关闭信号（关闭时显式下发）
- **Agent**：原生 function-calling 工具循环，内置 33 个工具
- **模型元数据**：上下文窗口 / 最大输出 / 视觉 / 推理 / 显示名 / 启用 / 置顶
- **长期记忆**：结构化条目 + 1500 字符预算渐进披露
- **角色预设**：56 个内置，支持自定义与导入导出
- **联网**：多引擎搜索 + 网页抓取 + 抓取规则
- **文档解析**：docx / xlsx / pptx（Apache POI）
- **渲染**：Markdown、表格（横屏全屏）、LaTeX 公式、流式增量渲染
- **其他**：备选回复、自动生成标题、消息编辑/删除、请求日志、全量导入导出、7 套主题与外观自定义

## 技术栈

| 组件 | 版本 |
|---|---|
| Gradle / AGP / Kotlin / Compose compiler | 8.0 / 8.1.1 / 1.8.10 / 1.4.3 |
| compileSdk / targetSdk / minSdk | 33 / 33 / 26 |
| Compose BOM / material3 | 2023.03.00 |
| OkHttp（测试用 mockwebserver） | 4.12.0 |
| Gson / coroutines | 2.10.1 / 1.7.3 |
| Markwon（含 ext-latex / ext-tables） | 4.6.2 |
| Jsoup | 1.17.2 |
| Apache POI（poi + poi-ooxml） | 5.2.5 |
| detekt | 1.23.1 |

依赖版本统一登记在 `gradle/libs.versions.toml`，`app/build.gradle.kts` 只写 `libs.xxx` 别名。

## 工程与测试

- `main/` 70 个 Kotlin 文件、约 2.1 万行；`test/` 36 个测试类 643 个用例；`androidTest/` 3 个测试类 22 个用例
- detekt 静态检查（只卡新增问题，存量登记在 `app/detekt-baseline.xml`）
- `.githooks/pre-commit`：提交前自动跑 detekt + 单测（启用：`git config core.hooksPath .githooks`）
- GitHub Actions：
  - `ci.yml`：push / PR 触发 detekt + JVM 单测 + `assembleRelease`
  - `release.yml`：打 tag `v*` 或手动触发，构建并自动发布 GitHub Release（附签名 APK）

## 构建

环境要求：JDK 17、Android SDK（compileSdk 33）、Gradle Wrapper（仓库自带）。

```bash
./gradlew assembleDebug        # 调试包
./gradlew assembleRelease      # 发布包（需要签名配置，见下）
./gradlew testDebugUnitTest    # JVM 单测
./gradlew detekt               # 静态检查
```

仓库里的 `wsl_*.sh` 是作者本地的 WSL 构建 / 检查脚本，可忽略，直接用 Gradle 命令即可。

### 签名

签名材料**不入库**。本地构建 release 包时，在 `~/.gradle/gradle.properties` 中配置：

```properties
KITE_KEYSTORE_FILE=app/release.keystore
KITE_STORE_PASSWORD=<密码>
KITE_KEY_ALIAS=<alias>
KITE_KEY_PASSWORD=<密码>
```

未配置时 release 构建跳过签名（产物为未签名 APK）。CI 从 GitHub Secrets（`KEYSTORE_BASE64` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`）解码注入。

## 目录结构

```
app/src/main/java/com/example/myapp/
├── MainActivity.kt / Screens.kt      # 入口与页面
├── ApiService.kt / ApiProtocols.kt   # 三种线协议、流式解析
├── agent/                            # Agent 工具循环与内置工具
├── data/                             # 仓库层（Prefs / 预设 / 记忆）
├── ui/                               # chat / markdown / settings / theme / components
└── ...
docs/                                 # bug-audit 记录与审计手册
```

## 说明

- 会话与配置保存在本机 SharedPreferences，不上传任何服务器
- 详细协作约定、架构说明与已知坑见 [`AGENTS.md`](AGENTS.md)
