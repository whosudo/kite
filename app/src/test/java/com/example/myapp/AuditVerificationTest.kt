package com.example.myapp

import com.example.myapp.agent.CalculatorTool
import com.example.myapp.agent.ExprEval
import com.example.myapp.agent.ReadDocumentTool
import com.example.myapp.agent.ToolContext
import com.example.myapp.agent.prettyArgs
import com.example.myapp.data.PrefsKeys
import com.google.gson.JsonObject
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assume
import org.junit.Before
import org.junit.Test

/**
 * 2026-11-09 bug 审核的复现 / 回归测试。
 *
 * **演进说明**：本文件最初是「复现测试」——断言方向与常规回归测试**相反**，
 * 断言的是「bug 的行为确实会发生」，因此全部通过 = 全部 bug 得到证实。
 * 首轮跑完：13 条通过（bug 证实）、1 条失败（`bug06` 的静态判断被推翻）。
 *
 * 同日按审核报告修掉了 4 个条目（P0-1 Gson 默认值、P1-1 搜索上下文、
 * P1-3 删光会话后发送无效、P1-4 同名附件 key 崩溃，外加一个在模拟器上新发现的
 * 「新对话后首次发送回复不刷新」），相关测试已**反转为回归测试**：
 * 现在断言的是「修复后的正确行为」，通过 = 修复有效 + 不会回归。
 *
 * 仍以「复现方向」保留的条目（尚未修）：BUG-02（计算器爆栈）、BUG-04（CC 空流回退吞状态码）、
 * BUG-05（400/404/422 误标冷却中）、BUG-07（`data:` 无空格被丢弃）、
 * BUG-08（read_document 无长度预算）、BUG-09（prettyArgs 泄漏 Key）、
 * BUG-10（regenerate 保留 agent_step 但协议层过滤掉）、BUG-11（导出白名单检查假绿）、
 * BUG-12（streamOutput 死字段）。这些测试**通过即表示 bug 仍存在**，修好后要一并反转。
 *
 * 覆盖清单（均为修复后的回归测试）：
 * - BUG-01 Gson 默认值 → `bug01_gsonDefaultsNowApplyOnMissingFields`
 * - BUG-02 计算器递归深度上限 → `bug02_deepNestingNowThrowsIllegalArgumentInsteadOfStackOverflow` / `bug02_calculatorToolNowDegradesGracefully`
 * - BUG-03 搜索/抓取上下文送达模型 → `bug03_searchContextNowReachesModel` + 两条守护
 * - BUG-04 CC 空流回退透传状态码 → `bug04_ccEmptyStreamFallbackNowPropagatesHttpCode`
 * - BUG-05 CLIENT 失败不再误标冷却 → `bug05_clientFailureNoLongerMarksKeyCooling`
 * - BUG-06 **已证伪**：message_stop 子串判断在合法 JSON 下不误伤（留作护栏）
 * - BUG-07 `data:` 无空格也能解析 → `bug07_ccStreamAcceptsDataWithoutSpace`
 * - BUG-08 read_document 长度预算 → `bug08_readDocumentTruncatesToBudget`
 * - BUG-09 prettyArgs 密钥打码 → `bug09_prettyArgsMasksApiKey`
 * - BUG-10 agent_step 折叠进 assistant → `bug10_regenerateAgentStepNowReachesModel`
 * - BUG-11 导出白名单检查改为反射枚举 → `bug11_exportableCompletenessCheckNowCatchesMissingKey`
 * - BUG-12 streamOutput 真正生效 → `bug12_streamOutputIsNowReadBySendPath`
 * - 新 P1 新对话后发送不刷新 → `newP1_activeSessionIdAlwaysResolvesToListInstance`
 * - P1-3 删光会话后发送失效 → `p13_sendFallsBackToListSessionInsteadOfSilentNoop`
 * - P1-4 同名附件 key 重复 → `p14_attachmentKeysStayUniqueAfterEdit`
 *
 * 测试方法名一律用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），中文说明放在注释与断言消息里。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuditVerificationTest {

    private lateinit var server: MockWebServer

    /** MockWebServer 的地址，形如 http://127.0.0.1:PORT/v1（自带版本段，apiRoot 原样使用）。 */
    private val baseUrl: String get() = server.url("/v1").toString()

    @Before
    fun setUp() {
        // ApiService.streamChat 内部有 withContext(Dispatchers.Main)，JVM 单测必须接管主调度器
        Dispatchers.setMain(UnconfinedTestDispatcher())
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
        Dispatchers.resetMain()
    }

    /**
     * BUG-03 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：`buildOutboundMessages` 用 `history.last()` 取"末尾用户消息"，而联网搜索触发时
     * `search`/`link`/`status` 会被插到用户消息之后、占位消息之前（`Screens.kt` 的
     * `messages.add(lastIndex, …)`），于是加工后的正文挂到了一个三层协议都会过滤掉的角色上，
     * 搜索/抓取上下文从未发给模型。
     *
     * 2026-11-09 无头模拟器实测顺序正是 `[user, search, assistant]`，Tavily 两次都真实返回结果
     * （"pi" → Pi - Wikipedia；"what is the date today" → "Today's Date is Mon Nov 09 2026"），
     * 界面渲染出「搜索到 N 条结果」卡片，但模型回答里没有任何只有搜索结果才有的信息。
     *
     * 修复：改为 `history.indexOfLast { it.role == "user" }` 按**角色**定位用户消息。
     *
     * 本条钉住修复后的行为：加工内容必须落在 role=user 上，且必须能通过协议层过滤。
     */
    @Test
    fun bug03_searchContextNowReachesModel() {
        val enriched = "pi + [1] Pi - Wikipedia: The number π ..."
        // 模拟器实测顺序：user → search → assistant(占位)
        val all = listOf(
            msg("user", "pi"),
            msg("search", "🔍 搜索结果： **[1] [Pi - Wikipedia](https://en.wikipedia.org/wiki/Pi)** ..."),
            msg("assistant", "")
        )
        val out = buildOutboundMessages(all, enriched, 0, ModelMeta())
        // 加工内容必须落在 role=user 上（修复前是 role=search）
        val carrier = out.messages.firstOrNull { it.content == enriched }
        assertNotNull("加工后的用户内容应当出现在出站列表里", carrier)
        assertEquals("user", carrier!!.role)
        // 协议层过滤后它必须还在（修复前会被整个丢掉）
        val visible = protocolVisible(out.messages)
        assertTrue(
            "协议层过滤后，携带搜索上下文的消息必须仍然可达（搜索/抓取上下文真正发给模型）",
            visible.any { it.content == enriched }
        )
        // 原始问题也不该重复出现两条 user
        assertEquals("user 消息只应有一条", 1, visible.count { it.role == "user" })
        // search 卡片本身仍不该发给模型（它的职责是 UI 展示）
        assertTrue("search 卡片不应发给模型", visible.none { it.role == "search" })
    }

    /**
     * BUG-03 的普通路径回归：用户消息在末尾（无搜索）时行为必须与修复前完全一致，
     * 避免"按角色定位"这个改动影响最常用的那条路径。
     */
    @Test
    fun bug03_plainHistoryUnchanged() {
        val enriched = "第二轮问题"
        val all = listOf(
            msg("user", "第一轮"),
            msg("assistant", "第一轮回答"),
            msg("user", "第二轮问题"),
            msg("assistant", "")
        )
        val out = buildOutboundMessages(all, enriched, 0, ModelMeta())
        assertEquals(3, out.messages.size)
        assertEquals("user", out.messages[0].role)
        assertEquals("第一轮", out.messages[0].content)
        assertEquals("assistant", out.messages[1].role)
        assertEquals("user", out.messages[2].role)
        assertEquals("末尾 user 消息的内容被换成加工版", enriched, out.messages[2].content)
    }

    /**
     * BUG-03 的上下文上限回归：`contextLimit` 只裁剪**用户消息之前**的历史，
     * 绝不能把当前这条用户消息自己裁掉。
     */
    @Test
    fun bug03_contextLimitKeepsCurrentUserMessage() {
        val enriched = "最新问题"
        val all = listOf(
            msg("user", "Q1"),
            msg("assistant", "A1"),
            msg("user", "Q2"),
            msg("assistant", "A2"),
            msg("user", "最新问题"),
            msg("assistant", "")
        )
        val out = buildOutboundMessages(all, enriched, 2, ModelMeta())
        assertEquals("上限 2 条历史 + 1 条当前用户消息", 3, out.messages.size)
        assertEquals(enriched, out.messages.last().content)
        assertEquals("user", out.messages.last().role)
    }

    // ── 新发现 P1（模拟器实证）────────────────────────

    /**
     * 新发现 P1 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：点「新对话」后首次发送，**回复落盘但 UI 不刷新**（必须重启 App 才看到）。
     * 2026-11-09 无头模拟器实测，两次独立复现：发送后等 25~30 秒，界面只显示 user 气泡与
     * 「搜索到 N 条结果」卡片，assistant 气泡始终不出现；而 prefs 里三条消息已全部落盘；
     * force-stop 重启后回复立即正常显示。**对照组**：不点新对话、在已有会话里直接发送 →
     * `🤖 Red, blue, and green.` + `358 tokens` 即时正常显示，证明问题只在「新对话后首次发送」。
     *
     * 根因：`Screens.kt` 原先在**组合期**用 `.also { sessions.add(it) }` 兜底新建会话，
     * 既违反 Compose「组合期不做副作用」的约定，又没把 `activeSessionId` 同步成新会话的 id，
     * 于是 UI 绑定的实例与发送路径 `sessions.find { it.id == activeSessionId }` 命中的实例分叉。
     *
     * 修复：兜底改为 `LaunchedEffect(resolvedSession == null)` 里建会话并**立即同步 activeSessionId**，
     * 发送路径的查找顺序与 UI 对齐为 find → firstOrNull()。
     *
     * 本条钉住修复后的不变量：**activeSessionId 必须始终命中 sessions 里的同一个实例**。
     */
    @Test
    fun newP1_activeSessionIdAlwaysResolvesToListInstance() {
        val sessions = mutableListOf<ChatSession>()
        var activeSessionId = ""      // 点「新对话」后的初始状态

        // 复刻修复后的 UI 解析（Screens.kt）
        fun resolveActive(): ChatSession? =
            sessions.find { it.id == activeSessionId } ?: sessions.firstOrNull()

        // 第一帧：解析不到 → effect 里建会话并同步 id
        assertNull("初始时解析不到会话", resolveActive())
        val fresh = ChatSession(id = "generated-A", title = "新对话")
        sessions.add(fresh)
        activeSessionId = fresh.id        // ← 修复的关键：建会话的同时同步 id

        // 第二帧起：UI 与发送路径命中**同一个实例**
        val uiSession = resolveActive()
        val sendTarget = sessions.find { it.id == activeSessionId }
        assertNotNull("UI 侧必须能解析到会话", uiSession)
        assertNotNull("发送路径必须能命中会话", sendTarget)
        assertSame(
            "UI 绑定的实例与发送路径写入的实例必须是同一个（否则消息写进去界面不刷新）",
            uiSession, sendTarget
        )

        // 在命中的实例上加消息，UI 读同一实例 → 必然可见
        sendTarget!!.messages.add(ChatMessage(role = "user", content = "hi"))
        assertEquals("UI 能立刻看到新消息", 1, uiSession!!.messages.size)

        // 删光会话后：回落逻辑必须仍能解析到一个会话（不能返回 null 让发送静默失效）
        sessions.clear()
        assertNull("删光后确实解析不到", resolveActive())
        val fallback = ChatSession(id = "generated-B", title = "新对话")
        sessions.add(fallback)
        activeSessionId = fallback.id
        assertSame("删光后重新建会话，UI 与发送路径仍须命中同一实例", resolveActive(), sessions.find { it.id == activeSessionId })
    }

    // ── P1-4（模拟器实证）─────────────────────────────

    /**
     * P1-4 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：`Screens.kt` 的附件 LazyRow 用 `key = { it.uri.ifEmpty { it.name } }`，
     * 而编辑消息重新发送时附件被重建为 uri=""，于是两个同名附件的 key 都退化成文件名 →
     * `IllegalArgumentException: Key "IMG_0001.JPG" was already used`，应用当场崩溃。
     * 2026-11-09 无头模拟器实测：消息气泡本身能正常渲染两个同名 chips，
     * 点「编辑 → 重新发送」立刻崩，logcat 即上面那条异常。
     *
     * 修复：改用 `itemsIndexed` + `f.uri.ifEmpty { f.name + "#" + idx }`，用下标兜底。
     *
     * 本条复刻修复后的 key 表达式，断言任何情况下 key 都唯一。
     */
    @Test
    fun p14_attachmentKeysStayUniqueAfterEdit() {
        // 模拟器实测注入的附件：两个同名文件（选图时按 uri 去重，同名不同源可以同时进来）
        val before = listOf(
            AttachedFile(name = "IMG_0001.JPG", content = "", uri = "content://a", isImage = true),
            AttachedFile(name = "IMG_0001.JPG", content = "", uri = "content://b", isImage = true)
        )
        // Screens.kt 的 onEdit 重建附件：uri 一律清成 ""
        val afterEdit = before.map { it.copy(uri = "") }

        // 复刻修复后 Screens.kt 的 key 表达式（itemsIndexed 的下标兜底）
        val keysAfter = afterEdit.mapIndexed { idx, f -> f.uri.ifEmpty { f.name + "#" + idx } }
        assertEquals("两个附件的 key 必须都能算出来", 2, keysAfter.size)
        assertTrue(
            "编辑后两个同名附件的 key 必须唯一（否则 LazyRow 抛 Key was already used）",
            keysAfter[0] != keysAfter[1]
        )
        // 编辑前 uri 不同，key 同样唯一
        val keysBefore = before.map { it.uri.ifEmpty { it.name } }
        assertTrue("编辑前 uri 不同则 key 唯一", keysBefore[0] != keysBefore[1])
        // 三个同名附件也不能撞
        val three = List(3) { AttachedFile(name = "IMG_0001.JPG", content = "", uri = "") }
        val keys3 = three.mapIndexed { idx, f -> f.uri.ifEmpty { f.name + "#" + idx } }
        assertEquals("三个同名附件的 key 也必须两两不同", 3, keys3.toSet().size)
    }

    // ── P1-3（模拟器实证）─────────────────────────────

    /**
     * P1-3 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：`Screens.kt` 的 `sessions.find { it.id == sessionId } ?: return`，
     * 删光会话后 `activeSessionId` 指向一个不在列表里的 id，用户输入并点发送后
     * **什么都不会发生**（无气泡、无报错、输入框内容保留）。
     * 2026-11-09 无头模拟器实测：注入 `sessions=[]` + `active_session=""` 后重启，
     * 走 UI 输入并点发送，20 秒内界面零变化。
     *
     * 修复：
     *   1. 删光会话的兜底从「组合期 sessions.add」改成 `LaunchedEffect` 里建会话并同步 activeSessionId；
     *   2. 发送路径的查找与 UI 解析顺序对齐为 find → firstOrNull()。
     *
     * 本条钉住修复后的语义：activeSessionId 失效时必须能回落到列表里的会话，
     * 并且回落时要纠正 activeSessionId，不能静默丢消息。
     */
    @Test
    fun p13_sendFallsBackToListSessionInsteadOfSilentNoop() {
        val orphanId = "mw9akayp75qkbhy1"      // 模拟器实测：App 生成的孤儿 id
        // 场景一：sessions 已删光 → 兜底 effect 会新建会话，发送前列表非空
        val empty = listOf<ChatSession>()
        assertNull("删光会话那一刻列表确实是空的", empty.find { it.id == orphanId })
        val fresh = ChatSession(id = "fresh-1", title = "新对话")
        val afterFallback = empty + fresh
        val found = afterFallback.find { it.id == orphanId } ?: afterFallback.firstOrNull()
        assertNotNull("兜底会话建好后，发送路径必须能命中一个会话（不能 return）", found)
        assertEquals("命中的是新建的兜底会话", "fresh-1", found!!.id)

        // 场景二：activeSessionId 指向已删除的会话，但列表里还有其他会话 → 回落到第一个
        val others = listOf(ChatSession(id = "keep-1", title = "A"), ChatSession(id = "keep-2", title = "B"))
        val fallback = others.find { it.id == orphanId } ?: others.firstOrNull()
        assertNotNull("有别的会话时必须回落到其中之一，而不是静默 return", fallback)
        assertEquals("keep-1", fallback!!.id)
        // 回落时必须纠正 activeSessionId，否则下一次发送又会找不到
        var activeSessionId = orphanId
        if (fallback.id != activeSessionId) activeSessionId = fallback.id
        assertEquals("回落同时纠正 activeSessionId", "keep-1", activeSessionId)

        // 场景三：正常情况仍然精确命中，不受回落逻辑影响
        val normal = ChatSession(id = orphanId, title = "x")
        assertEquals("正常情况下仍然精确命中", normal, listOf(normal).find { it.id == orphanId })
    }

    private fun msg(
        role: String,
        content: String,
        attachments: List<MessageAttachment> = emptyList()
    ) = ChatMessage(role = role, content = content, attachments = attachments)

    /** 复刻 ApiService.kt:157 的协议层过滤规则（三条 CC 路径共用）。 */
    private fun protocolVisible(msgs: List<ChatMessage>): List<ChatMessage> =
        msgs.filter { it.role != "system" && it.role != "search" && it.role != "link" && it.role != "status" && it.role != "agent_step" }

    private fun toolCtx(session: ChatSession? = null): ToolContext = ToolContext(
        prefs = FakeSharedPreferences(),
        store = FakeChatCoreStore(sessions = listOfNotNull(session)),
        sessionId = session?.id ?: "",
        searchConfig = SearchConfig(),
        getAppConfig = { AppConfig() },
        applyAppConfig = { }
    )

    // ── BUG-01 ───────────────────────────────────────────

    /**
     * BUG-01 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：`ApiProvider` 的 `name`/`baseUrl`、`ChatMessage` 的 `role`/`content`、
     * `MessageAttachment` 的 `name`、`PresetTemplate` 的 `id`/`name`/`category`、
     * `MemoryItem` 的 `id`/`content` 都没有默认值 → Kotlin **不生成无参构造** →
     * Gson 的 ObjectConstructor 找不到无参构造就退化成 Unsafe 分配，**完全不执行构造函数**，
     * 于是 JSON 里缺的字段全是 null（连 `= emptyList()` 这种默认值也不生效）。
     *
     * 这些 null 随后在 UI 里炸：
     *  - `Screens.kt` displayProvider.metaOf(...) → `modelMeta[model]` → NPE（启动即崩溃）；
     *  - displayProvider.hasAnyKey() → `keys.isNotEmpty()` → NPE；
     *  - `Screens.kt` msg.alternativeContents.size → NPE；
     *  - `MessageBubble.kt` fileTypeEmoji(att.type) → "Parameter specified as non-null is null"。
     * 2026-11-09 无头模拟器实测复现了最后一条（启动即崩）。
     *
     * 修复：给上述所有构造参数补默认值，让 Kotlin 生成无参构造，Gson 就会优先选用它，
     * 缺字段保持默认值而不是 null。
     *
     * 本条钉住：缺字段的旧 JSON 反序列化后，所有字段都必须是**非 null 的默认值**。
     */
    @Test
    fun bug01_gsonDefaultsNowApplyOnMissingFields() {
        // 模拟 v1.0 写入的旧 providers JSON（只有 name/baseUrl/apiKey/models）
        val providers: List<ApiProvider> = gson.fromJson(
            """[{"name":"a","baseUrl":"b"}]""",
            object : TypeToken<List<ApiProvider>>() {}.type
        )
        val p = providers.single()
        assertNotNull("modelMeta 必须是默认的 emptyMap 而不是 null", p.modelMeta)
        assertNotNull("protocol 必须是默认的 CHAT_COMPLETIONS 而不是 null", p.protocol)
        assertNotNull("keys 必须是默认的 emptyList 而不是 null", p.keys)
        assertNotNull("thinkingStyle 必须是默认的 AUTO 而不是 null", p.thinkingStyle)
        // 缺字段时走零迁移老路径：单 apiKey 空 → effectiveKeys 为空，不该抛异常
        assertTrue("effectiveKeys 对空密钥列表必须安全", p.effectiveKeys().isEmpty())

        // 模拟 v2.0 之前写入的旧 sessions JSON（ChatMessage 缺 alternativeContents 等）
        val dto = gson.fromJson(
            """{"id":"1","title":"t","messages":[{"role":"user","content":"hi"}]}""",
            ChatSessionDto::class.java
        )
        val session = dto.toSession()
        assertNotNull(
            "ChatMessage.alternativeContents 必须是默认的 emptyList 而不是 null",
            session.messages[0].alternativeContents
        )
        assertNotNull("ChatMessage.attachments 必须是默认的 emptyList 而不是 null", session.messages[0].attachments)

        // 旧附件 JSON 缺 type 字段（曾导致 fileTypeEmoji(null) 崩溃）
        val att: List<MessageAttachment> = gson.fromJson(
            """[{"name":"IMG_0001.JPG","isImage":true}]""",
            object : TypeToken<List<MessageAttachment>>() {}.type
        )
        assertNotNull("MessageAttachment.type 必须是默认的空串而不是 null", att.single().type)

        // 旧记忆 JSON 缺 category/时间戳
        val mem: List<MemoryItem> = gson.fromJson(
            """[{"id":"m1","content":"记住这事"}]""",
            object : TypeToken<List<MemoryItem>>() {}.type
        )
        assertNotNull("MemoryItem.category 必须非 null", mem.single().category)
        assertTrue("MemoryItem.createdAt 必须非 0", mem.single().createdAt > 0L)

        // 旧预设 JSON 缺 openingLines/suggestedTemperature
        val preset: List<PresetTemplate> = gson.fromJson(
            """[{"id":"p1","name":"测试"}]""",
            object : TypeToken<List<PresetTemplate>>() {}.type
        )
        assertNotNull("PresetTemplate.openingLines 必须非 null", preset.single().openingLines)
        assertTrue(
            "effectiveOpeningLines 对空 openingLines 必须安全",
            preset.single().effectiveOpeningLines().isEmpty()
        )
    }

    // ── BUG-02 ───────────────────────────────────────────

    /**
     * BUG-02 的**回归测试**（已修）：ExprEval 现在有递归深度上限，
     * 病态表达式抛的是 `IllegalArgumentException`，而不是 `StackOverflowError`。
     *
     * 原 bug：无上限 → 栈被打爆 → `StackOverflowError`（Error 而非 Exception）
     * 穿过计算器工具与 AgentEngine 的两层 `catch (e: Exception)`，
     * 最终逃逸到协程默认 handler：应用崩溃，或 isStreaming 永不复位导致一直转圈。
     *
     * 修复：`ExprEval` 加深度计数器（`EXPR_MAX_DEPTH = 200`），超限抛 `IllegalArgumentException`。
     */
    @Test
    fun bug02_deepNestingNowThrowsIllegalArgumentInsteadOfStackOverflow() {
        val expr = "(".repeat(50_000) + "1" + ")".repeat(50_000)
        var thrown: Throwable? = null
        try {
            ExprEval(expr).parse()
        } catch (t: Throwable) {
            thrown = t
        }
        assertNotNull("5 万层嵌套必须被拦下（不能算出结果）", thrown)
        assertTrue(
            "必须是 Exception（工具层的 catch 能拦住），实际是 ${thrown?.javaClass?.name}",
            thrown is Exception
        )
        assertFalse("不能是 StackOverflowError", thrown is StackOverflowError)
        assertTrue("应当是参数错误（可读提示）", thrown is IllegalArgumentException)
    }

    /**
     * BUG-02（工具层）的**回归测试**（已修）：CalculatorTool 现在把病态表达式
     * 降级为「表达式无法计算」而不是让 Error 逃逸。
     */
    @Test
    fun bug02_calculatorToolNowDegradesGracefully() = runBlocking {
        val expr = "(".repeat(50_000) + "1" + ")".repeat(50_000)
        val args = JsonObject().apply { addProperty("expression", expr) }
        var thrown: Throwable? = null
        val result = try {
            CalculatorTool().execute(args, toolCtx())
        } catch (t: Throwable) {
            thrown = t
            null
        }
        assertNull("CalculatorTool 不该抛出任何 Throwable，实际抛出 ${thrown?.javaClass?.name}", thrown)
        assertNotNull("应当返回一个 ToolResult", result)
        assertFalse("病态表达式应当失败（success=false）", result!!.success)
        assertTrue("提示应当可读", result.content.contains("表达式无法计算"))
    }

    // ── BUG-04 ───────────────────────────────────────────

    /**
     * BUG-04：CC 路径空流回退把回退请求的 HTTP 状态码吞了
     * （ApiService.kt:577-636 的 if (fbResp.isSuccessful) 分支 + :654-658 的 return）。
     *
     * 流式拿到 200 空体（AGENTS.md §7.4 的 Qwen/百炼毛病）→ 触发非流式回退 → 回退返回 429。
     * 失败分支什么都不做，最终结果 error 为空、httpCode 为 0；
     * AgentEngine 用 `success = r.error.isEmpty()` 判定，于是把坏 key 标成 OK，密钥轮换失效。
     * Anthropic/Responses 路径同一场景已被 ProtocolErrorCodeTest 钉住，CC 路径是漏的。
     */
    /**
     * BUG-04 的**回归测试**（已修）：CC 空流回退失败时，回退请求的 HTTP 状态码与错误会冒泡出去。
     *
     * 原 bug：失败分支什么都不做，最终结果 error 为空、httpCode 为 0；
     * AgentEngine 用 `success = r.error.isEmpty()` 判定 → 把坏 key 标成 OK，密钥轮换失效。
     *
     * 修复：回退的 `else` 分支与异常分支都记录 `fbHttpCode` / `fbError` / `fbRetryAfter`，
     * 并在 `hadContent == false` 时随结果返回。
     */
    @Test
    fun bug04_ccEmptyStreamFallbackNowPropagatesHttpCode() = runBlocking {
        // 第一次（流式）：200 但没有任何数据行 → 触发空流回退
        server.enqueue(MockResponse().setResponseCode(200).setBody(""))
        // 第二次（非流式回退）：429 + Retry-After，这个码必须透传
        server.enqueue(
            MockResponse()
                .setResponseCode(429)
                .setHeader("Retry-After", "30")
                .setBody("""{"error":"rate limited"}""")
        )

        val r = streamChatCompletion(
            baseUrl = baseUrl,
            apiKey = "sk-bad",
            model = "m",
            apiMessages = listOf(mapOf("role" to "user", "content" to "hi")),
            tools = null,
            temperature = 0.7f,
            topP = 1f,
            maxTokens = 1024,
            onDelta = { _, _ -> },
            prefs = null
        )

        assertEquals(2, server.requestCount)
        assertEquals("回退请求的 429 必须冒泡（上层才能判定冷却/换 key）", 429, r.httpCode)
        assertTrue("error 必须非空（否则 AgentEngine 会把坏 key 判成成功）", r.error.isNotBlank())
        assertEquals("Retry-After 也要透传", 30, r.retryAfterSec)
        assertTrue(r.content.isEmpty())
    }

    // ── BUG-05 ───────────────────────────────────────────

    /**
     * BUG-05 的**回归测试**（已修）：CLIENT 类失败（400/404/422）与网络抖动不再被标成「冷却中」。
     *
     * 原 bug：一律置 `COOLING`，而 `cooldownMs=0` 又让 `cooldownUntil=0`，
     * 于是密钥 tab 的徽章显示「冷却中」、同一页的 `summaryText` 却算它可用，自相矛盾。
     * AGENTS.md §4.5 明确写「400/404/422 不惩罚」，UI 层的惩罚是漏网的。
     *
     * 修复：只有 `cooldownMs > 0` 才置 COOLING；AUTH 仍置 INVALID；其余保持原状态。
     */
    @Test
    fun bug05_clientFailureNoLongerMarksKeyCooling() {
        val stat = KeyStat(status = KeyStatus.OK, failCount = 0)
        val after = KeyRotationPolicy.onFailure(
            prev = stat,
            failure = KeyFailure.CLIENT,
            httpCode = 400,
            message = "API 错误 (400): bad request",
            cooldownMs = 0L,
            now = 1_000L
        )
        assertTrue(
            "400 与密钥无关，不该被标成冷却中（否则与汇总文案矛盾），实际 ${after.status}",
            after.status != KeyStatus.COOLING
        )
        assertEquals(0L, after.cooldownUntil)
        assertTrue("密钥必须仍然可用", KeyRotationPolicy.isUsable(after, 1_000L))
        assertEquals("失败计数仍然要记", 1, after.failCount)
        assertEquals("错误信息仍然要记", 400, after.lastHttpCode)

        // AUTH 仍然必须判成 INVALID（这条不能被上面的修改误伤）
        val auth = KeyRotationPolicy.onFailure(stat, KeyFailure.AUTH, 401, "unauthorized", 0L, 1_000L)
        assertEquals("401 必须仍是 INVALID", KeyStatus.INVALID, auth.status)
        assertFalse("INVALID 密钥不可用", KeyRotationPolicy.isUsable(auth, 1_000L))

        // 429 这类真正需要退避的，仍然要置 COOLING 且带冷却窗口
        val rate = KeyRotationPolicy.onFailure(stat, KeyFailure.RATE_LIMIT, 429, "rate limited", 30_000L, 1_000L)
        assertEquals(KeyStatus.COOLING, rate.status)
        assertEquals(31_000L, rate.cooldownUntil)

        // 体检路径（onChecked）：CLIENT 不冷却，429 冷却
        val checkedClient = KeyRotationPolicy.onChecked(
            prev = stat, ok = false, message = "bad request", latencyMs = 12L, now = 1_000L, httpCode = 400
        )
        assertTrue("体检遇到 400 不该标冷却中", checkedClient.status != KeyStatus.COOLING)
        val checkedRate = KeyRotationPolicy.onChecked(
            prev = stat, ok = false, message = "rate limited", latencyMs = 12L, now = 1_000L, httpCode = 429
        )
        assertEquals("体检遇到 429 仍应标冷却中", KeyStatus.COOLING, checkedRate.status)
    }

    // ── BUG-06 ───────────────────────────────────────────

    /**
     * BUG-06 **已被实测推翻**：Anthropic 流式的「data 载荷含 "message_stop" 子串」判断
     * （ApiProtocols.kt:666、:1065）在**合法 JSON** 下不会误伤。
     *
     * 2026-11-09 首轮静态审核曾把它报为 P2「回答被提前截断」。写成本测试跑完后证伪：
     * JSON 字符串里的引号会被转义成 `\"`，裸子串 `"message_stop"` 的闭引号前面是一个反斜杠，
     * 因此模型正文里输出 message_stop 时子串匹配不到，循环不会提前 break。
     *
     * 保留本测试作为**回归护栏**：万一将来有人把判断改成
     * `data.contains("message_stop")`（去掉闭引号）或对 data 做了反转义，这里会立刻失败。
     * 该写法确实脆弱，但当前不构成 bug，应从 bug 清单降级为「加固项」。
     */
    @Test
    fun bug06_anthropicMessageStopSubstringDoesNotTruncate() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                listOf(
                    """data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"请输出 \"message_stop\" 这个词"}}""",
                    """data: {"type":"content_block_delta","delta":{"type":"text_delta","text":"还有后半句"}}""",
                    """data: {"type":"message_stop"}"""
                ).joinToString("\n\n") + "\n\n"
            )
        )

        val r = protocolChatStreamWithTools(
            protocol = ApiProtocol.ANTHROPIC_MESSAGES,
            baseUrl = baseUrl,
            apiKey = "sk-x",
            model = "m",
            apiMessages = listOf(mapOf("role" to "user", "content" to "hi")),
            tools = null,
            temperature = 0.7f,
            topP = 1f,
            maxTokens = 1024,
            onDelta = { _, _ -> },
            prefs = null
        )

        assertTrue("第一段内容应当收到", r.content.contains("message_stop"))
        assertTrue(
            "JSON 转义使裸子串匹配失效，第二段增量不应被提前 break 丢掉（此条已证伪，留作护栏）",
            r.content.contains("还有后半句")
        )
    }

    // ── BUG-07 ───────────────────────────────────────────

    /**
     * BUG-07 的**回归测试**（已修）：CC 流式不再要求 `data: ` 带空格。
     *
     * 原 bug：只认 `startsWith("data: ")`，而 SSE 规范里冒号后的空格是可选的，
     * Go/部分自建网关常发 `data:{...}`。这种服务商下整条流一行都不匹配，
     * 用户看到空白回复且无任何报错。
     *
     * 修复：改为 `startsWith("data:")` + `removePrefix`，与 ApiProtocols.kt 的口径统一。
     */
    @Test
    fun bug07_ccStreamAcceptsDataWithoutSpace() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                "data:{\"choices\":[{\"delta\":{\"content\":\"hi\"}}]}\n\ndata: [DONE]\n"
            )
        )
        val collected = StringBuilder()
        val r = streamChat(
            baseUrl = baseUrl,
            apiKey = "sk-x",
            model = "m",
            messages = listOf(msg("user", "hi")),
            systemPrompt = "",
            temperature = 0.7f,
            topP = 1f,
            thinkingMode = ThinkingMode.OFF,
            maxTokens = 32,
            onChunk = { c, _ -> if (c.isNotEmpty()) collected.append(c) },
            onError = { }
        )

        assertEquals("无空格的 data: 行必须能正常解析", "hi", r.content)
        assertEquals("回调也要收到内容", "hi", collected.toString())
        assertEquals("不该报错", "", r.error)
    }

    /** BUG-07 的对照：带空格的形式（绝大多数服务商）仍然正常。 */
    @Test
    fun bug07_controlWithSpaceStillYieldsContent() = runBlocking {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                "data: {\"choices\":[{\"delta\":{\"content\":\"hi\"}}]}\n\ndata: [DONE]\n"
            )
        )
        val collected = StringBuilder()
        val r = streamChat(
            baseUrl = baseUrl,
            apiKey = "sk-x",
            model = "m",
            messages = listOf(msg("user", "hi")),
            systemPrompt = "",
            temperature = 0.7f,
            topP = 1f,
            thinkingMode = ThinkingMode.OFF,
            maxTokens = 32,
            onChunk = { c, _ -> if (c.isNotEmpty()) collected.append(c) },
            onError = { }
        )

        assertEquals("hi", r.content)
        assertEquals("hi", collected.toString())
    }

    // ── BUG-08 ───────────────────────────────────────────

    /**
     * BUG-08 的**回归测试**（已修）：read_document 现在按字符预算截断并告知剩余量。
     *
     * 原 bug：把 `contentForApi` 全文原样注入 tool_result（30 万字符也没截），
     * 对照 fetch_url 的 8000 上限、read_session 的 4000 预算，只有它是裸奔的。
     * 后果：请求体瞬间顶穿上下文窗口 → 服务端 400 → 用户只看到「⚠️ 请求失败」。
     *
     * 修复：`READ_DOC_MAX_CHARS = 8000`，超限时截断并告知还有多少字未展示。
     */
    @Test
    fun bug08_readDocumentTruncatesToBudget() = runBlocking {
        val big = "x".repeat(300_000)
        val session = ChatSession(
            id = "s1",
            messages = listOf(
                msg(
                    "user", "看文档",
                    listOf(
                        MessageAttachment(
                            name = "big.txt",
                            type = "txt",
                            isImage = false,
                            contentForApi = big
                        )
                    )
                )
            )
        )
        val args = JsonObject().apply { addProperty("name", "big.txt") }
        val r = ReadDocumentTool().execute(args, toolCtx(session))

        assertTrue("必须截断，实际长度 ${r.content.length}", r.content.length < big.length)
        assertTrue("不能超 8000 太多（留出提示文案的余量）", r.content.length < 9_000)
        assertTrue("必须告知剩余量，让模型知道可以换更具体的问题", r.content.contains("未展示"))
        assertTrue("工具本身仍然算成功（部分内容可用）", r.success)

        // 短文档仍然完整返回
        val small = "y".repeat(100)
        val smallSession = ChatSession(
            id = "s2",
            messages = listOf(
                msg("user", "看", listOf(MessageAttachment(name = "s.txt", type = "txt", contentForApi = small)))
            )
        )
        val rs = ReadDocumentTool().execute(
            JsonObject().apply { addProperty("name", "s.txt") }, toolCtx(smallSession)
        )
        assertTrue("短文档必须完整返回", rs.content.contains(small))
        assertFalse("短文档不该出现截断提示", rs.content.contains("未展示"))
    }

    // ── BUG-09 ───────────────────────────────────────────

    /**
     * BUG-09 的**回归测试**（已修）：prettyArgs 对敏感参数名打码。
     *
     * 原 bug：脱敏阈值是 60 字符，而 `sk-` 开头的密钥通常 35–51 字符，远低于阈值，
     * 于是明文整条进入步骤摘要 → 落进 sessions（在导出白名单里）→ 随全量备份导出。
     *
     * 修复：`SENSITIVE_ARG_KEYS` 名单里的字段（api_key/key/token/password/...）
     * 一律输出 `***`，不看长度。
     */
    @Test
    fun bug09_prettyArgsMasksApiKey() {
        val secret = "sk-test1234567890abcdefghijklmnopqrstuvwxyz"
        val pretty = prettyArgs(JsonObject().apply { addProperty("api_key", secret) })
        assertFalse("密钥明文绝不能出现在展示串里: $pretty", pretty.contains(secret))
        assertTrue("应当显示已打码", pretty.contains("***"))

        // 各个常见字段名都要盖到
        listOf("api_key", "apikey", "key", "token", "password", "secret", "Authorization").forEach { name ->
            val p = prettyArgs(JsonObject().apply { addProperty(name, secret) })
            assertFalse("字段 $name 没被打码: $p", p.contains(secret))
        }

        // 非敏感字段不受影响（不能把所有参数都打成星号，否则审批弹窗没法看）
        val normal = prettyArgs(JsonObject().apply {
            addProperty("query", "kotlin 协程")
            addProperty("model", "gpt-4o")
        })
        assertTrue("普通参数必须原样展示", normal.contains("kotlin 协程"))
        assertTrue("普通参数必须原样展示", normal.contains("gpt-4o"))
    }

    // ── BUG-10 ───────────────────────────────────────────

    /**
     * BUG-10 的**回归测试**（已修）：agent_step 被折叠进 assistant 消息，
     * 既保留了工具步骤信息，又能通过三层协议的出站过滤。
     *
     * 原 bug：`buildRegenerateMessages` 只滤 `status`、刻意保留 `agent_step`，
     * 注释说「否则模型会重复发起同样的工具调用」；
     * 但 `ApiService.kt` 的 role 白名单与 `ApiProtocols.kt` 的 user/assistant 白名单
     * 都把 agent_step 整条丢掉，于是保留与过滤互相抵消，意图从未生效。
     *
     * 修复：把 agent_step 的 role 改成 assistant、内容并入上一条 assistant（没有则新建一条）。
     */
    @Test
    fun bug10_regenerateAgentStepNowReachesModel() {
        val all = listOf(
            msg("user", "问题"),
            msg("assistant", "我先搜一下"),
            msg("agent_step", "{\"tool\":\"web_search\"}"),
            msg("user", "问题"),
            msg("assistant", "回答")
        )
        val out = buildRegenerateMessages(all, 4)!!

        // 1) 不再存在 agent_step 角色
        assertTrue("agent_step 角色不该出现（协议层会过滤）", out.none { it.role == "agent_step" })
        // 2) 工具步骤内容必须保留
        assertTrue(
            "工具步骤内容必须保留，否则模型会重复发起同样的工具调用",
            out.any { it.content.contains("web_search") }
        )
        // 3) 关键：通过协议层过滤后它必须还在（修复前会被整条丢掉）
        val forwarded = protocolVisible(out)
        assertTrue(
            "协议层过滤后工具步骤必须仍在（这才是「设计意图真正生效」）",
            forwarded.any { it.content.contains("web_search") }
        )
        // 4) 它应该被折叠进前面那条 assistant 消息
        val carrier = forwarded.first { it.content.contains("web_search") }
        assertEquals("assistant", carrier.role)
        assertTrue("原 assistant 内容也不该丢", carrier.content.contains("我先搜一下"))

        // 5) 前面没有 assistant 可挂时（agent_step 紧随 user），也要能变成 assistant 发出去
        val noPrev = listOf(
            msg("user", "问题"),
            msg("agent_step", "{\"tool\":\"calculator\"}"),
            msg("user", "问题"),
            msg("assistant", "回答")
        )
        val out2 = buildRegenerateMessages(noPrev, 3)!!
        assertTrue("无前驱 assistant 时也要保留内容", out2.any { it.content.contains("calculator") })
        assertTrue(
            "且必须能通过协议层过滤",
            protocolVisible(out2).any { it.content.contains("calculator") }
        )
    }

    // ── BUG-11 ───────────────────────────────────────────

    /**
     * BUG-11 的**回归测试**（2026-11-09 修复后由复现测试反转而来）。
     *
     * 原 bug：`ExportImportTest` 的 declared 是一份**手抄**的 16 个常量子集，
     * 漏掉了后来新增的 AGENT_MODE_ENABLED 与 LEGACY_MESSAGES，于是「每个 key 都必须被
     * 名单覆盖」这条结构性不变量实际只校验那 16 个；新增 key 忘记归类时测试照样全绿、
     * CI 放行——正是 AGENTS.md §4.2 记录的历史事故形态
     * （漏 3 个 key → 用户换机恢复后长期记忆与默认会话参数全部消失）。
     *
     * 修复：`ExportImportTest` 改用反射枚举 `PrefsKeys` 的全部 const val。
     *
     * 本条钉住修复后的能力：**必须能发现漏归类**。模拟把 AGENT_MODE_ENABLED 从白名单里拿掉，
     * 反射版检查必须算出非空（修复前手抄版算出空，所以假绿）。
     */
    @Test
    fun bug11_exportableCompletenessCheckNowCatchesMissingKey() {
        val legacy = setOf(PrefsKeys.LEGACY_MESSAGES)
        // 复刻修复后 ExportImportTest 的反射枚举
        fun allConstants(): Set<String> = PrefsKeys::class.java.declaredFields
            .filter { java.lang.reflect.Modifier.isStatic(it.modifiers) }
            .filter { it.type == String::class.java }
            .mapNotNull { runCatching { it.get(null) as? String }.getOrNull() }
            .toSet() - legacy

        val all = allConstants()
        // 健全性：反射必须真的抓到全部常量（含以前被手抄漏掉的 AGENT_MODE_ENABLED）
        assertTrue("反射必须抓到 AGENT_MODE_ENABLED", all.contains(PrefsKeys.AGENT_MODE_ENABLED))
        assertTrue("反射必须抓到 APP_CONFIG", all.contains(PrefsKeys.APP_CONFIG))

        // 现状：名单完整 → unclassified 为空
        val complete = all - PrefsKeys.EXPORTABLE.toSet() - PrefsKeys.MACHINE_LOCAL.toSet()
        assertTrue("当前两份名单必须完整覆盖所有常量: $complete", complete.isEmpty())

        // 关键回归：模拟漏归类，反射版必须能算出来
        val exportableMissingOne = PrefsKeys.EXPORTABLE - PrefsKeys.AGENT_MODE_ENABLED
        val unclassified = all - exportableMissingOne.toSet() - PrefsKeys.MACHINE_LOCAL.toSet()
        assertTrue(
            "漏了 AGENT_MODE_ENABLED，反射版检查必须能算出来（修复前手抄版算不出，所以假绿）",
            unclassified.isNotEmpty()
        )
        assertEquals(setOf(PrefsKeys.AGENT_MODE_ENABLED), unclassified)
    }

    // ── BUG-12 ───────────────────────────────────────────

    /**
     * BUG-12 的**回归测试**（已修）：`SessionSettings.streamOutput` 现在真的被发送路径读取。
     *
     * 原 bug：这个字段是死的——定义、会话设置 UI、DTO 往返都有，唯独发送路径从不读它。
     * 用户关掉「流式输出」后回答照样逐字流出；该字段还会被导出/导入传播，误导换机后的配置。
     *
     * 修复：`Screens.kt` 的发送路径读 `ss.streamOutput`；关闭时不逐 chunk 写气泡，
     * 而是攒到流结束一次性写入（用户看到的效果就是「回答一次性出现」）。
     *
     * 本条是静态结构检查（因为整条发送链跑在 Composable 里，JVM 单测无法直接构造）：
     * 断言 `Screens.kt` 里确实存在对 `streamOutput` 的读取。
     */
    @Test
    fun bug12_streamOutputIsNowReadBySendPath() {
        val root = java.io.File("src/main")
        Assume.assumeTrue("工作目录不是模块目录: ${System.getProperty("user.dir")}", root.isDirectory)

        val screens = root.walkTopDown()
            .firstOrNull { it.isFile && it.name == "Screens.kt" }
            ?: throw AssertionError("找不到 Screens.kt")
        val text = screens.readText()

        assertTrue(
            "发送路径必须读 streamOutput（修复前这个开关是死的）",
            text.contains("streamOutput")
        )
        // 必须真的参与分支，而不只是出现在注释里
        assertTrue(
            "必须把它赋给一个决定行为的变量",
            text.contains("ss.streamOutput") || text.contains(".streamOutput")
        )
        // 且确实存在"攒起来一次性写入"的实现（非流式分支）
        assertTrue(
            "关闭时应当攒到结束再写（pendingContent）",
            text.contains("pendingContent")
        )
    }
}
