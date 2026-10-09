package com.example.myapp

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
 * 两条踩过的经验，改测试时注意：
 * 1. 带 testTag 的控件位于 `Modifier.clickable` 的 Surface 内部，语义被父节点合并，
 *    必须用 `useUnmergedTree = true` 才能查到。
 * 2. 模型列表是 LazyColumn，**屏幕外的行不会被组合**，所以夹具要短到能一屏放下，
 *    断言只针对可见行，否则会得到"找不到节点"的假失败。
 */
@RunWith(AndroidJUnit4::class)
class ProviderSettingsUiTest {

    @get:Rule
    val compose = createComposeRule()

    /**
     * 夹具刻意只有 2 个模型（一屏放得下）：
     * - 第 1 行 glm-5.3：带显示名 + 上下文窗口 + 视觉 + 推理，且**已停用**
     * - 第 2 行 deepseek-v4-flash：**未登记任何元数据**（用于验证"未知不显示徽章"）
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
    }

    /**
     * 协议选择：下拉切换后界面**立即**反映新协议，但落库要等「保存设置」
     * —— 与名称/Base URL/API Key 的既有行为一致（它们都只在保存时写回）。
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
     * 回归测试：保存基础信息**不得**覆盖 models / modelMeta。
     * 这是 ProviderSettings 重构时最容易出错的一点（旧实现会把逗号文本框解析回模型列表）。
     */
    @Test
    fun saveBaseInfo_keepsModelsAndTheirMeta() {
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
        // 停用标记
        compose.onNodeWithText("已停用").assertIsDisplayed()
        // 未登记元数据的模型只显示 id
        compose.onNodeWithText("deepseek-v4-flash").assertIsDisplayed()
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

    @Test
    fun editDialog_canEnableVisionAndPersists() {
        val read = showDrawer()
        openModelTab()

        // deepseek-v4-flash 未登记元数据 → 默认 supportsVision=false
        compose.onNodeWithTag("model-edit-deepseek-v4-flash", useUnmergedTree = true).performClick()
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
}
