#!/usr/bin/env bash
# 刷新 baseline 前的安全核对（签名漂移版）。
#
# 与 tools/verify_baseline_refresh.sh 的区别：
#   那个脚本针对"整个文件改名"，按文件名做 旧->新 映射；
#   本脚本针对"同一文件里函数签名变了"（如 prefs: SharedPreferences 换成
#   presets: PresetRepository），detekt 的 baseline ID 里**含完整参数列表**，
#   参数一变就失去匹配，同一个存量问题会被报成"新增"。
#
# 做法：
#   1. 备份当前 baseline，重新生成到临时位置；
#   2. 把每条 ID 归一化成「规则名 + 实体名」（剥掉参数列表、忽略文件名）；
#   3. 断言：每一条"新增"都能在"消失"里找到归一化后相同的条目
#      —— 即"同一个规则、同一个函数，只是签名变了"；
#   4. 有任何一条解释不了就还原 baseline 并以非零退出。
#
# 用法：tools/verify_baseline_sigdrift.sh
set -e
cd "$(dirname "$0")/.." || exit 1

B=app/detekt-baseline.xml
cp -f "$B" /tmp/bl_before.xml

export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME=/home/sugar/Android/Sdk
cp -f local.properties local.properties.winbak
printf 'sdk.dir=/home/sugar/Android/Sdk\n' > local.properties
restore() { mv -f local.properties.winbak local.properties; }
trap restore EXIT

echo "=== 重新生成 baseline ==="
bash ./gradlew detektBaseline --console=plain 2>&1 | tail -2
cp -f "$B" /tmp/bl_after.xml

python3 - <<'PY'
import re, sys

def ids(path):
    xml = open(path, encoding='utf-8').read()
    return re.findall(r'<ID>(.*?)</ID>', xml, re.S)

def norm(entry):
    """规则名 + 实体名：剥掉参数列表、忽略文件名。
    'LongMethod:SessionSidebar.kt$... fun SessionSidebar( prefs: X, ... )'
      -> 'LongMethod:SessionSidebar'
    """
    rule, _, sig = entry.partition(':')
    # 实体名 = 签名里最后一个标识符（函数名 / 类名）
    body = sig.split('$', 1)[1] if '$' in sig else sig
    body = body.split('(', 1)[0]                      # 去掉参数列表
    name = re.findall(r'[A-Za-z_][A-Za-z0-9_]*', body)
    # 取末尾标识符：'fun SessionSidebar' -> SessionSidebar；'private fun SessionItem' -> SessionItem
    ident = name[-1] if name else '?'
    return f"{rule}:{ident}"

before = ids('/tmp/bl_before.xml')
after = ids('/tmp/bl_after.xml')
bs, as_ = set(before), set(after)

added = [a for a in after if a not in bs]
removed = [b for b in before if b not in as_]
print(f"条目数: before={len(before)}  after={len(after)}")
print(f"新增 {len(added)} 条，消失 {len(removed)} 条")

n_removed = {}
for r in removed:
    n_removed.setdefault(norm(r), []).append(r)

unexplained = []
for a in added:
    if norm(a) not in n_removed:
        unexplained.append(a)

print(f"其中无法用「同规则 + 同函数名、仅签名/文件漂移」解释的: {len(unexplained)} 条")
for u in unexplained[:40]:
    print("  [!] 疑似真正的新问题:", u[:200])

if unexplained:
    import shutil
    shutil.copy('/tmp/bl_before.xml', 'app/detekt-baseline.xml')
    print("\n已还原 baseline。请人工确认上面这些条目是否真的是新问题。")
    sys.exit(1)

print("\n核对通过：差异纯粹是签名/位置漂移，没有新问题被洗进 baseline。")
PY
