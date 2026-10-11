package com.example.myapp

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 分层约定的**结构性不变量**。
 *
 * 为什么需要这个测试：`AGENTS.md` 里早就写了"`ui/` 不碰会话状态、不碰网络、
 * 不碰 SharedPreferences"，但那条约定**没有任何强制力**——于是它当场就被违反了：
 * `RolePresetDialogs.kt` 直接调预设的 load/save、`MiscSettingsDialogs.kt`
 * 直接调记忆的增删、`SessionAndLogDialogs.kt` 直接 `LogStore.clear(prefs)`、
 * `SessionSidebar.kt` 还在渲染循环里逐行查预设（每次读盘 + 反序列化）。
 *
 * 教训是：**写在文档里的约定迟早会烂回去，只有测试守得住。**
 * 所以这里把它变成会失败的断言——以后任何人往 `ui/` 里塞一个
 * `import android.content.SharedPreferences`，CI 立刻红。
 *
 * 覆盖范围刻意**不含** `Screens.kt`：它是组合根（composition root），
 * 负责把 prefs 包成 repository 再注入下去，持有 prefs 是它的职责。
 *
 * 方法名用 ASCII：该工具链下中文方法名 + 空格会令 Kotlin 生成的内类类名相互碰撞
 * （`NoClassDefFoundError: wrong name`），详见 `SessionToolsTest` 的头注释。
 */
class UiLayeringTest {

    private val uiRoot = File("src/main/java/com/example/myapp/ui")
    private val utilRoot = File("src/main/java/com/example/myapp/util")
    private val dataRoot = File("src/main/java/com/example/myapp/data")

    /**
     * 目录下每个 .kt 的**代码行**（去掉注释行），带 `文件名:行号` 前缀便于定位。
     *
     * 去注释是必要的：`MessageBubble.kt` 与 `MarkdownBlocks.kt` 的注释里正大光明写着
     * "不碰网络、不碰 SharedPreferences"——那不是违规，是文档。
     */
    private fun codeLinesOf(dir: File): List<String> =
        dir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { f ->
                f.readLines().withIndex()
                    .filterNot { (_, line) ->
                        val t = line.trim()
                        t.startsWith("//") || t.startsWith("*") || t.startsWith("/*")
                    }
                    .map { (i, line) -> "${f.name}:${i + 1}  ${line.trim()}" }
            }
            .toList()

    /**
     * 守卫"扫描本身是有效的"。
     *
     * **这条比下面几条都重要**：结构性测试靠读磁盘路径，路径写错时下面的断言
     * 会"没有任何文件违规"而**静默通过**——一个假绿的分层测试比没有测试更糟，
     * 因为它会让人以为约定被守住了。
     */
    @Test
    fun scanTargetsExistAndAreNonEmpty() {
        assertTrue("ui 目录不存在：${uiRoot.absolutePath}", uiRoot.isDirectory)
        val uiFiles = uiRoot.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("ui 目录下一个 .kt 都没扫到，路径可能写错了", uiFiles.size >= 10)

        assertTrue("util 目录不存在：${utilRoot.absolutePath}", utilRoot.isDirectory)
        assertTrue("util 目录下一个 .kt 都没扫到", utilRoot.walkTopDown().any { it.extension == "kt" })

        assertTrue("data 目录不存在：${dataRoot.absolutePath}", dataRoot.isDirectory)
    }

    @Test
    fun uiLayer_doesNotImportSharedPreferences() {
        val offenders = (codeLinesOf(uiRoot) + codeLinesOf(utilRoot))
            .filter { it.contains("SharedPreferences") }

        assertTrue(
            "ui/ 或 util/ 直接依赖了 SharedPreferences：\n" + offenders.joinToString("\n") +
                "\n界面层只应依赖 data/ 里的 repository 接口，需要落盘的动作由调用方通过回调注入。",
            offenders.isEmpty()
        )
    }

    @Test
    fun uiLayer_doesNotImportOkHttp() {
        val offenders = (codeLinesOf(uiRoot) + codeLinesOf(utilRoot))
            .filter { it.contains("okhttp3") }

        assertTrue(
            "ui/ 或 util/ 直接依赖了 OkHttp：\n" + offenders.joinToString("\n") +
                "\n网络请求只应发生在 ApiService.kt / ApiProtocols.kt 里。",
            offenders.isEmpty()
        )
    }

    @Test
    fun uiLayer_doesNotReferenceAndroidPersistenceApis() {
        // 除了 SharedPreferences，Android 上还有几条"绕过 repository 偷偷落盘"的路
        val forbidden = listOf("MODE_PRIVATE", "openFileOutput", "getSharedPreferences")
        val offenders = (codeLinesOf(uiRoot) + codeLinesOf(utilRoot))
            .filter { line -> forbidden.any { line.contains(it) } }

        assertTrue(
            "ui/ 或 util/ 绕过 repository 直接落盘：\n" + offenders.joinToString("\n"),
            offenders.isEmpty()
        )
    }

    /**
     * 反向守卫：repository 接口必须留在 `data/`。
     *
     * 若哪天有人把 `PresetRepository` 挪回根包，界面的 import 依旧编得过，
     * 但分层就名存实亡了——所以这里连"它在哪个包"一起钉住。
     */
    @Test
    fun repositoriesLiveInDataPackage() {
        listOf("PresetRepository.kt", "MemoryRepository.kt").forEach { name ->
            val f = File(dataRoot, name)
            assertTrue("$name 不在 data/ 里了——分层的边界会被悄悄抹掉", f.isFile)
            assertTrue(
                "$name 的 package 声明不是 com.example.myapp.data",
                f.readLines().take(3).any { it.trim() == "package com.example.myapp.data" }
            )
        }
    }
}
