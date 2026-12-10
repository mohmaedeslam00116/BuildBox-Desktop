package com.buildbox.desktop

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * CONV-01 / CONV-02: Streaming-safe Markdown block parser & Compose renderer.
 * Handles headings, lists, and fenced code blocks including unclosed fences during live streaming.
 */
sealed class MarkdownBlock {
    data class Heading(val level: Int, val text: String) : MarkdownBlock()
    data class CodeFence(val language: String, val code: String, val isClosed: Boolean) : MarkdownBlock()
    data class BulletLine(val marker: String, val text: String) : MarkdownBlock()
    data class Paragraph(val text: String) : MarkdownBlock()
}

object HarnessMarkdownParser {
    fun parse(markdown: String): List<MarkdownBlock> {
        if (markdown.isBlank()) return emptyList()
        val blocks = ArrayList<MarkdownBlock>()
        val lines = markdown.lines()
        val paraBuffer = ArrayList<String>()
        var inFence = false
        var fenceLang = ""
        val fenceLines = ArrayList<String>()

        fun flushParagraph() {
            if (paraBuffer.isNotEmpty()) {
                blocks.add(MarkdownBlock.Paragraph(paraBuffer.joinToString("\n")))
                paraBuffer.clear()
            }
        }

        for (rawLine in lines) {
            val trimmed = rawLine.trimStart()
            if (trimmed.startsWith("```")) {
                if (!inFence) {
                    flushParagraph()
                    inFence = true
                    fenceLang = trimmed.removePrefix("```").trim()
                    fenceLines.clear()
                } else {
                    blocks.add(MarkdownBlock.CodeFence(fenceLang, fenceLines.joinToString("\n"), isClosed = true))
                    inFence = false
                    fenceLang = ""
                    fenceLines.clear()
                }
                continue
            }

            if (inFence) {
                fenceLines.add(rawLine)
                continue
            }

            when {
                trimmed.isBlank() -> flushParagraph()
                trimmed.startsWith("### ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(3, trimmed.removePrefix("### ").trim()))
                }
                trimmed.startsWith("## ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(2, trimmed.removePrefix("## ").trim()))
                }
                trimmed.startsWith("# ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.Heading(1, trimmed.removePrefix("# ").trim()))
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    flushParagraph()
                    blocks.add(MarkdownBlock.BulletLine("•", trimmed.drop(2).trim()))
                }
                else -> paraBuffer.add(rawLine)
            }
        }

        if (inFence) {
            blocks.add(MarkdownBlock.CodeFence(fenceLang, fenceLines.joinToString("\n"), isClosed = false))
        }
        flushParagraph()
        return blocks
    }
}

@Composable
fun HarnessMarkdownText(
    markdown: String,
    isStreaming: Boolean,
    onCopyCode: (String) -> Unit
) {
    if (markdown.isBlank()) {
        if (isStreaming) {
            Text(
                "جاري التفكير والتنفيذ...",
                color = DesktopColors.TextMuted,
                fontSize = 13.sp
            )
        }
        return
    }

    val blocks = remember(markdown) { HarnessMarkdownParser.parse(markdown) }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            blocks.forEach { block ->
                when (block) {
                    is MarkdownBlock.Heading -> {
                        val size = when (block.level) {
                            1 -> 16.sp
                            2 -> 14.5.sp
                            else -> 13.5.sp
                        }
                        Text(
                            text = block.text,
                            color = DesktopColors.TextPrimary,
                            fontSize = size,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = (size.value + 6).sp
                        )
                    }
                    is MarkdownBlock.BulletLine -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(block.marker, color = DesktopColors.BrandIndigoLight, fontSize = 13.sp)
                            Text(
                                text = block.text,
                                color = DesktopColors.TextPrimary,
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    is MarkdownBlock.Paragraph -> {
                        Text(
                            text = block.text,
                            color = DesktopColors.TextPrimary,
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        )
                    }
                    is MarkdownBlock.CodeFence -> {
                        Surface(
                            color = DesktopColors.Background,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, DesktopColors.BorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "\u200E${block.language.ifBlank { "code" }}" + if (!block.isClosed) " · streaming" else "",
                                        color = DesktopColors.TextMuted,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 10.sp
                                    )
                                    Icon(
                                        Icons.Default.ContentCopy,
                                        "نسخ الكود",
                                        tint = DesktopColors.TextMuted,
                                        modifier = Modifier
                                            .size(13.dp)
                                            .pointerHoverIcon(PointerIcon.Hand)
                                            .clickable { onCopyCode(block.code) }
                                    )
                                }
                                Text(
                                    text = "\u200E${block.code}",
                                    color = DesktopColors.TextSecondary,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.5.sp,
                                    lineHeight = 17.sp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(start = 10.dp, end = 10.dp, bottom = 9.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
