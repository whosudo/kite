#!/usr/bin/env bash
# LaTeX 渲染实测回归（AGENTS.md 坑 #8 的强制要求：改 Markwon 配置后必须看图验证）。
#
# 不经模型，直接用 intent extra 喂一张含公式的表格给 TableFullscreenActivity，
# 验证 SelectableMarkdownCell → markwonInstance → setMarkdown 这条链。
# 用法：wsl -d archlinux -- bash /mnt/e/1mycode/Myapp/tools/latex_render_check.sh
#
# 四个用例对应四条必须同时成立的行为：
#   行内 $E=mc^2$      → 渲染成排版公式（单 $ 要被补成 $$）
#   块级 $$…$$         → 渲染成带上下限的积分
#   $5 and $10         → 保持原文（不能被误判成公式）
#   $\alpha + \beta$   → 渲染成希腊字母
export JAVA_HOME=/home/sugar/jdk17
export PATH="$JAVA_HOME/bin:$PATH"
export ANDROID_HOME=/home/sugar/Android/Sdk
ADB=$ANDROID_HOME/platform-tools/adb
S=emulator-5556
cd /mnt/e/1mycode/Myapp

# headers / alignments 必须用 --esal（StringArrayList）：用 --es 会被
# getStringArrayListExtra 读成 null，接着 take(headers.size) 变成 take(0)，一个单元格都不渲染。
HEADERS='项目,公式,说明'
ALIGN='Start,Center,Start'
# JSON 里的反斜杠必须写成 \\（JSON 转义），否则 Gson 报 Invalid escape sequence。
ROWS='[["行内","$E=mc^2$","单 dollar 定界符"],["块级","$$\\int_0^1 x^2 dx = \\frac{1}{3}$$","独占一行"],["金额","$5 and $10","不该被当成公式"],["希腊字母","$\\alpha + \\beta$","反斜杠命令"]]'

$ADB -s $S shell input keyevent 4 >/dev/null 2>&1; sleep 1
# 必须 force-stop：该 Activity 不重读 onNewIntent 的 extras，不杀进程只会把 intent 投递给旧实例。
$ADB -s $S shell am force-stop com.example.myapp; sleep 1

$ADB -s $S logcat -c
$ADB -s $S shell "am start -W -n com.example.myapp/.TableFullscreenActivity --esal headers '$HEADERS' --esal alignments '$ALIGN' --es rows '$ROWS'"
sleep 5

echo "=== crash? ==="
$ADB -s $S logcat -d -v brief 2>/dev/null | grep -E "FATAL EXCEPTION|MalformedJson" | head -3 || echo "(no crash)"
echo "=== focus ==="
$ADB -s $S shell dumpsys window 2>/dev/null | grep -m1 "mCurrentFocus" || true
echo "=== 截图（必须看图，不能只查文本：占位符画的就是 LaTeX 原文）==="
$ADB -s $S exec-out screencap -p > /tmp/latex_table.png
ls -l /tmp/latex_table.png
