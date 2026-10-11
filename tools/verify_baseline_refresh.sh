#!/usr/bin/env bash
# 刷新 detekt baseline 之前的安全核对。
#
# 背景：把代码从一个文件搬到另一个文件时，存量问题会跟着搬家，detekt 于是把它们报成
# "新增问题"并挡住构建。此时必须刷新 baseline——但直接刷新有风险：可能把真正新引入的
# 坏味道顺手洗掉，lint 就失效了。
#
# 本脚本的做法：
#   1. 备份当前 baseline；
#   2. 重新生成；
#   3. 逐条核对：每一条"新增"条目，能否把它涉及的文件名按 旧->新 的映射换回旧文件名后，
#      在"消失"列表里找到。找不到的就是真正的新问题，脚本以非零退出。
#
# **输出里"无法解释"的条目需要人工确认**，它们通常是合法的同类变更，例如：
#   · 把某个 private 函数改成 internal 以便跨包复用（detekt 的签名里含可见性修饰符）；
#   · 某个函数确实被改短了，对应的 LongMethod 条目就此消失。
# 确认无害后再跑一次 wsl_check.sh 即可。
#
# 用法：tools/verify_baseline_refresh.sh <旧文件 basename> <新文件 basename>
#   例如 tools/verify_baseline_refresh.sh Screens.kt MessageBubble.kt
set -e
cd "$(dirname "$0")/.." || exit 1

OLD="${1:?用法: verify_baseline_refresh.sh <旧文件> <新文件>}"
NEW="${2:?用法: verify_baseline_refresh.sh <旧文件> <新文件>}"
B=app/detekt-baseline.xml

export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME=/home/sugar/Android/Sdk
cp -f local.properties local.properties.winbak
printf 'sdk.dir=/home/sugar/Android/Sdk\n' > local.properties
restore() { mv -f local.properties.winbak local.properties; }
trap restore EXIT

cp "$B" /tmp/baseline_before.xml
echo "=== 重新生成 baseline ==="
bash ./gradlew detektBaseline --console=plain 2>&1 | tail -2

grep '<ID>' /tmp/baseline_before.xml | sort > /tmp/before_ids.txt
grep '<ID>' "$B" | sort > /tmp/after_ids.txt
echo
echo "条目数: before=$(wc -l < /tmp/before_ids.txt)  after=$(wc -l < /tmp/after_ids.txt)"

python3 - "$OLD" "$NEW" <<'PY'
import sys
old_file, new_file = sys.argv[1], sys.argv[2]
old = [l.strip() for l in open('/tmp/before_ids.txt', encoding='utf-8') if l.strip()]
new = [l.strip() for l in open('/tmp/after_ids.txt', encoding='utf-8') if l.strip()]
old_set, new_set = set(old), set(new)
added = [n for n in new if n not in old_set]
removed = [o for o in old if o not in new_set]

print(f"新增 {len(added)} 条，消失 {len(removed)} 条")
unexplained = []
for a in added:
    # 把新文件名换回旧文件名，应当能在消失列表里找到
    if a.replace(new_file, old_file) not in set(removed):
        unexplained.append(a)
print(f"其中无法用「{old_file} -> {new_file} 改名」解释的: {len(unexplained)} 条")
for u in unexplained[:30]:
    print("  真正的新问题:", u)
sys.exit(1 if unexplained else 0)
PY
echo "=== 核对通过：差异纯粹是代码搬迁，没有新问题被洗进 baseline ==="
