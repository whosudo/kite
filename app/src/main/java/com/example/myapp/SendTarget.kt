package com.example.myapp

/**
 * 发送目标：这次要发给哪个供应商、用哪个模型。
 *
 * 单独成文件是因为 detekt 的 `MatchingDeclarationName` 规则要求
 * "文件里只有一个顶层类声明时，文件名必须匹配类名"。
 * 与 `OutboundPayload.kt`（数据类 + 加工函数同文件）不同，
 * `SendDecisions.kt` 里全是函数，容不下这唯一的类。
 */
data class SendTarget(
    val provider: ApiProvider,
    val model: String
)
