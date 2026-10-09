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

print()
print("==> PASS=%d  FAIL=%d" % (len(PASS), len(FAIL)))
if FAIL:
    print("失败项: " + ", ".join(FAIL))
    raise SystemExit(1)
