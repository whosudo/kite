package com.example.myapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.myapp.ui.settings.SettingsDrawer
import com.example.myapp.ui.theme.MyAppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 供应商设置界面（ProviderSettings.kt）的 Compose UI 测试，在真机/模拟器上跑。
 *
 * 这些测试**不碰网络**，只用固定夹具驱动 UI 与回调，因此可离线、可重复。
 * 真实端点的验证见 RelayEndToEndTest（instrumented）与 tools/protocol_check.py（协议层）。
 *
 * 几条踩过的经验，改测试时注意：
 * 1. 带 testTag 的控件位于 `Modifier.clickable` 的 Surface 内部，语义被父节点合并，
 *    必须用 `useUnmergedTree = true` 才能查到（模型行的开关 / 多选框 / 行内 ⋮ 都属于这种）。
 * 2. 模型列表是 LazyColumn，**屏幕外的行不会被组合**，所以夹具要短到能一屏放下，
 *    断言只针对可见行，否则会得到"找不到节点"的假失败。
 * 3. 模型行的二级操作（编辑 / 置顶 / 移除）现在收进了 ⋮ 溢出菜单：
 *    必须先点 `model-menu-<id>`，再点菜单里的 `model-menu-edit-<id>` 之类。
 * 4. 「密钥」tab 的懒体检带 `provider.keys.isNotEmpty()` 门禁，而夹具只有镜像 apiKey、
 *    keys 为空，所以切到该 tab **不会**发出任何测试请求。
 */
@RunWith(AndroidJUnit4::class)
class ProviderSettingsUiTest {

    @get:Rule
    val compose = createComposeRule()

    /**
     * 夹具刻意只有 2 个模型（一屏放得下）：
     * - 第 1 行 glm-5.3：带显示名 + 上下文窗口 + 视觉 + 推理，且**已停用**
     * - 第 2 行 deepseek-v4-flash：**未登记任何元数据**（用于验证"未知不显示徽章"）
     *
     * 密钥只有镜像字段 apiKey（keys 为空），覆盖老数据零迁移那条路径。
     */
    private fun fixture() = ApiProvider(
        name = "Relay",
        baseUrl = "https://tiantianapi.kdns.fr/v1",
        apiKey = "sk-dummy-for-ui-test",
        models = listOf("glm-5.3", "deepseek-v4-flash"),
        modelMeta = mapOf(
            "glm-5.3" to ModelMeta(
                displayName = "GLM 5.3 视觉版",
                contextWindow = 262_144,
                maxOutputTokens = 8192,
                supportsVision = true,
                supportsReasoning = true,
                enabled = false
            )
        )
    )

    /** 装进真实主题，并把 onUpdateProvider 回灌进状态（与 ChatScreen 的真实行为一致）。 */
    private fun showDrawer(initial: ApiProvider = fixture()): () -> ApiProvider {
        var current by mutableStateOf(initial)
        compose.setContent {
            MyAppTheme(appConfig = AppConfig()) {
                SettingsDrawer(
                    providers = listOf(current),
                    providerIndex = 0,
                    modelIndex = 0,
                    onProviderIndexChange = {},
                    onModelIndexChange = {},
                    onUpdateProvider = { _, updated -> current = updated },
                    onAddProvider = {},
                    onDeleteProvider = {},
                    onClose = {}
                )
            }
        }
        return { current }
    }

    private fun openModelTab() {
        compose.onNodeWithText("模型管理").performClick()
        compose.waitForIdle()
    }

    private fun openKeysTab() {
        compose.onNodeWithText("密钥").performClick()
        compose.waitForIdle()
    }

    /** 打开某模型行的 ⋮ 菜单（行内控件语义被合并，必须用 unmerged tree）。 */
    private fun openModelMenu(modelId: String) {
        compose.onNodeWithTag("model-menu-$modelId", useUnmergedTree = true).performClick()
        compose.waitForIdle()
    }

    // ── 基本配置 ─────────────────────────────────────

    @Test
    fun basicConfig_showsProviderFieldsAndProtocolHint() {
        showDrawer()

        compose.onNodeWithText("API 设置").assertIsDisplayed()
        // 供应商名同时出现在 chip 与「名称」输入框里，所以这里断言的是 2 个节点
        compose.onAllNodesWithText("Relay").assertCountEquals(2)
        compose.onNodeWithText("https://tiantianapi.kdns.fr/v1").assertIsDisplayed()
        compose.onNodeWithText("API 协议").assertIsDisplayed()
        compose.onNodeWithText(ApiProtocol.CHAT_COMPLETIONS.label).assertIsDisplayed()
        // 选中项下方的说明文案
        compose.onNodeWithText(ApiProtocol.CHAT_COMPLETIONS.hint).assertIsDisplayed()
        // API Key 已改成只读摘要行 + 跳转入口，不再是输入框
        compose.onNodeWithText("已配置 1 个密钥 · 1 个可用").assertIsDisplayed()
        compose.onNodeWithTag("api-key-manage").assertIsDisplayed()
    }

    /** 「管理密钥」按钮要能切到密钥 tab。 */
    @Test
    fun basicConfig_manageKeysJumpsToKeysTab() {
        showDrawer()

        compose.onNodeWithTag("api-key-manage").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("key-add").assertIsDisplayed()
        compose.onNodeWithTag("key-test-all").assertIsDisplayed()
    }

    /**
     * 协议选择：下拉切换后界面**立即**反映新协议，但落库要等「保存设置」
     * —— 与名称/Base URL 的既有行为一致（它们都只在保存时写回）。
     */
    @Test
    fun protocolSelector_switchesImmediatelyAndPersistsOnSave() {
        val read = showDrawer()

        compose.onNodeWithTag("protocol-selector").performClick()
        compose.waitForIdle()
        compose.onNodeWithText(ApiProtocol.ANTHROPIC_MESSAGES.label).assertIsDisplayed()
        compose.onNodeWithText(ApiProtocol.OPENAI_RESPONSES.label).assertIsDisplayed()

        compose.onNodeWithText(ApiProtocol.ANTHROPIC_MESSAGES.label).performClick()
        compose.waitForIdle()

        // 界面立即更新
        compose.onNodeWithText(ApiProtocol.ANTHROPIC_MESSAGES.hint).assertIsDisplayed()
        // 但还没点保存，因此不应落库
        assertEquals(
            "未保存前不应写回 provider",
            ApiProtocol.CHAT_COMPLETIONS, read().protocol
        )

        compose.onNodeWithText("保存设置").performClick()
        compose.waitForIdle()
        assertEquals(
            "点保存后应写回 provider",
            ApiProtocol.ANTHROPIC_MESSAGES, read().protocol
        )
    }

    /**
     * 回归测试：保存基础信息**不得**覆盖 models / modelMeta，也**不得**动 apiKey / keys。
     * 这是 ProviderSettings 重构时最容易出错的一点（旧实现会把逗号文本框解析回模型列表；
     * 密钥改成独立 tab 后，又多了"保存时把镜像字段冲掉"这条风险）。
     */
    @Test
    fun saveBaseInfo_keepsModelsMetaAndKeys() {
        val read = showDrawer()

        compose.onNodeWithText("保存设置").performClick()
        compose.waitForIdle()

        val after = read()
        assertEquals(
            "模型列表被保存操作改动了",
            listOf("glm-5.3", "deepseek-v4-flash"), after.models
        )
        val glm = after.metaOf("glm-5.3")
        assertEquals("显示名被覆盖", "GLM 5.3 视觉版", glm.displayName)
        assertEquals("上下文窗口被覆盖", 262_144, glm.contextWindow)
        assertTrue("视觉标记被覆盖", glm.supportsVision)
        assertEquals("停用状态被覆盖", false, glm.enabled)
        assertEquals("保存基础信息不应改写镜像 apiKey", "sk-dummy-for-ui-test", after.apiKey)
        assertTrue("密钥仍然可用", after.hasAnyKey())
    }

    // ── 模型管理 ─────────────────────────────────────

    @Test
    fun modelTab_showsDisplayNameBadgesAndDisabledState() {
        showDrawer()
        openModelTab()

        // 有显示名的用显示名，并把真实 id 作为副标题
        compose.onNodeWithText("GLM 5.3 视觉版").assertIsDisplayed()
        compose.onNodeWithText("glm-5.3").assertIsDisplayed()
        // 能力徽章：262144 = 256K
        compose.onNodeWithText("256K").assertIsDisplayed()
        compose.onNodeWithText("视觉").assertIsDisplayed()
        compose.onNodeWithText("推理").assertIsDisplayed()
        // 停用标记：筛选栏的 chip 与模型行的合并文本都含「已停用」，所以断言"恰好两个"：
        // 一个是 `model-filter-disabled`，一个是模型行本身（组标题是「已停用 · 1」，精确匹配不会撞上）。
        compose.onAllNodesWithText("已停用").assertCountEquals(2)
        compose.onNodeWithTag("model-filter-disabled").assertIsDisplayed()
        // 未登记元数据的模型只显示 id
        compose.onNodeWithText("deepseek-v4-flash").assertIsDisplayed()

        // 按状态分组：当前使用 / 已启用 / 已停用
        // （modelIndex = 0，而 models[0] 恰好是停用的 glm-5.3，所以没有「当前使用」组）
        compose.onNodeWithText("已启用 · 1").assertIsDisplayed()
        compose.onNodeWithText("已停用 · 1").assertIsDisplayed()

        // 顶部压缩：搜索框与「获取模型」同一行，普通模式没有「测试(N)」
        compose.onNodeWithTag("model-search").assertIsDisplayed()
        compose.onNodeWithTag("model-fetch").assertIsDisplayed()
        compose.onNodeWithTag("model-select-mode").assertIsDisplayed()
        compose.onAllNodesWithTag("model-test-selected", useUnmergedTree = true).assertCountEquals(0)

        // 筛选 / 排序 chips（同行横向滚动，靠右的几个可能被裁掉，所以只断言存在）
        compose.onNodeWithTag("model-filter-all").assertIsDisplayed()
        compose.onNodeWithTag("model-filter-enabled").assertExists()
        compose.onNodeWithTag("model-filter-disabled").assertExists()
        compose.onNodeWithTag("model-filter-nometa").assertExists()
        compose.onNodeWithTag("model-sort-pinned").assertExists()
        compose.onNodeWithTag("model-sort-name").assertExists()
        compose.onNodeWithTag("model-sort-context").assertExists()

        // 二级操作收进 ⋮
        compose.onNodeWithTag("model-menu-glm-5.3", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun modelEnabledSwitch_togglesAndPersists() {
        val read = showDrawer()
        openModelTab()

        // deepseek-v4-flash 默认启用 → 关掉它
        val tag = "model-enabled-deepseek-v4-flash"
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsOn()
        compose.onNodeWithTag(tag, useUnmergedTree = true).performClick()
        compose.waitForIdle()

        assertEquals(
            "关掉开关后该模型应变为停用",
            false, read().metaOf("deepseek-v4-flash").enabled
        )
        compose.onNodeWithTag(tag, useUnmergedTree = true).assertIsOff()
    }

    /** 二级操作走 ⋮ 菜单；编辑弹窗内的勾选 tag 保持不变。 */
    @Test
    fun editDialog_canEnableVisionAndPersists() {
        val read = showDrawer()
        openModelTab()

        // deepseek-v4-flash 未登记元数据 → 默认 supportsVision=false
        openModelMenu("deepseek-v4-flash")
        compose.onNodeWithTag("model-menu-edit-deepseek-v4-flash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("编辑模型").assertIsDisplayed()
        compose.onNodeWithText("支持图片").assertIsDisplayed()

        compose.onNodeWithTag("check-vision").assertIsOff()
        compose.onNodeWithTag("check-vision").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("check-vision").assertIsOn()

        compose.onNodeWithText("确定").performClick()
        compose.waitForIdle()

        assertTrue(
            "勾选支持图片并确定后应写进元数据",
            read().metaOf("deepseek-v4-flash").supportsVision
        )
    }

    /** ⋮ 菜单里的「置顶」要真的写回 pinned。 */
    @Test
    fun modelMenu_pinTogglesAndPersists() {
        val read = showDrawer()
        openModelTab()

        openModelMenu("deepseek-v4-flash")
        compose.onNodeWithTag("model-menu-pin-deepseek-v4-flash", useUnmergedTree = true).performClick()
        compose.waitForIdle()

        assertTrue("点置顶后应写回 pinned", read().metaOf("deepseek-v4-flash").pinned)
    }

    /**
     * P1 新增：多选模式。
     * 平时行首没有 Checkbox；点「选择」后出现，顶部显示「已选 N 项」，底部浮出操作条；
     * 「取消」退回到普通列表。
     */
    @Test
    fun modelSelectMode_entersAndShowsSelectedCount() {
        showDrawer()
        openModelTab()

        // 普通模式：行首没有多选框，底部也没有操作条
        compose.onAllNodesWithTag("model-check-deepseek-v4-flash", useUnmergedTree = true)
            .assertCountEquals(0)
        compose.onAllNodesWithTag("model-batch-remove", useUnmergedTree = true).assertCountEquals(0)

        compose.onNodeWithTag("model-select-mode").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("已选 0 项").assertIsDisplayed()
        compose.onNodeWithTag("model-batch-enable").assertIsDisplayed()
        compose.onNodeWithTag("model-batch-disable").assertIsDisplayed()
        compose.onNodeWithTag("model-batch-remove").assertIsDisplayed()
        compose.onNodeWithTag("model-test-selected").assertIsDisplayed()

        compose.onNodeWithTag("model-check-deepseek-v4-flash", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("已选 1 项").assertIsDisplayed()

        // 全选把（筛选后的）两个模型都选上
        compose.onNodeWithTag("model-select-all").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("已选 2 项").assertIsDisplayed()

        compose.onNodeWithTag("model-select-cancel").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("已选 0 项").assertDoesNotExist()
        compose.onAllNodesWithTag("model-check-deepseek-v4-flash", useUnmergedTree = true)
            .assertCountEquals(0)
    }

    /**
     * P1 新增：移除要二次确认；确认后删除并给出带「撤销」的 Snackbar，
     * 撤销必须把模型**及其元数据、原有顺序**一起恢复。
     */
    @Test
    fun modelDelete_requiresConfirmationAndCanBeUndone() {
        val read = showDrawer()
        openModelTab()

        // 先走一遍「取消」，模型必须原样保留
        openModelMenu("glm-5.3")
        compose.onNodeWithTag("model-menu-delete-glm-5.3", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithText("移除模型").assertIsDisplayed()
        compose.onNodeWithText("取消").performClick()
        compose.waitForIdle()
        assertEquals(listOf("glm-5.3", "deepseek-v4-flash"), read().models)

        // 再删一次并确认
        openModelMenu("glm-5.3")
        compose.onNodeWithTag("model-menu-delete-glm-5.3", useUnmergedTree = true).performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("model-delete-confirm").performClick()
        compose.waitForIdle()
        assertEquals("确认后应真的删除", listOf("deepseek-v4-flash"), read().models)

        // Snackbar「已删除 …」+ 撤销
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("已删除 GLM 5.3 视觉版").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("撤销").performClick()
        compose.waitForIdle()

        val restored = read()
        assertEquals("撤销要连原顺序一起恢复", listOf("glm-5.3", "deepseek-v4-flash"), restored.models)
        assertEquals("撤销要恢复元数据", 262_144, restored.metaOf("glm-5.3").contextWindow)
        assertTrue("撤销要恢复能力标记", restored.metaOf("glm-5.3").supportsVision)
    }

    // ── 密钥 ─────────────────────────────────────────

    /**
     * P3 新增：密钥 tab 能添加一条密钥并回写 provider。
     *
     * 注意夹具只有镜像 apiKey（keys 为空），添加时**不能**把这条老密钥挤掉
     * ——它带着稳定的 legacy id，是运行状态（延迟/冷却）的索引。
     */
    @Test
    fun keysTab_canAddKeyAndWritesBackToProvider() {
        val read = showDrawer()
        openKeysTab()

        // 老的单密钥以「密钥 1」显示出来（零迁移）
        assertEquals(1, read().effectiveKeys().size)
        compose.onNodeWithText("密钥 1").assertIsDisplayed()

        compose.onNodeWithTag("key-add").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("key-dialog-label").performTextInput("主号")
        compose.onNodeWithTag("key-dialog-key").performTextInput("sk-new-key-for-ui-test")
        compose.onNodeWithTag("key-dialog-save").performClick()
        compose.waitForIdle()

        val after = read()
        assertEquals("老的单密钥不应被添加操作挤掉", 2, after.keys.size)
        assertEquals("sk-dummy-for-ui-test", after.keys.first().key)
        assertEquals("sk-new-key-for-ui-test", after.keys.last().key)
        assertEquals("主号", after.keys.last().label)
        assertTrue(after.hasAnyKey())
        // 镜像字段仍指向第一条
        assertEquals("sk-dummy-for-ui-test", after.apiKey)

        // 新密钥已渲染成一行
        compose.onNodeWithText("主号").assertIsDisplayed()
    }

    /** 轮换策略选择要即时落库。 */
    @Test
    fun keysTab_strategySelectionPersists() {
        val read = showDrawer()
        openKeysTab()

        assertEquals(KeyStrategy.FAILOVER, read().keyStrategy)
        compose.onNodeWithTag("key-strategy-roundrobin").performClick()
        compose.waitForIdle()
        assertEquals(KeyStrategy.ROUND_ROBIN, read().keyStrategy)
    }

    /**
     * 空密钥不允许保存：密钥框留空点保存，弹窗不关闭且给出行内错误。
     */
    @Test
    fun keyDialog_rejectsEmptyKey() {
        val read = showDrawer()
        openKeysTab()

        compose.onNodeWithTag("key-add").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("key-dialog-label").performTextInput("空的")
        compose.onNodeWithTag("key-dialog-save").performClick()
        compose.waitForIdle()

        // 错误提示必须在**可见**位置（曾经放在滚动内容区被裁掉，用户只看到红框看不到原因）
        compose.onNodeWithTag("key-dialog-error").assertIsDisplayed()
        compose.onNodeWithText("密钥不能为空").assertIsDisplayed()
        // 弹窗还开着，且什么都没写回
        compose.onNodeWithTag("key-dialog-save").assertIsDisplayed()
        assertTrue("空密钥不应写回 provider", read().keys.isEmpty())
    }
}
