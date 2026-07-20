package com.example.fitlocket.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/**
 * Định dạng số với dấu chấm phân cách hàng nghìn.
 * Ví dụ: 12345 → "12.345"
 */
fun formatNumber(number: Number): String {
    val longVal = number.toLong()
    // Safety: nếu số quá lớn (trong thực tế không xảy ra), trả về số gốc
    if (longVal < 0) return "0"
    return longVal.toString().reversed().chunked(3).joinToString(".").reversed()
}

/**
 * Phân tích cú pháp Markdown cơ bản sang AnnotatedString của Jetpack Compose.
 */
fun parseMarkdown(text: String): AnnotatedString {
    return buildAnnotatedString {
        val lines = text.split("\n")
        lines.forEachIndexed { index, line ->
            var currentLine = line
            
            // Xử lý Header (#, ##, ###, ####)
            var headerLevel = 0
            if (currentLine.startsWith("# ")) {
                headerLevel = 1
                currentLine = currentLine.substring(2)
            } else if (currentLine.startsWith("## ")) {
                headerLevel = 2
                currentLine = currentLine.substring(3)
            } else if (currentLine.startsWith("### ")) {
                headerLevel = 3
                currentLine = currentLine.substring(4)
            } else if (currentLine.startsWith("#### ")) {
                headerLevel = 4
                currentLine = currentLine.substring(5)
            }

            // Xử lý danh sách gạch đầu dòng (* hoặc -)
            var isBullet = false
            if (currentLine.trimStart().startsWith("* ") || currentLine.trimStart().startsWith("- ")) {
                isBullet = true
                val indent = currentLine.indexOfFirst { it != ' ' && it != '\t' }
                if (indent > 0) {
                    append(" ".repeat(indent))
                }
                append("• ")
                currentLine = currentLine.trimStart().substring(2)
            }

            val spanStyle = when (headerLevel) {
                1 -> SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)
                2 -> SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold)
                3 -> SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold)
                4 -> SpanStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
                else -> null
            }

            if (spanStyle != null) {
                withStyle(spanStyle) {
                    appendFormattedInlineText(currentLine)
                }
            } else {
                appendFormattedInlineText(currentLine)
            }

            if (index < lines.lastIndex) {
                append("\n")
            }
        }
    }
}

private fun AnnotatedString.Builder.appendFormattedInlineText(text: String) {
    var i = 0
    while (i < text.length) {
        // In đậm với **
        if (text.startsWith("**", i)) {
            val endIdx = text.indexOf("**", i + 2)
            if (endIdx != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(text.substring(i + 2, endIdx))
                }
                i = endIdx + 2
                continue
            }
        }
        
        // In nghiêng với * hoặc _
        if (text[i] == '*' && i + 1 < text.length && text[i+1] != '*') {
            val endIdx = text.indexOf('*', i + 1)
            if (endIdx != -1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(text.substring(i + 1, endIdx))
                }
                i = endIdx + 1
                continue
            }
        }
        if (text[i] == '_' && i + 1 < text.length && text[i+1] != '_') {
            val endIdx = text.indexOf('_', i + 1)
            if (endIdx != -1) {
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(text.substring(i + 1, endIdx))
                }
                i = endIdx + 1
                continue
            }
        }

        append(text[i])
        i++
    }
}
