#!/usr/bin/env python3
# 生成 seed_prefs.xml（完整字段，避免 Gson null List 崩溃）
import json, time, html
now = int(time.time()*1000)
def msg(role, content, ts, mid):
    return {"role":role,"content":content,"reasoningContent":"","id":mid,"timestamp":ts,
            "attachments":[],"alternativeContents":[content],"alternativeReasonings":[""],
            "currentAltIndex":0,"promptTokens":100,"completionTokens":200,"totalTokens":300,
            "tokensEstimated":True,"finishReason":"stop"}
ai_content = ("好的，以下是三种格式的示例：\n\n"
  "| 水果 | 价格 | 季节 |\n|------|------|------|\n| 苹果 | 1.29 | 秋 |\n| 芒果 | 2.49 | 夏 |\n\n"
  "```python\nprint(\"hello world\")\n```\n\n"
  "行内公式 $E = mc^2$，以及块级公式：\n\n$$ \\int_0^\\infty e^{-x^2} dx = \\frac{\\sqrt{\\pi}}{2} $$")
sessions = [
 {"id":"session_demo","title":"水果价格与公式","messages":[
    msg("user","请用 Markdown table 展示水果价格，再写一段 Python hello world，最后给我两个 LaTeX 公式。",now-60000,"m_user_1"),
    msg("assistant",ai_content,now-30000,"m_ai_1")],
  "temperature":0.7,"thinkingMode":"OFF","maxTokens":32768,"followupQuestions":False,
  "createdAt":now-60000,"updatedAt":now-30000,"pinned":False,"includeSystemTime":True,"presetId":"","sessionSettings":None},
 {"id":"session_pin","title":"Kite 项目架构讨论","messages":[msg("user","帮我梳理架构",now-86400000,"m2")],
  "temperature":0.7,"thinkingMode":"OFF","maxTokens":32768,"followupQuestions":False,
  "createdAt":now-86400000,"updatedAt":now-86400000,"pinned":True,"includeSystemTime":True,"presetId":"","sessionSettings":None},
 {"id":"session_3","title":"帮我写周报","messages":[],
  "temperature":0.7,"thinkingMode":"OFF","maxTokens":32768,"followupQuestions":False,
  "createdAt":now-3600000,"updatedAt":now-3600000,"pinned":False,"includeSystemTime":True,"presetId":"","sessionSettings":None},
]
providers = [{"name":"DeepSeek","baseUrl":"https://api.deepseek.com","apiKey":"sk-221demo95ba",
  "models":["deepseek-chat","deepseek-reasoner","deepseek-v4-flash"],
  "modelMeta":{"deepseek-chat":{"contextWindow":128000,"maxOutputTokens":4096,"supportsVision":False,"supportsReasoning":False,"enabled":True,"pinned":False},
    "deepseek-reasoner":{"contextWindow":64000,"maxOutputTokens":8192,"supportsVision":False,"supportsReasoning":True,"enabled":True,"pinned":False},
    "deepseek-v4-flash":{"contextWindow":128000,"maxOutputTokens":4096,"supportsVision":True,"supportsReasoning":False,"enabled":True,"pinned":True}},
  "protocol":"CHAT_COMPLETIONS",
  "keys":[{"id":"k1abcs123xyz","key":"sk-221demo95ba","label":"Primary","enabled":True},
          {"id":"k9def456wxy","key":"sk-000demo0000","label":"Bad","enabled":True}],
  "keyStrategy":"FAILOVER"}]
memory = [
 {"id":"mem1","content":"主人是计算机专业大学生，正在开发 Android AI 聊天客户端。","category":"身份","createdAt":now-86400000*3,"updatedAt":now-86400000*3},
 {"id":"mem2","content":"偏好简洁的回答风格，称呼用户为「主人」。","category":"偏好","createdAt":now-86400000*7,"updatedAt":now-86400000*7},
 {"id":"mem3","content":"项目在 WSL2 archlinux 中构建，Windows 主机没有 JDK。","category":"环境","createdAt":now-86400000*7,"updatedAt":now-86400000*7},
]
keystats = {"k1abcs123xyz":{"status":"OK","lastUsedAt":now,"lastCheckedAt":now,"latencyMs":482,"lastError":"","lastHttpCode":200,"successCount":12,"failCount":0,"cooldownUntil":0},
 "k9def456wxy":{"status":"INVALID","lastUsedAt":now,"lastCheckedAt":now,"latencyMs":0,"lastError":"HTTP 401: INVALID_API_KEY","lastHttpCode":401,"successCount":0,"failCount":3,"cooldownUntil":0}}
data = {
 "app_config": json.dumps({"memoryEnabled":True,"memoryAutoCapture":True},ensure_ascii=False),
 "providers": json.dumps(providers,ensure_ascii=False),
 "sessions": json.dumps(sessions,ensure_ascii=False),
 "active_session":"session_demo",
 "memory_store": json.dumps(memory,ensure_ascii=False),
 "api_key_stats": json.dumps(keystats,ensure_ascii=False),
 "role_presets":"[]",
}
ints = {"selected_provider":0,"selected_model":2}
bools = {"auto_scroll":True}
lines = ["<?xml version='1' encoding='utf-8' standalone='yes' ?>","<map>"]
for k,v in data.items(): lines.append(f'  <string name="{k}">{html.escape(v, quote=False)}</string>')
for k,v in ints.items(): lines.append(f'  <int name="{k}" value="{v}"/>')
for k,v in bools.items(): lines.append(f'  <boolean name="{k}" value="{str(v).lower()}"/>')
lines.append("</map>")
open("/tmp/seed_prefs.xml","w",encoding="utf-8").write("\n".join(lines))
print("seed written", len("\n".join(lines)))