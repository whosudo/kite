package com.example.myapp

import com.example.myapp.agent.RiskLevel
import com.example.myapp.agent.ToolGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * ChatCoreStore 假件 + agent 工具可测性验收。
 *
 * 这个测试类的存在本身就是一个**结构性断言**：agent 层现在只依赖 ChatCoreStore 接口，
 * 因此可以用纯内存假件在 JVM 上驱动工具。若哪天 agent 又反向依赖了 ChatViewModel，
 * 这里的 FakeChatCoreStore 就编译不过（或需要引入 Android 依赖），测试会立刻报警。
 */
class ChatCoreStoreTest {

    private fun store(
        sessions: List<ChatSession> = emptyList(),
        providers: List<ApiProvider> = emptyList()
    ) = FakeChatCoreStore(sessions = sessions, providers = providers)

    @Test
    fun `假件不依赖 Android 可直接实例化`() {
        val s = store()
        assertEquals(0, s.sessions.size)
        assertEquals(0, s.providers.size)
        assertEquals("", s.activeSessionIdState.value)
    }

    @Test
    fun `会话与供应商可增删改并反映到同一实例`() {
        val s = store()
        val a = ChatSession(id = "a", title = "会话A")
        val b = ChatSession(id = "b", title = "会话B")
        s.sessions.add(0, a)
        s.sessions.add(0, b)

        assertEquals(listOf("b", "a"), s.sessions.map { it.id })
        assertEquals("b", s.sessions.first().id)

        s.sessions.removeAll { it.id == "a" }
        assertEquals(listOf("b"), s.sessions.map { it.id })
    }

    @Test
    fun `saveAll 计数可观测——用于断言工具改完状态后确实落了盘`() {
        val s = store()
        assertEquals(0, s.saveAllCount)

        s.sessions.add(ChatSession(id = "x", title = "新对话"))
        s.saveAll()

        assertEquals(1, s.saveAllCount)
    }

    @Test
    fun `下标状态可读写——模拟切模型切服务商`() {
        val s = store(
            providers = listOf(
                ApiProvider(name = "P1", baseUrl = "https://a.example.com", apiKey = "k1", models = listOf("m1", "m2")),
                ApiProvider(name = "P2", baseUrl = "https://b.example.com", apiKey = "k2", models = listOf("m3"))
            )
        )
        assertEquals(0, s.providerIndexState.value)

        s.providerIndexState.value = 1
        s.modelIndexState.value = 0

        assertEquals(1, s.providerIndexState.value)
        assertEquals("m3", s.providers[s.providerIndexState.value].models[s.modelIndexState.value])
    }

    @Test
    fun `activeSessionId 切换后旧会话仍在列表中`() {
        val a = ChatSession(id = "a", title = "A")
        val b = ChatSession(id = "b", title = "B")
        val s = FakeChatCoreStore(sessions = listOf(a, b), activeSessionId = "a")

        s.activeSessionIdState.value = "b"

        assertEquals("b", s.activeSessionIdState.value)
        assertEquals(2, s.sessions.size)
    }

    // ── 结构性不变量：agent 层不得反向依赖 ChatViewModel ──

    @Test
    fun `agent 包源码不得引用 ChatViewModel`() {
        // 从源码目录直接读文件，避免类路径顺序影响结论。
        // 只查**代码**里的引用——注释里出现 ChatViewModel 是允许的（那是解释"为什么不依赖它"的文档）。
        val agentDir = java.io.File("src/main/java/com/example/myapp/agent")
        assertTrue("agent 源码目录不存在：${agentDir.absolutePath}", agentDir.isDirectory)

        val offenders = agentDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { f ->
                f.readLines()
                    .withIndex()
                    // 去掉注释行：整行以 // 、* 或 /* 开头的是注释，不算代码引用
                    .filterNot { (_, line) -> val t = line.trim(); t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }
                    .filter { (_, line) -> line.contains("ChatViewModel") }
                    .map { (i, line) -> "${f.name}:${i + 1}  ${line.trim()}" }
            }
            .toList()

        assertTrue(
            "agent 层又反向依赖了 ChatViewModel：\n" + offenders.joinToString("\n") +
                "\n工具只应依赖 ChatCoreStore 接口，否则 JVM 可测性退化。",
            offenders.isEmpty()
        )
    }

    @Test
    fun `审批矩阵仍按风险等级判定——纯逻辑无需 Android`() {
        // 顺带钉住审批策略，它是 agent 层少数可以纯 JVM 覆盖的逻辑
        assertEquals(false, com.example.myapp.agent.ApprovalPolicy.AUTO_ALL.requiresConfirmation(RiskLevel.DESTRUCTIVE))
        assertEquals(true, com.example.myapp.agent.ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.DESTRUCTIVE))
        assertEquals(false, com.example.myapp.agent.ApprovalPolicy.CONFIRM_DANGEROUS.requiresConfirmation(RiskLevel.READ))
        assertEquals(true, com.example.myapp.agent.ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.LOW))
        assertEquals(false, com.example.myapp.agent.ApprovalPolicy.CONFIRM_ALL.requiresConfirmation(RiskLevel.READ))
        assertEquals(com.example.myapp.agent.ApprovalPolicy.CONFIRM_DANGEROUS,
            com.example.myapp.agent.ApprovalPolicy.fromKey("未知值"))
        assertEquals(ToolGroup.SESSION, com.example.myapp.agent.ToolGroup.SESSION)
    }
}
