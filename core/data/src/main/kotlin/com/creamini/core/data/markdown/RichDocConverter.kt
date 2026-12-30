package com.creamini.core.data.markdown

import com.creamini.core.model.NoteTemplate
import com.creamini.core.model.NoteType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.TextSpanStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest

object RichDocConverter {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "kind"
    }

    fun encode(doc: RichDocument): String = json.encodeToString(doc)

    fun decode(raw: String): RichDocument {
        if (raw.isBlank()) return RichDocument()
        return runCatching { json.decodeFromString<RichDocument>(raw) }
            .getOrElse { fromMarkdown(raw) }
    }

    fun sha256(content: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(content.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun toPlainText(doc: RichDocument): String {
        val lines = mutableListOf<String>()
        for (block in doc.blocks) {
            when (block) {
                is RichBlock.Paragraph -> if (block.text.isNotBlank()) lines.add(block.text)
                is RichBlock.Heading -> if (block.text.isNotBlank()) lines.add(block.text)
                is RichBlock.Quote -> if (block.text.isNotBlank()) lines.add(block.text)
                is RichBlock.BulletItem -> if (block.text.isNotBlank()) lines.add("• ${block.text}")
                is RichBlock.OrderedItem -> if (block.text.isNotBlank()) lines.add("${block.index}. ${block.text}")
                is RichBlock.ChecklistItem -> {
                    val box = if (block.checked) "☑" else "☐"
                    if (block.text.isNotBlank()) lines.add("$box ${block.text}")
                }
                is RichBlock.Divider -> Unit
                is RichBlock.ImageBlock -> if (block.caption.isNotBlank()) lines.add("[Image] ${block.caption}")
                is RichBlock.AudioBlock -> lines.add("[Audio] ${block.title.ifBlank { "Voice memo" }}")
                is RichBlock.SketchBlock -> lines.add("[Sketch]")
                is RichBlock.LinkCardBlock -> lines.add(block.title?.takeIf { it.isNotBlank() } ?: block.url)
                is RichBlock.FileAttachmentBlock -> lines.add("[File] ${block.fileName}")
                is RichBlock.TableBlock -> {
                    lines.add(block.headers.joinToString(" | "))
                    block.rows.forEach { row -> lines.add(row.joinToString(" | ")) }
                }
            }
        }
        return lines.joinToString("\n").trim()
    }

    fun extractPlainText(type: NoteType, contentRaw: String): String {
        return when (type) {
            NoteType.MEMO_RICH -> toPlainText(decode(contentRaw))
            NoteType.MEMO_MD, NoteType.AI_CHAT -> stripMarkdownForPreview(contentRaw)
        }
    }

    fun stripMarkdownForPreview(md: String): String {
        return md
            .replace(Regex("<(?:think|thinking)>[\\s\\S]*?</(?:think|thinking)>", RegexOption.IGNORE_CASE), " ")
            .replace(Regex("```[\\s\\S]*?```"), " [Code] ")
            .replace(Regex("^#{1,6}\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("[*_~`>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun applyInlineSpansToMarkdown(text: String, spans: List<TextSpanStyle>): String {
        if (spans.isEmpty() || text.isEmpty()) return text
        // Sort non-overlapping spans from end to start to safely wrap
        val sorted = spans
            .filter { it.start >= 0 && it.end <= text.length && it.start < it.end }
            .sortedByDescending { it.start }
        var result = text
        var lastStart = Int.MAX_VALUE
        for (span in sorted) {
            if (span.end > lastStart) continue
            lastStart = span.start
            var inner = result.substring(span.start, span.end)
            if (span.bold) inner = "**$inner**"
            if (span.italic) inner = "*$inner*"
            if (span.strikethrough) inner = "~~$inner~~"
            if (span.underline) inner = "<u>$inner</u>"
            if (!span.highlightColorKey.isNullOrBlank()) inner = "<mark>$inner</mark>"
            result = result.substring(0, span.start) + inner + result.substring(span.end)
        }
        return result
    }

    fun toMarkdown(title: String, doc: RichDocument, relativeMediaDir: String? = null): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) {
            sb.append("# ").append(title.trim()).append("\n\n")
        }
        for (block in doc.blocks) {
            when (block) {
                is RichBlock.Paragraph -> {
                    sb.append(applyInlineSpansToMarkdown(block.text, block.spans)).append("\n\n")
                }
                is RichBlock.Heading -> {
                    val hashes = "#".repeat(block.level.coerceIn(1, 3))
                    sb.append(hashes).append(' ').append(applyInlineSpansToMarkdown(block.text, block.spans)).append("\n\n")
                }
                is RichBlock.Quote -> {
                    block.text.lines().forEach { line -> sb.append("> ").append(line).append('\n') }
                    sb.append('\n')
                }
                is RichBlock.BulletItem -> {
                    sb.append("- ").append(applyInlineSpansToMarkdown(block.text, block.spans)).append('\n')
                }
                is RichBlock.OrderedItem -> {
                    sb.append("${block.index}. ").append(applyInlineSpansToMarkdown(block.text, block.spans)).append('\n')
                }
                is RichBlock.ChecklistItem -> {
                    val mark = if (block.checked) "x" else " "
                    sb.append("- [$mark] ").append(applyInlineSpansToMarkdown(block.text, block.spans)).append('\n')
                }
                is RichBlock.Divider -> sb.append("---\n\n")
                is RichBlock.ImageBlock -> {
                    val path = resolveExportPath(block.localPath, relativeMediaDir)
                    sb.append("![${block.caption}]($path)\n\n")
                }
                is RichBlock.AudioBlock -> {
                    val path = resolveExportPath(block.localPath, relativeMediaDir)
                    val label = block.title.ifBlank { "Voice Recording" }
                    sb.append("[$label]($path)\n\n")
                }
                is RichBlock.SketchBlock -> {
                    val path = resolveExportPath(block.previewPath, relativeMediaDir)
                    sb.append("![Sketch]($path)\n\n")
                }
                is RichBlock.LinkCardBlock -> {
                    val label = block.title?.takeIf { it.isNotBlank() } ?: block.url
                    sb.append("[$label](${block.url})\n\n")
                }
                is RichBlock.FileAttachmentBlock -> {
                    val path = resolveExportPath(block.localPath, relativeMediaDir)
                    sb.append("[Attachment: ${block.fileName}]($path)\n\n")
                }
                is RichBlock.TableBlock -> {
                    val cols = maxOf(block.headers.size, block.rows.maxOfOrNull { it.size } ?: 1)
                    val normHeaders = List(cols) { idx -> block.headers.getOrElse(idx) { "" }.replace("|", "\\|") }
                    sb.append("| ").append(normHeaders.joinToString(" | ")).append(" |\n")
                    sb.append("| ").append(List(cols) { "---" }.joinToString(" | ")).append(" |\n")
                    for (row in block.rows) {
                        val normRow = List(cols) { idx -> row.getOrElse(idx) { "" }.replace("|", "\\|") }
                        sb.append("| ").append(normRow.joinToString(" | ")).append(" |\n")
                    }
                    sb.append('\n')
                }
            }
        }
        return sb.toString().trimEnd() + "\n"
    }

    private fun resolveExportPath(localPath: String, relativeMediaDir: String?): String {
        if (relativeMediaDir == null) return localPath
        val fileName = localPath.substringAfterLast('/').substringAfterLast('\\')
        return "$relativeMediaDir/$fileName"
    }

    fun fromMarkdown(markdown: String): RichDocument {
        if (markdown.isBlank()) return RichDocument()
        val lines = markdown.replace("\r\n", "\n").lines()
        val blocks = mutableListOf<RichBlock>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            val trimmed = line.trim()
            when {
                trimmed.isEmpty() -> {
                    i++
                }
                trimmed == "---" || trimmed == "***" || trimmed == "___" -> {
                    blocks.add(RichBlock.Divider())
                    i++
                }
                trimmed.startsWith("### ") -> {
                    blocks.add(RichBlock.Heading(level = 3, text = trimmed.removePrefix("### ").trim()))
                    i++
                }
                trimmed.startsWith("## ") -> {
                    blocks.add(RichBlock.Heading(level = 2, text = trimmed.removePrefix("## ").trim()))
                    i++
                }
                trimmed.startsWith("# ") -> {
                    blocks.add(RichBlock.Heading(level = 1, text = trimmed.removePrefix("# ").trim()))
                    i++
                }
                trimmed.startsWith("> ") -> {
                    blocks.add(RichBlock.Quote(text = trimmed.removePrefix("> ")))
                    i++
                }
                Regex("^[-*]\\s+\\[([ xX])]\\s+(.*)$").matches(trimmed) -> {
                    val m = Regex("^[-*]\\s+\\[([ xX])]\\s+(.*)$").matchEntire(trimmed)!!
                    blocks.add(
                        RichBlock.ChecklistItem(
                            checked = m.groupValues[1].equals("x", ignoreCase = true),
                            text = m.groupValues[2]
                        )
                    )
                    i++
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    blocks.add(RichBlock.BulletItem(text = trimmed.substring(2)))
                    i++
                }
                Regex("^(\\d+)\\.\\s+(.*)$").matches(trimmed) -> {
                    val m = Regex("^(\\d+)\\.\\s+(.*)$").matchEntire(trimmed)!!
                    blocks.add(
                        RichBlock.OrderedItem(
                            index = m.groupValues[1].toIntOrNull() ?: 1,
                            text = m.groupValues[2]
                        )
                    )
                    i++
                }
                trimmed.startsWith("|") && i + 1 < lines.size && lines[i + 1].trim().matches(Regex("^\\|?\\s*:?-{3,}.*")) -> {
                    val headers = splitTableRow(trimmed)
                    i += 2
                    val rows = mutableListOf<List<String>>()
                    while (i < lines.size && lines[i].trim().startsWith("|")) {
                        rows.add(splitTableRow(lines[i].trim()))
                        i++
                    }
                    blocks.add(RichBlock.TableBlock(headers = headers, rows = rows.ifEmpty { listOf(List(headers.size) { "" }) }))
                }
                else -> {
                    blocks.add(RichBlock.Paragraph(text = line))
                    i++
                }
            }
        }
        return RichDocument(blocks = blocks.ifEmpty { listOf(RichBlock.Paragraph()) })
    }

    private fun splitTableRow(row: String): List<String> {
        return row.trim().removePrefix("|").removeSuffix("|").split("|").map { it.trim() }
    }

    fun builtInTemplates(): List<NoteTemplate> {
        val now = 1_700_000_000_000L
        return listOf(
            NoteTemplate(
                id = "tpl_daily_diary",
                name = "每日日记 · Daily Diary",
                description = "记录今日心情、亮点与明日计划",
                noteType = NoteType.MEMO_RICH,
                titleTemplate = "今日随笔",
                contentRaw = encode(
                    RichDocument(
                        blocks = listOf(
                            RichBlock.Heading(level = 2, text = "今日亮点 / Highlights"),
                            RichBlock.BulletItem(text = ""),
                            RichBlock.Heading(level = 2, text = "所思所感 / Reflections"),
                            RichBlock.Paragraph(text = ""),
                            RichBlock.Divider(),
                            RichBlock.Heading(level = 2, text = "明日最关键的 3 件事"),
                            RichBlock.ChecklistItem(text = ""),
                            RichBlock.ChecklistItem(text = ""),
                            RichBlock.ChecklistItem(text = "")
                        )
                    )
                ),
                isBuiltIn = true,
                createdAt = now,
                updatedAt = now
            ),
            NoteTemplate(
                id = "tpl_meeting_notes",
                name = "会议纪要 · Meeting Notes",
                description = "参会人、核心议题、决议与行动项",
                noteType = NoteType.MEMO_RICH,
                titleTemplate = "会议纪要：",
                contentRaw = encode(
                    RichDocument(
                        blocks = listOf(
                            RichBlock.Quote(text = "时间：  |  参会人："),
                            RichBlock.Heading(level = 2, text = "核心议题与讨论"),
                            RichBlock.BulletItem(text = ""),
                            RichBlock.Heading(level = 2, text = "关键决议"),
                            RichBlock.OrderedItem(index = 1, text = ""),
                            RichBlock.Heading(level = 2, text = "Action Items / 待办跟进"),
                            RichBlock.ChecklistItem(text = "@负责人 - 任务内容")
                        )
                    )
                ),
                isBuiltIn = true,
                createdAt = now,
                updatedAt = now
            ),
            NoteTemplate(
                id = "tpl_book_notes",
                name = "读书笔记 · Reading Notes",
                description = "书摘金句、核心观点与个人启发",
                noteType = NoteType.MEMO_RICH,
                titleTemplate = "《》读书笔记",
                contentRaw = encode(
                    RichDocument(
                        blocks = listOf(
                            RichBlock.Quote(text = "作者：  |  阅读进度："),
                            RichBlock.Heading(level = 2, text = "核心观点"),
                            RichBlock.BulletItem(text = ""),
                            RichBlock.Heading(level = 2, text = "精彩摘录"),
                            RichBlock.Quote(text = ""),
                            RichBlock.Heading(level = 2, text = "个人启发与实践"),
                            RichBlock.Paragraph(text = "")
                        )
                    )
                ),
                isBuiltIn = true,
                createdAt = now,
                updatedAt = now
            ),
            NoteTemplate(
                id = "tpl_weekly_review",
                name = "周复盘 · Weekly Review",
                description = "成果回顾、问题反思与下周目标",
                noteType = NoteType.MEMO_RICH,
                titleTemplate = "本周复盘",
                contentRaw = encode(
                    RichDocument(
                        blocks = listOf(
                            RichBlock.Heading(level = 2, text = "本周成就 / Wins"),
                            RichBlock.BulletItem(text = ""),
                            RichBlock.Heading(level = 2, text = "待改进 / Lessons Learned"),
                            RichBlock.BulletItem(text = ""),
                            RichBlock.Heading(level = 2, text = "下周重点目标"),
                            RichBlock.ChecklistItem(text = ""),
                            RichBlock.ChecklistItem(text = "")
                        )
                    )
                ),
                isBuiltIn = true,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
