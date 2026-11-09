# Bug 审核流程（Bug Audit Playbook）

> **定位**：本文件是**流程手册**，不是 AI 协作约定。唯一约定文档仍是 `AGENTS.md`，
> 本文件只在"要审 bug"时看。两者冲突时以 `AGENTS.md` 为准。

---

## 0. 为什么要有流程

单点"帮我看看有没有 bug"的产出质量极不稳定：报告里混着**已知可接受现状**、**风格建议**、
**没有触发条件的猜测**，真正的问题反而被埋掉。所以审核必须满足三条：

1. **先立基线**，否则分不清"新引入"和"本来就有"。
2. **分域并行**，每个人只看一小块，才有精力读透而不是扫一眼。
3. **证据先行**，没有 `file:line` + 触发条件 + 最小复现路径的条目，一律不进清单。

---

## 1. 五阶段流程

```
S0 立基线 → S1 分域并行审 → S2 合并去重定级 → S3 逐条验证 → S4 修复+回归 → S5 收口
   (门禁A)                          (门禁B)        (门禁C)
```

### S0 立基线（门禁 A：不认识基线就不审）

```bash
wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_detekt.sh
wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/wsl_test.sh
```

记录三个数字：detekt 新增问题数、单测通过数、当前 `git status` 的改动范围。
**工作区有未提交改动时，审核对象是工作区现状，不是 HEAD**，必须在报告开头写明。

### S1 分域并行审（见 §3 分工）

每个域一个子 agent，**只读**。禁止改文件、禁止跑 gradle、禁止开模拟器
（并发跑 gradle 会抢锁，模拟器会吃光 7.8GB 内存）。

### S2 合并去重定级（门禁 B：无证据不收录）

- 跨域重复条目合并，保留证据最全的那份。
- 命中 §6「已知不报告清单」的直接丢弃。
- 按 §2 定级，P0/P1 单独成表。

### S3 逐条验证（门禁 C：没验证过的 P0/P1 不许动代码）

按成本从低到高：

1. 读代码能确定 → 标「静态确认」。
2. 写一条 JVM 单测能复现 → 优先这么做，复现测试保留为回归测试。
3. 需要 UI/网络 → 本地 WSL 无头模拟器（`AGENTS.md` §2.5），**用完 `emu kill`**。

验证不通过但有合理怀疑的，降级为「待观察」并写明缺什么信息，**不要删**。

### S4 修复 + 回归

- 一次只修一个 bug 簇，不顺手重构。
- 修复必须**落在根因**，不是把症状藏起来。
- 每个修复附一条能失败的测试（先看着它红，再改代码让它绿）。
- 改 UI/协议层后补跑 instrumented（`AGENTS.md` §2.6）。

### S5 收口

- 修复清单回填 §7 记录表。
- **不刷 detekt baseline**（`AGENTS.md` §7.11）。本条是硬约束。
- 若确认某问题属「已知且接受」，把它补进 `AGENTS.md` §7，并在此处登记编号，
  下次不再重复上报。

---

## 2. 严重度定义

| 级别 | 判据 | 处置 |
|---|---|---|
| **P0** | 崩溃、数据丢失、密钥/隐私泄漏、主流程（发消息）彻底不可用 | 立即修，阻塞发布 |
| **P1** | 有明确触发条件的功能性错误；或静默降级导致用户以为成功但实际没生效 | 本迭代修 |
| **P2** | 边界条件、兼容性、性能、体验劣化；不影响正确性但会咬人 | 排期 |
| **P3** | 可维护性、一致性、命名与分层癖好 | 顺手或不做 |

**判级只按"用户可感知的后果"**，不按代码丑不丑。
「这段写得脏但行为正确」= P3。「这段很优雅但会丢用户的会话」= P0。

---

## 3. 分工矩阵（S1 一次派 5 个子 agent）

按**写入冲突**切分是没有意义的（全只读），所以按**依赖方向**切：自底向上，
下层的问题会让上层的结论失真，因此下层先审、结论优先采信。

| # | 域 | 负责文件 | 核心追问 |
|---|---|---|---|
| A | 协议与网络 | `ApiService.kt` `ApiProtocols.kt` `NetModels.kt` `KeyStats.kt` `KeyRotationPolicy.kt` `ThinkingParams.kt` `ModelSpecs.kt` | 请求体/响应解析错位、状态码语义、轮换误判、超时与重试、JSON 缺字段 |
| B | Agent 与工具 | `agent/*.kt`（8 个）`ChatCoreStore.kt` `ToolRegistry.kt` | 工具契约、审批门绕过、参数夹紧、事件流遗漏、空结果兜底、状态落盘 |
| C | 状态与持久化 | `ChatViewModel.kt` `Persistence.kt` `data/*.kt` `Models.kt`（DTO 部分）`MemoryStore.kt` `NewSessionFactory.kt` `Outbound*.kt` `AlternativeReplies.kt` `OpeningLine.kt` `SendDecisions.kt` | DTO 往返丢字段、key 未落盘、并发写、下标错位、平行数组 |
| D | UI / Compose | `Screens.kt` `MainActivity.kt` `TableFullscreenActivity.kt` `ui/**` | 协程泄漏、重复副作用、`remember`/`LaunchedEffect` 键错、索引越界、弹窗生命周期、主线程 IO |
| E | 横切与工程化 | 构建脚本、`config/detekt`、`.github/workflows`、`app/src/test/**`、`Assets`/依赖 | 发布配置、依赖冲突、测试假绿、资源泄漏、性能热点、文档与代码漂移 |

**域外声明**：A 不管 UI；D 不管网络；C 不管 Compose 渲染。发现域外问题只记一句
「疑似属于 X 域」并交给对应 agent，不展开。

---

## 4. 审查员合约（每个子 agent 必须遵守）

**必须做到**

- 每条结论带 `文件:行号` + **原始代码片段**（不超过 10 行）。
- 写清**触发条件**：什么样的输入/操作序列会踩到。
- 写清**后果**：用户会看到什么（不是"可能有问题"，是"会白屏/会丢会话/会 404"）。
- 标**确认程度**：高（读代码即可断定）/ 中（逻辑推断）/ 低（怀疑）。
- 给**验证方式**：一句可执行的话或一条单测骨架。
- 找不到就写「本域无发现」。**凑数比空手更糟。**

**禁止**

- 禁止修改任何文件、禁止跑 gradle、禁止开模拟器。
- 禁止报告 §6 清单里的已知现状。
- 禁止把"代码风格"包装成 bug。
- 禁止用"可能""也许"当结论的落点（可以描述不确定性，但必须给出判断）。
- 禁止只给建议不给证据（"建议加个 try-catch"不是 bug 报告）。

**输出格式**

```markdown
### [P1] 一句话结论
- 位置：`ApiProtocols.kt:412`
- 代码：
  ```kotlin
  …
  ```
- 触发：…
- 后果：…
- 确认程度：高
- 验证：…
- 建议：…（≤3 行，不写代码）
```

---

## 5. 合并规则

1. 同一根因的多个症状**合成一条**，症状列为"表现"。
2. 两条证据冲突时，以能跑出来的那条为准；跑不出来就标"待观察"。
3. 优先级只升不降：域内说 P2、跨域证据显示会丢数据 → 提到 P0/P1。
4. 最终清单按 P0 → P1 → P2 排序，P3 只在末尾汇总一行数量。

---

## 6. 已知不报告清单

以下问题已在 `AGENTS.md` 明确记录为「现状」或「已接受」，**不作为 bug 上报**。
只允许在"是否该升级为待办"的讨论里提一句。

| 项 | 出处 |
|---|---|
| 签名 keystore 与明文密码入库 | §7.7（明确接受） |
| 旋屏重建丢全部 UI 状态（43 个 `remember`） | §4.1（已知，抽 ViewModel 属行为变更） |
| `isKnown()` 导致单独取消「支持图片」被忽略 | §4.3（已知缺口，需先定产品意图） |
| `resetDefaultSessionSettings` / `copyBuiltInAsCustom` 无 UI 入口 | §4.2（已知缺口，补入口属新功能） |
| 4 处 SSE 读循环未统一 | §4.4（已知未统一，暂不动） |
| 两个 OkHttpClient 超时策略不同 | §4.4（刻意设计） |
| `LongMethod`/`FunctionNaming` 等存量 207 条 | §7.6、§7.11（baseline 已登记） |
| 版本号仍为 1.1 | §7.12（发布前递增） |
| instrumented 不进 GitHub Actions | §7.9（已实测失败） |

**反例**：`AppConfig` 改完不落盘导致重启丢失 —— 这**不是**已知现状，
`AGENTS.md` §4.1 只是描述了收口约定，漏收口依然是 bug，必须上报。

---

## 7. 本轮记录

| 日期 | 基线 | 审核范围 | P0 | P1 | P2 | 备注 |
|---|---|---|---:|---:|---:|---|
| 2026-11-09 | 工作区未提交（Calm Paper 重设计） | 全仓 70 文件，5 域并行 | 2 | 7 | 14 | 结论见 `docs/bug-audit-2026-11-09.md`；P3 5 项 |
| 2026-11-09（模拟器复核） | 同上 + 真实中转站 / Tavily | 18 个 JVM 复现测试 + 无头模拟器 UI 走查 | 2 | 9 | 14 | 见报告 §9；**1 条原 P2 被实测推翻**，**新发现 2 条 P1** |
| 2026-11-09（当晚修复） | 同上 | 修复 4 条目 + 1 自检防线，全部模拟器复验 | 0 | 5 | 13 | 见报告 §10 |
| 2026-11-09（第二轮） | 同上 | 剩余全部：5 条 P1 + 8 条 P2/P3，逐条回归测试 | 0 | 0 | 5 | 见报告 §11；**19 个测试全部反转为回归测试** |

> 表格中的 P 级只统计**新发现且未被 §6 清单排除**的条目。逐条证据、已亲验标记、修复顺序都在报告文件里。

---

## 9. 模拟器复核（2026-11-09 晚）

在 WSL 无头模拟器（std33）上装了 debug 包，用 `.env` 里的真实中转站
（`https://token.sensenova.ai/v1`，模型 `sensenova-6.8-flash-lite`，Chat Completions）
与 Zed MCP 配置里的 Tavily key 做了端到端走查。产物：

- 复现测试：`app/src/test/java/com/example/myapp/AuditVerificationTest.kt`，**19 个测试方法全绿**
- 走查方式：`adb` + `uiautomator dump` 逐屏定位控件坐标后点击。密钥只从设备 prefs 读取，未在任何脚本里硬编码；临时走查脚本已清理、不入库（回归保护由上面的 JVM 测试承担）

### 9.1 被模拟器**直接证实**的条目

| 条目 | 证据 |
|---|---|
| **BUG-03 搜索上下文从未发给模型** | 实测消息顺序 `[user, search, assistant]`；Tavily 确实返回结果（查 "pi" 拿到 Pi - Wikipedia；查 "what is the date today" 拿到 "Today's Date is Mon Nov 09 2026"），界面渲染了「搜索到 N 条结果」卡片，但推演链显示加工内容挂到 `search` 消息上、被 `ApiService.kt:157` 过滤 → 蒸发。已固化为 `bug03_emulatorObservedOrder_searchContextNeverSent` |
| **P1-3 删光会话后发送静默无效** | 注入 `sessions=[]` + `active_session=""`，重启后 App 自生成孤儿 id；走 UI 输入并点发送，20 秒内界面**零变化**（无气泡、无报错、输入框内容保留）。已固化为 `p13_sendIsSilentNoopWhenActiveSessionMissingFromList` |
| **P1-4 同名附件编辑后崩溃** | logcat 实锤：`java.lang.IllegalArgumentException: Key "IMG_0001.JPG" was already used`，发生在点「编辑 → 重新发送」的时刻。已固化为 `p14_attachmentKeysCollapseAfterEdit` |
| **BUG-01 的第二种触发形态** | 注入结构不完整的附件 JSON 后 App 启动即崩：`NullPointerException: Parameter specified as non-null is null: method ScreensKt.fileTypeEmoji, parameter ext`。同一根因（Gson 不执行 Kotlin 默认值）在 UI 层的第二条爆点 |

### 9.2 被模拟器**推翻**的条目

| 条目 | 结论 |
|---|---|
| P2-1 Anthropic `message_stop` 子串截断 | **不成立**。JSON 字符串内的引号被转义为 `\"`，裸子串 `"message_stop"` 匹配不到，不会提前 break。测试已反转为回归护栏（`bug06_anthropicMessageStopSubstringDoesNotTruncate`）。该写法确实脆弱，降级为「加固项」 |

### 9.3 模拟器**新发现**的条目（原报告没有）

| 条目 | 证据 |
|---|---|
| **新 P1：新对话后首次发送，回复落盘但 UI 不刷新** | 两次独立复现：点「新对话」→ 发送 → 等 25~30 秒，界面只显示 user 气泡与搜索卡片，assistant 气泡**始终不出现**；prefs 里 3 条消息已全部落盘；force-stop 重启后回复立即正常显示。**对照组**：不点新对话、在已有会话里直接发送 → `🤖 Red, blue, and green.` + `358 tokens` 即时正常显示。根因：`Screens.kt:558-564` 在组合期执行 `sessions.add` 且未同步 `activeSessionId`，UI 实例与发送路径查找的实例分叉。已固化为 `newP1_freshSessionUiBindingDivergesFromPersistedInstance` |

### 9.4 顺带确认（非 bug）

- 真实中转站链路完全正常（流式、token 统计、思考分离都工作）
- Tavily key 有效，App 的 `searchTavily` 请求方式与直连 API 一致
- 「流式输出」开关**能**正常写入 prefs（需先关闭弹窗才保存，`applySettings()` 挂在 `onDismissRequest`）——原 P1-7「开关无效」的现象实际由 9.3 的新 P1 造成
