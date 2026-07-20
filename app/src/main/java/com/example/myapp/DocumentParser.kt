package com.example.myapp

import org.apache.poi.xslf.usermodel.XMLSlideShow
import org.apache.poi.xslf.usermodel.XSLFTextShape
import org.apache.poi.xssf.usermodel.XSSFWorkbook
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.ByteArrayInputStream

object DocumentParser {

    val supportedExtensions = setOf("docx", "xlsx", "pptx")

    fun parseDocument(fileName: String, bytes: ByteArray): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return try {
            when (ext) {
                "docx" -> parseDocx(bytes)
                "xlsx" -> parseXlsx(bytes)
                "pptx" -> parsePptx(bytes)
                "doc", "xls", "ppt" -> "暂不支持旧版 Office 格式 .$ext，请在 Office 中另存为 .${ext}x（如 .docx/.xlsx/.pptx）后重试"
                else -> "不支持的文件格式: .$ext"
            }
        } catch (e: Exception) {
            "解析文件 `$fileName` 失败: ${e.message}"
        }
    }

    private fun parseDocx(bytes: ByteArray): String {
        return XWPFDocument(ByteArrayInputStream(bytes)).use { doc ->
            val sb = StringBuilder()
            for (element in doc.bodyElements) {
                when (element) {
                    is org.apache.poi.xwpf.usermodel.XWPFParagraph -> {
                        val text = element.text?.trim()
                        if (!text.isNullOrEmpty()) {
                            val level = element.style?.let { style ->
                                if (style.startsWith("Heading")) style.removePrefix("Heading").toIntOrNull() else null
                            }
                            if (level != null && level in 1..6) {
                                sb.appendLine("${"#".repeat(level)} $text")
                            } else {
                                sb.appendLine(text)
                            }
                        }
                    }
                    is org.apache.poi.xwpf.usermodel.XWPFTable -> {
                        sb.appendLine()
                        val rows = element.rows
                        if (rows.isNotEmpty()) {
                            val headerCells = rows[0].tableCells.map { it.text?.trim() ?: "" }
                            sb.appendLine("| ${headerCells.joinToString(" | ")} |")
                            sb.appendLine("| ${headerCells.joinToString(" | ") { "---" }} |")
                            for (i in 1 until rows.size) {
                                val cells = rows[i].tableCells.map { it.text?.trim() ?: "" }
                                sb.appendLine("| ${cells.joinToString(" | ")} |")
                            }
                        }
                        sb.appendLine()
                    }
                }
            }
            sb.toString().trim()
        }
    }

    private fun parseXlsx(bytes: ByteArray): String {
        return XSSFWorkbook(ByteArrayInputStream(bytes)).use { workbook ->
            parseWorkbook(workbook.numberOfSheets) { workbook.getSheetAt(it) }
        }
    }

    private fun parseWorkbook(
        sheetCount: Int,
        getSheet: (Int) -> org.apache.poi.ss.usermodel.Sheet
    ): String {
        val sb = StringBuilder()
        for (i in 0 until sheetCount) {
            val sheet = getSheet(i)
            if (sheetCount > 1) {
                sb.appendLine("## ${sheet.sheetName}")
                sb.appendLine()
            }
            val lastRow = sheet.lastRowNum
            if (lastRow < 0) continue
            var maxCols = 0
            for (rowIdx in 0..lastRow) {
                val row = sheet.getRow(rowIdx) ?: continue
                maxCols = maxOf(maxCols, row.lastCellNum.toInt())
            }
            if (maxCols == 0) continue
            for (rowIdx in 0..lastRow) {
                val row = sheet.getRow(rowIdx)
                val cells = (0 until maxCols).map { colIdx ->
                    val cell = row?.getCell(colIdx)
                    cell?.let { getCellValue(it) } ?: ""
                }
                sb.appendLine("| ${cells.joinToString(" | ")} |")
                if (rowIdx == 0) {
                    sb.appendLine("| ${cells.joinToString(" | ") { "---" }} |")
                }
            }
            sb.appendLine()
        }
        return sb.toString().trim()
    }

    private fun parsePptx(bytes: ByteArray): String {
        return XMLSlideShow(ByteArrayInputStream(bytes)).use { slideShow ->
            val sb = StringBuilder()
            for ((idx, slide) in slideShow.slides.withIndex()) {
                sb.appendLine("## 第${idx + 1}页")
                sb.appendLine()
                for (shape in slide.shapes) {
                    if (shape is XSLFTextShape) {
                        val text = shape.text?.trim()
                        if (!text.isNullOrEmpty()) {
                            sb.appendLine(text)
                        }
                    }
                }
                sb.appendLine()
            }
            sb.toString().trim()
        }
    }

    private fun getCellValue(cell: org.apache.poi.ss.usermodel.Cell): String {
        return when (cell.cellType) {
            org.apache.poi.ss.usermodel.CellType.STRING -> cell.stringCellValue?.trim() ?: ""
            org.apache.poi.ss.usermodel.CellType.NUMERIC -> {
                val num = cell.numericCellValue
                if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
            }
            org.apache.poi.ss.usermodel.CellType.BOOLEAN -> cell.booleanCellValue.toString()
            org.apache.poi.ss.usermodel.CellType.FORMULA -> {
                try {
                    when (cell.cachedFormulaResultType) {
                        org.apache.poi.ss.usermodel.CellType.STRING -> cell.stringCellValue?.trim() ?: ""
                        org.apache.poi.ss.usermodel.CellType.NUMERIC -> {
                            val num = cell.numericCellValue
                            if (num == num.toLong().toDouble()) num.toLong().toString() else num.toString()
                        }
                        org.apache.poi.ss.usermodel.CellType.BOOLEAN -> cell.booleanCellValue.toString()
                        else -> ""
                    }
                } catch (_: Exception) { "" }
            }
            org.apache.poi.ss.usermodel.CellType.BLANK -> ""
            else -> ""
        }
    }
}
