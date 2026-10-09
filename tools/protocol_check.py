"""逐字节复刻 ApiProtocols.kt 里 handleAnthropicData / handleResponsesData 的解析逻辑，
对真实中转站跑断言，验证事件名、字段路径与累积结果。

不依赖任何第三方库；只用标准库 urllib。密钥从环境变量传入，不落盘。
"""
import json
import os
import urllib.request

BASE = "https://tiantianapi.kdns.fr"
KEY = os.environ["RELAY_KEY"]
MODEL = "deepseek-v4-flash"

PASS, FAIL = [], []


def check(name, cond, detail=""):
    (PASS if cond else FAIL).append(name)
    print(("  PASS  " if cond else "  FAIL  ") + name + (("   " + detail) if detail else ""))


def post(path, headers, body):
    req = urllib.request.Request(
        BASE + path,
        data=json.dumps(body).encode("utf-8"),
        headers={**headers, "Content-Type": "application/json"},
        method="POST",
    )
    return urllib.request.urlopen(req, timeout=180)


def sse_data_lines(resp):
    for raw in resp:
        line = raw.decode("utf-8", "replace").strip()
        if line.startswith("data:"):
            payload = line[5:].strip()
            if payload:
                yield payload


# ══════════ 复刻 handleAnthropicData ══════════
class AnthropicState:
    def __init__(self):
        self.text, self.reasoning = "", ""
        self.slots = []          # [{"id","name","args"}]
        self.finish = ""
        self.in_tok, self.out_tok = 0, 0

    def handle(self, payload):
        root = json.loads(payload)
        t = root.get("type")
        if t == "message_start":
            u = (root.get("message") or {}).get("usage") or {}
            ci, co = u.get("input_tokens", 0) or 0, u.get("output_tokens", 0) or 0
            if ci > 0:
                self.in_tok = ci
            if co > 0:
                self.out_tok = co
        elif t == "content_block_start":
            cb = root.get("content_block") or {}
            if cb.get("type") == "tool_use":
                self.slots.append({"id": cb.get("id", ""), "name": cb.get("name", ""), "args": ""})
            elif cb.get("type") == "text":
                self.text += cb.get("text") or ""
            elif cb.get("type") == "thinking":
                self.reasoning += cb.get("thinking") or ""
        elif t == "content_block_delta":
            d = root.get("delta") or {}
            if d.get("type") == "text_delta":
                self.text += d.get("text") or ""
            elif d.get("type") == "thinking_delta":
                self.reasoning += d.get("thinking") or ""
            elif d.get("type") == "input_json_delta":
                if self.slots:
                    self.slots[-1]["args"] += d.get("partial_json") or ""
        elif t == "message_delta":
            self.finish = (root.get("delta") or {}).get("stop_reason") or self.finish
            u = root.get("usage") or {}
            ci = u.get("input_tokens", 0) or 0
            co = u.get("output_tokens", 0) or 0
            if ci > 0:
                self.in_tok = ci
            if co > 0:
                self.out_tok = co


# ══════════ 复刻 handleResponsesData ══════════
class ResponsesState:
    def __init__(self):
        self.text, self.reasoning = "", ""
        self.slots = []
        self.finish = ""
        self.in_tok, self.out_tok, self.total = 0, 0, 0

    def handle(self, payload):
        if payload == "[DONE]":
            return
        root = json.loads(payload)
        t = root.get("type")
        if t == "response.output_text.delta":
            self.text += root.get("delta") or ""
        elif t in ("response.reasoning_summary_text.delta", "response.reasoning_text.delta"):
            self.reasoning += root.get("delta") or ""
        elif t == "response.output_item.added":
            item = root.get("item") or {}
            if item.get("type") == "function_call":
                self.slots.append({"id": item.get("call_id") or item.get("id") or "",
                                   "name": item.get("name") or "", "args": item.get("arguments") or ""})
        elif t == "response.function_call_arguments.delta":
            if self.slots:
                self.slots[-1]["args"] += root.get("delta") or ""
        elif t == "response.completed":
            r = root.get("response") or {}
            self.finish = r.get("status") or self.finish
            u = r.get("usage") or {}
            self.in_tok = u.get("input_tokens", 0) or 0
            self.out_tok = u.get("output_tokens", 0) or 0
            self.total = u.get("total_tokens", 0) or 0


AH = {"x-api-key": KEY, "anthropic-version": "2023-06-01"}
BEARER = {"Authorization": "Bearer " + KEY}

# ── 1. Anthropic 流式：纯文本 ──
print("1) Anthropic 流式（纯文本）")
resp = post("/v1/messages", AH, {"model": MODEL, "max_tokens": 32, "stream": True,
                                 "messages": [{"role": "user", "content": "Reply with exactly one word: ASTREAMOK"}]})
st = AnthropicState()
for p in sse_data_lines(resp):
    st.handle(p)
    if '"message_stop"' in p:
        break
check("累积文本 == ASTREAMOK", st.text.strip() == "ASTREAMOK", repr(st.text))
check("input_tokens > 0", st.in_tok > 0, str(st.in_tok))
check("output_tokens > 0", st.out_tok > 0, str(st.out_tok))
check("无工具槽", len(st.slots) == 0)

# ── 2. Anthropic 流式：工具调用（input_json_delta 分片累加）──
print("2) Anthropic 流式（工具调用）")
tools = [{"name": "get_weather", "description": "Get weather",
          "input_schema": {"type": "object", "properties": {"city": {"type": "string"}}, "required": ["city"]}}]
resp = post("/v1/messages", AH, {"model": MODEL, "max_tokens": 128, "stream": True, "tools": tools,
                                 "messages": [{"role": "user", "content": "Use get_weather for Beijing. No text."}]})
st = AnthropicState()
for p in sse_data_lines(resp):
    st.handle(p)
    if '"message_stop"' in p:
        break
check("恰好 1 个工具槽", len(st.slots) == 1, str(len(st.slots)))
if st.slots:
    s = st.slots[0]
    check("工具名 == get_weather", s["name"] == "get_weather", s["name"])
    check("工具 id 以 toolu_ 开头", s["id"].startswith("toolu_"), s["id"])
    try:
        parsed = json.loads(s["args"] or "{}")
    except Exception as e:
        parsed = None
        check("分片累加后是合法 JSON", False, str(e))
    if parsed is not None:
        check("分片累加后是合法 JSON", True, s["args"])
        check("city == Beijing", parsed.get("city") == "Beijing", str(parsed))
check("finish == tool_use", st.finish == "tool_use", st.finish)

# ── 3. Responses 流式：纯文本 ──
print("3) OpenAI Responses 流式（纯文本）")
resp = post("/v1/responses", BEARER, {"model": MODEL, "stream": True,
                                      "input": "Reply with exactly one word: RSTREAMOK"})
st = ResponsesState()
for p in sse_data_lines(resp):
    st.handle(p)
check("累积文本 == RSTREAMOK", st.text.strip() == "RSTREAMOK", repr(st.text))
check("total_tokens > 0", st.total > 0, str(st.total))
check("无工具槽", len(st.slots) == 0)

# ── 4. 非流式整体解析（复刻 parseAnthropicFull / parseResponsesFull 的字段路径）──
print("4) 非流式字段路径")
resp = post("/v1/messages", AH, {"model": MODEL, "max_tokens": 32,
                                 "messages": [{"role": "user", "content": "Reply with exactly one word: AFULL"}]})
body = json.loads(resp.read().decode("utf-8"))
blocks = [b.get("type") for b in (body.get("content") or [])]
text = "".join(b.get("text", "") for b in (body.get("content") or []) if b.get("type") == "text")
check("Anthropic content[].type == text", blocks == ["text"], str(blocks))
check("Anthropic 文本 == AFULL", text.strip() == "AFULL", repr(text))
check("Anthropic usage 可解析", (body.get("usage") or {}).get("input_tokens", 0) > 0)

resp = post("/v1/responses", BEARER, {"model": MODEL, "input": "Reply with exactly one word: RFULL"})
body = json.loads(resp.read().decode("utf-8"))
out = body.get("output") or []
text = "".join(c.get("text", "") for o in out if o.get("type") == "message"
               for c in (o.get("content") or []) if c.get("type") == "output_text")
check("Responses output[].type == message", [o.get("type") for o in out] == ["message"], str([o.get("type") for o in out]))
check("Responses 文本 == RFULL", text.strip() == "RFULL", repr(text))
check("Responses usage.total_tokens > 0", (body.get("usage") or {}).get("total_tokens", 0) > 0)

# ══════════ 5) 工具映射：OpenAI 形状 → Anthropic / Responses ══════════

def split_content(content):
    """复刻 splitOpenAiContent：把 OpenAI 形状的 content 拆成文本与图片。"""
    text, images = "", []
    if isinstance(content, str):
        text = content
    elif isinstance(content, list):
        for p in content:
            if not isinstance(p, dict):
                continue
            if p.get("type") == "text":
                text += p.get("text") or ""
            elif p.get("type") == "image_url":
                url = ((p.get("image_url") or {}).get("url")) or ""
                i = url.find("base64,")
                if i >= 0:
                    media = url[5:url.find(";")] if url.startswith("data:") else "image/jpeg"
                    images.append((media or "image/jpeg", url[i + 7:]))
    return text, images


def to_anthropic_messages(api_messages):
    """复刻 toAnthropicMessages：system 抽出、tool_calls→tool_use、连续 tool 结果合并成一条 user 消息。"""
    system_parts, out, pending = [], [], []

    def flush():
        nonlocal pending
        if pending:
            out.append({"role": "user", "content": pending})
        pending = []

    for m in api_messages:
        role = m.get("role")
        if role == "system":
            t, _ = split_content(m.get("content"))
            if t.strip():
                system_parts.append(t)
            continue
        if role == "tool":
            pending.append({"type": "tool_result", "tool_use_id": m.get("tool_call_id", ""),
                            "content": split_content(m.get("content"))[0]})
            continue
        flush()
        text, images = split_content(m.get("content"))
        tcs = m.get("tool_calls")
        if role == "assistant" and tcs:
            blocks = []
            if text:
                blocks.append({"type": "text", "text": text})
            for tc in tcs:
                fn = tc.get("function") or {}
                try:
                    parsed = json.loads(fn.get("arguments") or "{}")
                except Exception:
                    parsed = {}
                blocks.append({"type": "tool_use", "id": tc.get("id", ""),
                               "name": fn.get("name", ""), "input": parsed})
            out.append({"role": "assistant", "content": blocks})
            continue
        if images:
            blocks = [{"type": "image", "source": {"type": "base64", "media_type": md, "data": d}}
                      for md, d in images]
            if text:
                blocks.append({"type": "text", "text": text})
            out.append({"role": role, "content": blocks})
        else:
            out.append({"role": role, "content": text})
    flush()
    return "\n\n".join(system_parts), out


def to_responses_input(api_messages):
    """复刻 toResponsesInput：system→instructions，tool_calls→function_call，tool 结果→function_call_output。"""
    instructions, out = [], []
    for m in api_messages:
        role = m.get("role")
        if role == "system":
            t, _ = split_content(m.get("content"))
            if t.strip():
                instructions.append(t)
            continue
        if role == "tool":
            out.append({"type": "function_call_output", "call_id": m.get("tool_call_id", ""),
                        "output": split_content(m.get("content"))[0]})
            continue
        text, images = split_content(m.get("content"))
        if text or images:
            parts = []
            if text:
                parts.append({"type": "output_text" if role == "assistant" else "input_text", "text": text})
            for md, d in images:
                parts.append({"type": "input_image", "image_url": "data:%s;base64,%s" % (md, d)})
            out.append({"role": role, "content": parts})
        for tc in (m.get("tool_calls") or []):
            fn = tc.get("function") or {}
            out.append({"type": "function_call", "call_id": tc.get("id", ""), "name": fn.get("name", ""),
                        "arguments": fn.get("arguments") or "{}"})
    return "\n\n".join(instructions), out


TOOLS_OAI = [{"type": "function", "function": {
    "name": "get_weather", "description": "Get weather for a city",
    "parameters": {"type": "object", "properties": {"city": {"type": "string"}}, "required": ["city"]}}}]


def anthropic_tools(tools):
    return [{"name": t["function"]["name"], "description": t["function"]["description"],
             "input_schema": t["function"]["parameters"]} for t in tools]


def responses_tools(tools):
    return [{"type": "function", "name": t["function"]["name"],
             "description": t["function"]["description"], "parameters": t["function"]["parameters"]}
            for t in tools]


print("5) Anthropic 多轮工具调用（tool_use → tool_result 回填）")
api_msgs = [
    {"role": "system", "content": "You are a weather assistant. Use the tools when asked."},
    {"role": "user", "content": "Weather in Beijing and Shanghai? Call get_weather for each city."},
]
system, msgs = to_anthropic_messages(api_msgs)
check("system 被抽出到独立字段", system.startswith("You are a weather"), repr(system[:32]))
check("首条 message 是 user 文本", msgs[0]["role"] == "user" and msgs[0]["content"] == api_msgs[1]["content"])

resp = post("/v1/messages", AH, {"model": MODEL, "max_tokens": 256, "tools": anthropic_tools(TOOLS_OAI),
                                 "system": system, "messages": msgs})
body = json.loads(resp.read().decode("utf-8"))
uses = [b for b in (body.get("content") or []) if b.get("type") == "tool_use"]
check("第一轮返回 tool_use", len(uses) >= 1, str([b.get("name") for b in uses]))
if uses:
    check("tool_use.input 是对象而非字符串", isinstance(uses[0].get("input"), dict), str(uses[0].get("input")))
    check("tool_use.id 非空", bool(uses[0].get("id")), str(uses[0].get("id")))
    api_msgs.append({"role": "assistant", "content": "", "tool_calls": [
        {"id": u["id"], "type": "function",
         "function": {"name": u.get("name", ""), "arguments": json.dumps(u.get("input") or {})}} for u in uses]})
    for u in uses:
        api_msgs.append({"role": "tool", "tool_call_id": u["id"], "content": "25C sunny"})
    system2, msgs2 = to_anthropic_messages(api_msgs)
    tail = msgs2[-1]
    trs = [b for b in tail.get("content", []) if b.get("type") == "tool_result"]
    check("连续 tool_result 合并进同一条 user 消息",
          tail.get("role") == "user" and len(trs) == len(uses),
          "tool_result x%d / tool_use x%d" % (len(trs), len(uses)))
    check("tool_use_id 回填与上一轮一致", {b["tool_use_id"] for b in trs} == {u["id"] for u in uses})
    resp2 = post("/v1/messages", AH, {"model": MODEL, "max_tokens": 256, "tools": anthropic_tools(TOOLS_OAI),
                                      "system": system2, "messages": msgs2})
    body2 = json.loads(resp2.read().decode("utf-8"))
    txt2 = "".join(b.get("text", "") for b in (body2.get("content") or []) if b.get("type") == "text")
    check("回填后第二轮拿到最终文本", bool(txt2.strip()), repr(txt2[:60]))

print("6) OpenAI Responses 多轮工具调用（function_call → function_call_output）")
api_msgs2 = [
    {"role": "system", "content": "You are a weather assistant. Use the tools when asked."},
    {"role": "user", "content": "Weather in Beijing? Call get_weather."},
]
instr, items = to_responses_input(api_msgs2)
check("instructions 被抽出", instr.startswith("You are a weather"), repr(instr[:32]))
resp = post("/v1/responses", BEARER, {"model": MODEL, "instructions": instr, "input": items,
                                      "tools": responses_tools(TOOLS_OAI)})
body = json.loads(resp.read().decode("utf-8"))
calls = [o for o in (body.get("output") or []) if o.get("type") == "function_call"]
check("第一轮返回 function_call", len(calls) >= 1, str([c.get("name") for c in calls]))
if calls:
    check("function_call 带 call_id", all(c.get("call_id") for c in calls))
    api_msgs2.append({"role": "assistant", "content": "", "tool_calls": [
        {"id": c["call_id"], "type": "function",
         "function": {"name": c.get("name", ""), "arguments": c.get("arguments") or "{}"}} for c in calls]})
    for c in calls:
        api_msgs2.append({"role": "tool", "tool_call_id": c["call_id"], "content": "25C sunny"})
    instr2, items2 = to_responses_input(api_msgs2)
    kinds = [(i.get("type") or "message") for i in items2]
    check("输入同时含 function_call 与 function_call_output",
          "function_call" in kinds and "function_call_output" in kinds, str(kinds))
    resp2 = post("/v1/responses", BEARER, {"model": MODEL, "instructions": instr2, "input": items2,
                                           "tools": responses_tools(TOOLS_OAI)})
    body2 = json.loads(resp2.read().decode("utf-8"))
    txt2 = "".join(c.get("text", "") for o in (body2.get("output") or []) if o.get("type") == "message"
                   for c in (o.get("content") or []) if c.get("type") == "output_text")
    check("回填后第二轮拿到最终文本", bool(txt2.strip()), repr(txt2[:60]))

print()
print("==> PASS=%d  FAIL=%d" % (len(PASS), len(FAIL)))
if FAIL:
    print("失败项: " + ", ".join(FAIL))
    raise SystemExit(1)
