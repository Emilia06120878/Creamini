package com.creamini.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.creamini.core.data.crash.CrashLogStore
import com.creamini.core.data.db.CalendarEventEntity
import com.creamini.core.data.db.ChineseTokenizer
import com.creamini.core.data.db.CreaminiDatabase
import com.creamini.core.data.db.NoteBodyStorage
import com.creamini.core.data.db.NoteEntity
import com.creamini.core.data.db.NoteTagCrossRef
import com.creamini.core.data.db.ReminderEntity
import com.creamini.core.data.db.SubtaskEntity
import com.creamini.core.data.db.TagEntity
import com.creamini.core.data.db.TodoEntity
import com.creamini.core.data.di.DataModule
import com.creamini.core.data.markdown.MarkdownImportUtils
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.data.media.MediaStorageManager
import com.creamini.core.data.reminder.EventReminderCalculator
import com.creamini.core.data.reminder.ReminderHealthStatus
import com.creamini.core.data.reminder.ReminderScheduler
import com.creamini.core.data.repo.NoteRepository
import com.creamini.core.data.repo.SearchMatchEngine
import com.creamini.core.data.repo.SearchRepository
import com.creamini.core.data.sync.LocalBackupManager
import com.creamini.core.data.sync.MergeDecision
import com.creamini.core.data.sync.SyncCrypto
import com.creamini.core.data.sync.ThreeWayMergeLogic
import com.creamini.core.data.sync.WebDavClient
import com.creamini.core.data.sync.WebDavConfig
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.AppPreferences
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.CustomFontInfo
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.FontPreset
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.LaunchTab
import com.creamini.core.model.LinkItemType
import com.creamini.core.model.LockTimeoutOption
import com.creamini.core.model.MarkdownRenderSettings
import com.creamini.core.model.Note
import com.creamini.core.model.NoteLayoutMode
import com.creamini.core.model.NoteSortOrder
import com.creamini.core.model.NoteType
import com.creamini.core.model.RecurrenceFrequency
import com.creamini.core.model.RecurrenceRule
import com.creamini.core.model.ReminderTargetType
import com.creamini.core.model.RichBlock
import com.creamini.core.model.RichDocument
import com.creamini.core.model.SearchFilter
import com.creamini.core.model.SyncMode
import com.creamini.core.model.TextSpanStyle
import com.creamini.core.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Credentials
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.security.GeneralSecurityException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream

/**
 * Unit tests for the pure-JVM logic in :core:data: FTS Chinese tokenizer, rich-document converters,
 * markdown import helpers, sync crypto, three-way merge decisions and the WebDAV client.
 */
class CoreDataLogicTest {

    // ---------------------------------------------------------------------------------------------
    // ChineseTokenizer
    // ---------------------------------------------------------------------------------------------

    @Test
    fun tokenizeForIndex_singleChineseCharacter_emitsUnigramOnly() {
        assertEquals("春", ChineseTokenizer.tokenizeForIndex("春"))
    }

    @Test
    fun tokenizeForIndex_twoChineseCharacters_emitsUnigramAndBigram() {
        assertEquals("春 春节 节", ChineseTokenizer.tokenizeForIndex("春节"))
    }

    @Test
    fun tokenizeForIndex_fourChineseCharacters_emitsUnigramsAndOverlappingBigrams() {
        assertEquals(
            "春 春节 节 节快 快 快乐 乐",
            ChineseTokenizer.tokenizeForIndex("春节快乐")
        )
    }

    @Test
    fun tokenizeForIndex_mixedChineseAndEnglish_lowercasesLatinAndKeepsWordsWhole() {
        assertEquals(
            "hello 世 世界 界 2025",
            ChineseTokenizer.tokenizeForIndex("Hello 世界 2025")
        )
        assertEquals(
            "abc 中 中文 文",
            ChineseTokenizer.tokenizeForIndex("abc中文")
        )
    }

    @Test
    fun tokenizeForIndex_blankOrPunctuationOnly_returnsEmpty() {
        assertEquals("", ChineseTokenizer.tokenizeForIndex(""))
        assertEquals("", ChineseTokenizer.tokenizeForIndex("   \n\t "))
        assertEquals("", ChineseTokenizer.tokenizeForIndex("，。！？  "))
    }

    @Test
    fun tokenizeForIndex_splitsCjkRunsAtPunctuation() {
        assertEquals(
            "你 你好 好 世 世界 界",
            ChineseTokenizer.tokenizeForIndex("你好，世界")
        )
    }

    @Test
    fun buildFtsQuery_handlesOneTwoAndMultiCharacterChinese() {
        assertEquals("", ChineseTokenizer.buildFtsQuery(""))
        assertEquals("", ChineseTokenizer.buildFtsQuery("   "))
        assertEquals("\"春\"", ChineseTokenizer.buildFtsQuery("春"))
        assertEquals("\"春节\"", ChineseTokenizer.buildFtsQuery("春节"))
        assertEquals(
            "\"春节\" AND \"节快\" AND \"快乐\"",
            ChineseTokenizer.buildFtsQuery("春节快乐")
        )
        // Punctuation separates runs: 你好 + 世界 => two bigrams.
        assertEquals("\"你好\" AND \"世界\"", ChineseTokenizer.buildFtsQuery("你好，世界"))
    }

    @Test
    fun buildFtsQuery_mixedEnglishAndChinese_producesValidFts4PrefixTokens() {
        assertEquals(
            "hello* AND \"世界\" AND 2025*",
            ChineseTokenizer.buildFtsQuery("Hello 世界 2025")
        )
        assertEquals("a* AND \"春\"", ChineseTokenizer.buildFtsQuery("a 春"))
        assertEquals("todo* AND \"清单\"", ChineseTokenizer.buildFtsQuery("TODO 清单"))
        // FTS4 never allows `"token"*` quoted prefix wildcards or standalone underscores
        assertFalse(ChineseTokenizer.buildFtsQuery("Kotlin").contains("\"*"))
        assertEquals("", ChineseTokenizer.buildFtsQuery("___ --- !@#"))
        assertEquals("foo* AND bar*", ChineseTokenizer.buildFtsQuery("foo_bar"))
        assertEquals("\"and\" AND \"or\" AND \"not\" AND \"near\"", ChineseTokenizer.buildFtsQuery("AND OR NOT NEAR"))
    }

    // ---------------------------------------------------------------------------------------------
    // RichDocConverter: encode / decode / markdown / plain text
    // ---------------------------------------------------------------------------------------------

    private fun sampleDocument(): RichDocument = RichDocument(
        version = 1,
        blocks = listOf(
            RichBlock.Heading(id = "b1", level = 1, text = "标题"),
            RichBlock.Paragraph(id = "b2", text = "正文段落"),
            RichBlock.Quote(id = "b3", text = "引用内容"),
            RichBlock.BulletItem(id = "b4", text = "项目符号"),
            RichBlock.OrderedItem(id = "b5", index = 3, text = "有序条目"),
            RichBlock.ChecklistItem(id = "b6", text = "已完成", checked = true),
            RichBlock.ChecklistItem(id = "b7", text = "待完成", checked = false),
            RichBlock.Divider(id = "b8"),
            RichBlock.ImageBlock(id = "b9", assetId = "img1", localPath = "/media/photo.png", caption = "照片"),
            RichBlock.AudioBlock(id = "b10", assetId = "aud1", localPath = "/media/voice.m4a", title = "录音", durationMs = 12_000L),
            RichBlock.SketchBlock(id = "b11", assetId = "sk1", previewPath = "/media/sketch.png", vectorJsonPath = "/media/sketch.json"),
            RichBlock.LinkCardBlock(id = "b12", url = "https://example.com", title = "示例"),
            RichBlock.FileAttachmentBlock(
                id = "b13",
                assetId = "file1",
                localPath = "/media/report.pdf",
                fileName = "report.pdf",
                mimeType = "application/pdf",
                sizeBytes = 1024L
            ),
            RichBlock.TableBlock(
                id = "b14",
                headers = listOf("名称", "数量"),
                rows = listOf(listOf("苹果", "3"), listOf("香蕉", "5"))
            )
        )
    )

    @Test
    fun richDoc_encodeDecode_roundTripPreservesAllBlockTypes() {
        val document = sampleDocument()
        val encoded = RichDocConverter.encode(document)

        assertTrue("JSON should use the 'kind' discriminator", encoded.contains("\"kind\":\"paragraph\""))
        assertTrue(encoded.contains("\"kind\":\"checklist_item\""))
        assertTrue(encoded.contains("\"kind\":\"table\""))

        val decoded = RichDocConverter.decode(encoded)
        assertEquals(document, decoded)
        assertEquals(14, decoded.blocks.size)
    }

    @Test
    fun richDoc_decode_blankOrRawMarkdown_fallsBackGracefully() {
        val blank = RichDocConverter.decode("")
        assertEquals(1, blank.blocks.size)
        assertTrue(blank.blocks.first() is RichBlock.Paragraph)

        val fromMarkdown = RichDocConverter.decode("# 标题\n\n- [x] 完成")
        assertEquals(2, fromMarkdown.blocks.size)
        val heading = fromMarkdown.blocks[0] as RichBlock.Heading
        assertEquals(1, heading.level)
        assertEquals("标题", heading.text)
        val checklist = fromMarkdown.blocks[1] as RichBlock.ChecklistItem
        assertTrue(checklist.checked)
        assertEquals("完成", checklist.text)
    }

    @Test
    fun richDoc_toMarkdown_rendersAllBlockTypesAndTitle() {
        val document = RichDocument(
            blocks = listOf(
                RichBlock.Heading(id = "h2", level = 2, text = "小节"),
                RichBlock.Paragraph(id = "p1", text = "普通段落"),
                RichBlock.Quote(id = "q1", text = "第一行\n第二行"),
                RichBlock.BulletItem(id = "li1", text = "要点"),
                RichBlock.OrderedItem(id = "oi1", index = 2, text = "第二条"),
                RichBlock.ChecklistItem(id = "c1", text = "完成项", checked = true),
                RichBlock.ChecklistItem(id = "c2", text = "未完成项", checked = false),
                RichBlock.Divider(id = "d1")
            )
        )

        val markdown = RichDocConverter.toMarkdown("我的笔记", document)

        assertTrue(markdown.startsWith("# 我的笔记\n\n"))
        assertTrue(markdown.contains("## 小节\n\n"))
        assertTrue(markdown.contains("普通段落\n\n"))
        assertTrue(markdown.contains("> 第一行\n> 第二行\n\n"))
        assertTrue(markdown.contains("- 要点\n"))
        assertTrue(markdown.contains("2. 第二条\n"))
        assertTrue(markdown.contains("- [x] 完成项\n"))
        assertTrue(markdown.contains("- [ ] 未完成项\n"))
        assertTrue(markdown.contains("---\n"))
    }

    @Test
    fun richDoc_toMarkdown_rendersTableMediaAndLinkBlocks() {
        val document = RichDocument(
            blocks = listOf(
                RichBlock.TableBlock(
                    id = "t1",
                    headers = listOf("A", "B"),
                    rows = listOf(listOf("1", "2"), listOf("3", "4"))
                ),
                RichBlock.ImageBlock(id = "i1", assetId = "a1", localPath = "/storage/emulated/0/Pictures/cat.jpg", caption = "猫"),
                RichBlock.AudioBlock(id = "a1", assetId = "a2", localPath = "/media/voice.m4a", title = "语音备忘"),
                RichBlock.SketchBlock(id = "s1", assetId = "a3", previewPath = "/media/sketch.png", vectorJsonPath = "/media/sketch.json"),
                RichBlock.LinkCardBlock(id = "l1", url = "https://creamini.example", title = "奶油笔记"),
                RichBlock.FileAttachmentBlock(
                    id = "f1",
                    assetId = "a4",
                    localPath = "/media/doc.pdf",
                    fileName = "doc.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 42L
                )
            )
        )

        val markdown = RichDocConverter.toMarkdown("", document, relativeMediaDir = "media")

        assertTrue(markdown.contains("| A | B |\n| --- | --- |\n| 1 | 2 |\n| 3 | 4 |\n"))
        assertTrue(markdown.contains("![猫](media/cat.jpg)\n\n"))
        assertTrue(markdown.contains("[语音备忘](media/voice.m4a)\n\n"))
        assertTrue(markdown.contains("![Sketch](media/sketch.png)\n\n"))
        assertTrue(markdown.contains("[奶油笔记](https://creamini.example)\n\n"))
        assertTrue(markdown.endsWith("[Attachment: doc.pdf](media/doc.pdf)\n"))
    }

    @Test
    fun richDoc_toMarkdown_appliesInlineSpanStyles() {
        fun renderParagraph(text: String, vararg spans: TextSpanStyle): String =
            RichDocConverter.toMarkdown("", RichDocument(blocks = listOf(RichBlock.Paragraph(text = text, spans = spans.toList()))))

        assertEquals("**Hello** World\n", renderParagraph("Hello World", TextSpanStyle(0, 5, bold = true)))
        assertEquals("*Hello* World\n", renderParagraph("Hello World", TextSpanStyle(0, 5, italic = true)))
        assertEquals("~~Hello~~ World\n", renderParagraph("Hello World", TextSpanStyle(0, 5, strikethrough = true)))
        assertEquals("<u>Hello</u> World\n", renderParagraph("Hello World", TextSpanStyle(0, 5, underline = true)))
        assertEquals(
            "<mark>Hello</mark> World\n",
            renderParagraph("Hello World", TextSpanStyle(0, 5, highlightColorKey = "yellow"))
        )
        assertEquals("***Hello*** World\n", renderParagraph("Hello World", TextSpanStyle(0, 5, bold = true, italic = true)))
        assertEquals(
            "<mark><u>~~***Hi***~~</u></mark> there\n",
            renderParagraph(
                "Hi there",
                TextSpanStyle(
                    start = 0,
                    end = 2,
                    bold = true,
                    italic = true,
                    underline = true,
                    strikethrough = true,
                    highlightColorKey = "amber"
                )
            )
        )
        assertEquals(
            "**Hello** *World*\n",
            renderParagraph(
                "Hello World",
                TextSpanStyle(0, 5, bold = true),
                TextSpanStyle(6, 11, italic = true)
            )
        )
        // Out-of-range spans are ignored instead of throwing.
        assertEquals("Hello\n", renderParagraph("Hello", TextSpanStyle(0, 99, bold = true)))
    }

    @Test
    fun richDoc_fromMarkdown_parsesHeadingsListsChecklistsQuotesDividerAndTable() {
        val markdown = """
            # Title

            ## Section

            Paragraph line

            > Quote line

            - Bullet one
            * Bullet two
            1. First
            2. Second
            - [x] Done task
            - [ ] Open task

            ---

            | Name | Age |
            | --- | --- |
            | Alice | 30 |
            | Bob | 25 |
        """.trimIndent()

        val document = RichDocConverter.fromMarkdown(markdown)
        val blocks = document.blocks
        assertEquals(12, blocks.size)

        assertEquals(RichBlock.Heading::class.java, blocks[0]::class.java)
        assertEquals(RichBlock.Heading(id = "", level = 1, text = "Title"), (blocks[0] as RichBlock.Heading).copy(id = ""))
        assertEquals(RichBlock.Heading(id = "", level = 2, text = "Section"), (blocks[1] as RichBlock.Heading).copy(id = ""))
        assertEquals(RichBlock.Paragraph(id = "", text = "Paragraph line"), (blocks[2] as RichBlock.Paragraph).copy(id = ""))
        assertEquals(RichBlock.Quote(id = "", text = "Quote line"), (blocks[3] as RichBlock.Quote).copy(id = ""))
        assertEquals(RichBlock.BulletItem(id = "", text = "Bullet one"), (blocks[4] as RichBlock.BulletItem).copy(id = ""))
        assertEquals(RichBlock.BulletItem(id = "", text = "Bullet two"), (blocks[5] as RichBlock.BulletItem).copy(id = ""))
        assertEquals(RichBlock.OrderedItem(id = "", index = 1, text = "First"), (blocks[6] as RichBlock.OrderedItem).copy(id = ""))
        assertEquals(RichBlock.OrderedItem(id = "", index = 2, text = "Second"), (blocks[7] as RichBlock.OrderedItem).copy(id = ""))

        val done = blocks[8] as RichBlock.ChecklistItem
        assertTrue(done.checked)
        assertEquals("Done task", done.text)
        val open = blocks[9] as RichBlock.ChecklistItem
        assertFalse(open.checked)
        assertEquals("Open task", open.text)

        assertTrue(blocks[10] is RichBlock.Divider)

        val table = blocks[11] as RichBlock.TableBlock
        assertEquals(listOf("Name", "Age"), table.headers)
        assertEquals(listOf(listOf("Alice", "30"), listOf("Bob", "25")), table.rows)
    }

    @Test
    fun richDoc_markdownRoundTrip_forStructuredBlocks() {
        val original = RichDocument(
            blocks = listOf(
                RichBlock.Heading(id = "h1", level = 2, text = "标题"),
                RichBlock.Paragraph(id = "p1", text = "段落文字"),
                RichBlock.BulletItem(id = "b1", text = "要点"),
                RichBlock.OrderedItem(id = "o1", index = 4, text = "步骤"),
                RichBlock.ChecklistItem(id = "c1", text = "任务", checked = true),
                RichBlock.ChecklistItem(id = "c2", text = "另一任务", checked = false),
                RichBlock.Divider(id = "d1"),
                RichBlock.TableBlock(id = "t1", headers = listOf("列1", "列2"), rows = listOf(listOf("a", "b")))
            )
        )

        val reparsed = RichDocConverter.fromMarkdown(RichDocConverter.toMarkdown("", original))
        assertEquals(8, reparsed.blocks.size)
        assertEquals("标题", (reparsed.blocks[0] as RichBlock.Heading).text)
        assertEquals(2, (reparsed.blocks[0] as RichBlock.Heading).level)
        assertEquals("段落文字", (reparsed.blocks[1] as RichBlock.Paragraph).text)
        assertEquals("要点", (reparsed.blocks[2] as RichBlock.BulletItem).text)
        assertEquals(4, (reparsed.blocks[3] as RichBlock.OrderedItem).index)
        assertTrue((reparsed.blocks[4] as RichBlock.ChecklistItem).checked)
        assertFalse((reparsed.blocks[5] as RichBlock.ChecklistItem).checked)
        assertTrue(reparsed.blocks[6] is RichBlock.Divider)
        val table = reparsed.blocks[7] as RichBlock.TableBlock
        assertEquals(listOf("列1", "列2"), table.headers)
        assertEquals(listOf(listOf("a", "b")), table.rows)
    }

    @Test
    fun richDoc_fromMarkdown_emptyInput_returnsSingleEmptyParagraph() {
        val document = RichDocConverter.fromMarkdown("   \n\n  ")
        assertEquals(1, document.blocks.size)
        assertTrue(document.blocks.first() is RichBlock.Paragraph)
    }

    @Test
    fun richDoc_toPlainText_formatsEveryBlockKind() {
        val document = RichDocument(
            blocks = listOf(
                RichBlock.Heading(id = "h", level = 1, text = "Title"),
                RichBlock.Paragraph(id = "p", text = "Para"),
                RichBlock.Paragraph(id = "p-blank", text = "   "),
                RichBlock.Quote(id = "q", text = "Q"),
                RichBlock.BulletItem(id = "b", text = "B"),
                RichBlock.OrderedItem(id = "o", index = 3, text = "O"),
                RichBlock.ChecklistItem(id = "c1", text = "C1", checked = true),
                RichBlock.ChecklistItem(id = "c2", text = "C2", checked = false),
                RichBlock.ChecklistItem(id = "c3", text = "", checked = true),
                RichBlock.Divider(id = "d"),
                RichBlock.ImageBlock(id = "i", assetId = "a1", localPath = "/x.png", caption = "Cap"),
                RichBlock.ImageBlock(id = "i2", assetId = "a2", localPath = "/y.png", caption = " "),
                RichBlock.AudioBlock(id = "au1", assetId = "a3", localPath = "/a.m4a", title = "Rec"),
                RichBlock.AudioBlock(id = "au2", assetId = "a4", localPath = "/b.m4a", title = ""),
                RichBlock.SketchBlock(id = "s", assetId = "a5", previewPath = "/s.png", vectorJsonPath = "/s.json"),
                RichBlock.LinkCardBlock(id = "l1", url = "https://example.com", title = "Example"),
                RichBlock.LinkCardBlock(id = "l2", url = "https://no-title.example", title = null),
                RichBlock.FileAttachmentBlock(
                    id = "f",
                    assetId = "a6",
                    localPath = "/report.pdf",
                    fileName = "report.pdf",
                    mimeType = "application/pdf",
                    sizeBytes = 1L
                ),
                RichBlock.TableBlock(id = "t", headers = listOf("H1", "H2"), rows = listOf(listOf("a", "b")))
            )
        )

        val expected = listOf(
            "Title",
            "Para",
            "Q",
            "• B",
            "3. O",
            "☑ C1",
            "☐ C2",
            "[Image] Cap",
            "[Audio] Rec",
            "[Audio] Voice memo",
            "[Sketch]",
            "Example",
            "https://no-title.example",
            "[File] report.pdf",
            "H1 | H2",
            "a | b"
        ).joinToString("\n")

        assertEquals(expected, RichDocConverter.toPlainText(document))
    }

    @Test
    fun richDoc_extractPlainText_dispatchesByNoteType() {
        val richDoc = RichDocument(
            blocks = listOf(
                RichBlock.Heading(id = "h", level = 1, text = "标题"),
                RichBlock.BulletItem(id = "b", text = "要点")
            )
        )
        val richRaw = RichDocConverter.encode(richDoc)
        assertEquals("标题\n• 要点", RichDocConverter.extractPlainText(NoteType.MEMO_RICH, richRaw))

        val markdown = "# 标题\n\n**加粗** 文本"
        assertEquals("标题 加粗 文本", RichDocConverter.extractPlainText(NoteType.MEMO_MD, markdown))
        assertEquals("标题 加粗 文本", RichDocConverter.extractPlainText(NoteType.AI_CHAT, markdown))
    }

    @Test
    fun richDoc_stripMarkdownForPreview_removesSyntaxAndThinkBlocks() {
        assertEquals("Hello World", RichDocConverter.stripMarkdownForPreview("# Hello **World**"))
        assertEquals("Answer", RichDocConverter.stripMarkdownForPreview("<think>internal reasoning</think>\nAnswer"))
        assertTrue(RichDocConverter.stripMarkdownForPreview("before\n```kotlin\nval x = 1\n```\nafter").contains("[Code]"))
    }

    @Test
    fun richDoc_sha256_matchesKnownVectorAndIsStable() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            RichDocConverter.sha256("abc")
        )
        assertEquals(RichDocConverter.sha256("奶油笔记"), RichDocConverter.sha256("奶油笔记"))
        assertFalse(RichDocConverter.sha256("a") == RichDocConverter.sha256("b"))
    }

    @Test
    fun richDoc_builtInTemplates_areValidSerializedDocuments() {
        val templates = RichDocConverter.builtInTemplates()
        assertEquals(4, templates.size)
        for (template in templates) {
            assertTrue(template.isBuiltIn)
            val document = RichDocConverter.decode(template.contentRaw)
            assertTrue(document.blocks.isNotEmpty())
            assertEquals(template.contentRaw, RichDocConverter.encode(document))
        }
    }

    // ---------------------------------------------------------------------------------------------
    // MarkdownImportUtils
    // ---------------------------------------------------------------------------------------------

    @Test
    fun markdownImport_decodesPlainUtf8() {
        val text = "中文 Markdown 内容 — emoji 🚀"
        assertEquals(text, MarkdownImportUtils.decodeTextBytes(text.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun markdownImport_stripsUtf8Bom() {
        val body = "# 标题\n正文".toByteArray(Charsets.UTF_8)
        val withBom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + body
        assertEquals("# 标题\n正文", MarkdownImportUtils.decodeTextBytes(withBom))
    }

    @Test
    fun markdownImport_decodesGb18030ChineseBytes() {
        val text = "中文标题测试：来自旧版 Windows 的导出"
        val gbBytes = text.toByteArray(Charset.forName("GB18030"))
        // Sanity check: the GB18030 bytes are not valid UTF-8, forcing the fallback path.
        assertFalse(runCatching { Charsets.UTF_8.newDecoder().decode(java.nio.ByteBuffer.wrap(gbBytes)) }.isSuccess)
        assertEquals(text, MarkdownImportUtils.decodeTextBytes(gbBytes))
    }

    @Test
    fun markdownImport_decodesUtf16BomVariants() {
        val text = "UTF-16 内容"
        val le = byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        val be = byteArrayOf(0xFE.toByte(), 0xFF.toByte()) + text.toByteArray(Charsets.UTF_16BE)
        assertEquals(text, MarkdownImportUtils.decodeTextBytes(le))
        assertEquals(text, MarkdownImportUtils.decodeTextBytes(be))
    }

    @Test
    fun markdownImport_emptyBytes_returnsEmptyString() {
        assertEquals("", MarkdownImportUtils.decodeTextBytes(ByteArray(0)))
    }

    @Test
    fun markdownImport_extractTitle_prefersH1ThenFileNameThenFirstLine() {
        assertEquals("我的标题", MarkdownImportUtils.extractTitle("# 我的标题\n\n正文内容", "fallback.md"))
        assertEquals("会议纪要：周会", MarkdownImportUtils.extractTitle("#   会议纪要：周会  \n内容", null))
        // No H1 -> fall back to the file name without directory / extension.
        assertEquals("meeting", MarkdownImportUtils.extractTitle("## 副标题\n正文", "folder/notes/meeting.md"))
        assertEquals("notes", MarkdownImportUtils.extractTitle("正文", "C:\\docs\\notes.markdown"))
        // No H1 and no file name -> first non-empty stripped line.
        assertEquals("Sub heading", MarkdownImportUtils.extractTitle("## Sub heading\nbody", null))
        assertEquals("Hello World", MarkdownImportUtils.extractTitle("\n\nHello World\nsecond line", null))
        // Nothing usable at all -> placeholder.
        assertEquals("AI Chat", MarkdownImportUtils.extractTitle("", null))
        assertEquals("AI Chat", MarkdownImportUtils.extractTitle("   \n  ", null))
        // H1 titles are capped at 120 characters.
        val longTitle = "长".repeat(150)
        assertEquals(longTitle.take(120), MarkdownImportUtils.extractTitle("# $longTitle", null))
    }

    @Test
    fun markdownImport_detectAiModel_recognizesAllSupportedProviders() {
        assertEquals("Gemini", MarkdownImportUtils.detectAiModel("This answer was generated by Gemini."))
        assertEquals("Gemini", MarkdownImportUtils.detectAiModel("Exported from Google AI Studio"))
        assertEquals("DeepSeek", MarkdownImportUtils.detectAiModel("DeepSeek-R1 answer"))
        assertEquals("DeepSeek", MarkdownImportUtils.detectAiModel("<think>reasoning...</think>\nfinal answer"))
        assertEquals("Claude", MarkdownImportUtils.detectAiModel("Claude 3.7 Sonnet reply"))
        assertEquals("Claude", MarkdownImportUtils.detectAiModel("Anthropic assistant transcript"))
        assertEquals("ChatGPT", MarkdownImportUtils.detectAiModel("ChatGPT conversation export"))
        assertEquals("ChatGPT", MarkdownImportUtils.detectAiModel("OpenAI GPT-4o response"))
        assertEquals("ChatGPT", MarkdownImportUtils.detectAiModel("model: gpt-5"))
        assertEquals("Kimi", MarkdownImportUtils.detectAiModel("Kimi K2 chat log"))
        assertEquals("Kimi", MarkdownImportUtils.detectAiModel("powered by Moonshot"))
        assertEquals("Grok", MarkdownImportUtils.detectAiModel("Grok 4 answer"))
        assertEquals("Grok", MarkdownImportUtils.detectAiModel("xAI assistant"))
        assertEquals("Other", MarkdownImportUtils.detectAiModel("just a plain note"))
    }

    @Test
    fun markdownImport_detectAiModel_usesFileNameAndIsCaseInsensitive() {
        assertEquals("Kimi", MarkdownImportUtils.detectAiModel("hello", "kimi_chat_export.md"))
        assertEquals("Gemini", MarkdownImportUtils.detectAiModel("GEMINI PRO OUTPUT"))
        assertEquals("Claude", MarkdownImportUtils.detectAiModel("CLAUDE transcript", "chat.txt"))
        // DeepSeek detection wins over Gemini when both appear in the probe window.
        assertEquals("DeepSeek", MarkdownImportUtils.detectAiModel("Gemini vs DeepSeek comparison"))
    }

    // ---------------------------------------------------------------------------------------------
    // SyncCrypto
    // ---------------------------------------------------------------------------------------------

    @Test
    fun syncCrypto_roundTrip_restoresPlainBytesAndWritesHeader() {
        val plain = "奶油笔记 E2E payload — hello 世界 🔐".toByteArray(Charsets.UTF_8)
        val passphrase = "correct-horse-battery-staple"

        val encrypted = SyncCrypto.encrypt(plain, passphrase)
        assertEquals("CRMN", String(encrypted, 0, 4, Charsets.US_ASCII))
        assertEquals(1.toByte(), encrypted[4])
        assertFalse(encrypted.contentEquals(plain))
        // 4 magic + 1 version + 16 salt + 12 IV + ciphertext + 16 tag
        assertEquals(4 + 1 + 16 + 12 + plain.size + 16, encrypted.size)

        val decrypted = SyncCrypto.decrypt(encrypted, passphrase)
        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun syncCrypto_randomSaltAndIv_makeCiphertextsUnique() {
        val plain = "same input".toByteArray(Charsets.UTF_8)
        val first = SyncCrypto.encrypt(plain, "passphrase")
        val second = SyncCrypto.encrypt(plain, "passphrase")
        assertFalse(first.contentEquals(second))
        assertArrayEquals(plain, SyncCrypto.decrypt(first, "passphrase"))
        assertArrayEquals(plain, SyncCrypto.decrypt(second, "passphrase"))
    }

    @Test
    fun syncCrypto_wrongPassphrase_failsAuthentication() {
        val encrypted = SyncCrypto.encrypt("secret message".toByteArray(Charsets.UTF_8), "right-pass")
        assertThrows(GeneralSecurityException::class.java) {
            SyncCrypto.decrypt(encrypted, "wrong-pass")
        }
        assertThrows(GeneralSecurityException::class.java) {
            SyncCrypto.decrypt(encrypted, "right-pass-extra")
        }
    }

    @Test
    fun syncCrypto_tamperedCiphertextOrTag_failsAuthentication() {
        val encrypted = SyncCrypto.encrypt("tamper proof".toByteArray(Charsets.UTF_8), "passphrase")

        val tamperedLastByte = encrypted.copyOf()
        tamperedLastByte[tamperedLastByte.lastIndex] = (tamperedLastByte.last().toInt() xor 0x01).toByte()
        assertThrows(GeneralSecurityException::class.java) {
            SyncCrypto.decrypt(tamperedLastByte, "passphrase")
        }

        val tamperedIv = encrypted.copyOf()
        val ivIndex = 4 + 1 + 16 // first IV byte
        tamperedIv[ivIndex] = (tamperedIv[ivIndex].toInt() xor 0x80).toByte()
        assertThrows(GeneralSecurityException::class.java) {
            SyncCrypto.decrypt(tamperedIv, "passphrase")
        }

        val tamperedSalt = encrypted.copyOf()
        tamperedSalt[5] = (tamperedSalt[5].toInt() xor 0x01).toByte()
        assertThrows(GeneralSecurityException::class.java) {
            SyncCrypto.decrypt(tamperedSalt, "passphrase")
        }
    }

    @Test
    fun syncCrypto_invalidHeaderAndEmptyPassphrase_areRejected() {
        val encrypted = SyncCrypto.encrypt("payload".toByteArray(Charsets.UTF_8), "passphrase")
        val badMagic = encrypted.copyOf().also { it[0] = 'X'.code.toByte() }
        assertThrows(IllegalArgumentException::class.java) { SyncCrypto.decrypt(badMagic, "passphrase") }

        val badVersion = encrypted.copyOf().also { it[4] = 9.toByte() }
        assertThrows(IllegalArgumentException::class.java) { SyncCrypto.decrypt(badVersion, "passphrase") }

        assertThrows(IllegalArgumentException::class.java) { SyncCrypto.decrypt(byteArrayOf(1, 2, 3), "passphrase") }
        assertThrows(IllegalArgumentException::class.java) {
            SyncCrypto.encrypt("payload".toByteArray(Charsets.UTF_8), "")
        }
    }

    // ---------------------------------------------------------------------------------------------
    // ThreeWayMergeLogic
    // ---------------------------------------------------------------------------------------------

    @Test
    fun threeWayMerge_identicalOrMissingHashes_yieldNoopOrOneSidedSync() {
        assertEquals(MergeDecision.NOOP, ThreeWayMergeLogic.decide(null, null, null))
        assertEquals(MergeDecision.NOOP, ThreeWayMergeLogic.decide("base", null, null))
        assertEquals(MergeDecision.NOOP, ThreeWayMergeLogic.decide("base", "hash", "hash"))
        assertEquals(MergeDecision.NOOP, ThreeWayMergeLogic.decide(null, "hash", "hash"))

        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide(null, null, "remote"))
        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide("base", null, "remote"))
        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide("base", "base", "remote"))

        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide(null, "local", null))
        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide("base", "local", null))
        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide("base", "local", "base"))
    }

    @Test
    fun threeWayMerge_bothSidesChanged_detectsConflicts() {
        // Both exist and differ, base matches neither -> keep both copies.
        assertEquals(MergeDecision.CONFLICT_KEEP_BOTH, ThreeWayMergeLogic.decide("base", "local", "remote"))
        assertEquals(MergeDecision.CONFLICT_KEEP_BOTH, ThreeWayMergeLogic.decide(null, "local", "remote"))
        assertEquals(MergeDecision.CONFLICT_KEEP_BOTH, ThreeWayMergeLogic.decide("base-1", "local", "remote-v2"))
    }

    @Test
    fun threeWayMerge_localDeletedRemotePresent_alwaysPullsRemote() {
        // Local deleted (null) + remote present -> restore remote, regardless of base.
        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide("base", null, "base"))
        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide("base", null, "remote-new"))
        assertEquals(MergeDecision.PULL_REMOTE, ThreeWayMergeLogic.decide(null, null, "remote"))
    }

    @Test
    fun threeWayMerge_remoteDeletedLocalPresent_alwaysPushesLocal() {
        // Remote deleted (null) + local present -> push local, regardless of base.
        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide("base", "base", null))
        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide("base", "local-new", null))
        assertEquals(MergeDecision.PUSH_LOCAL, ThreeWayMergeLogic.decide(null, "local", null))
    }

    // ---------------------------------------------------------------------------------------------
    // WebDavClient with MockWebServer
    // ---------------------------------------------------------------------------------------------

    private lateinit var server: MockWebServer
    private lateinit var webDavClient: WebDavClient
    private lateinit var webDavConfig: WebDavConfig

    @Before
    fun setUpWebDav() {
        server = MockWebServer()
        server.start()
        webDavClient = WebDavClient()
        webDavConfig = WebDavConfig(
            baseUrl = server.url("/").toString().trimEnd('/'),
            username = "alice",
            password = "secret",
            remoteDir = "/Creamini"
        )
    }

    @After
    fun tearDownWebDav() {
        server.shutdown()
    }

    @Test
    fun webDav_ensureDirectory_sendsMkcolForRootAndEachSegment() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201))
        server.enqueue(MockResponse().setResponseCode(201))
        server.enqueue(MockResponse().setResponseCode(201))

        webDavClient.ensureDirectory(webDavConfig, "notes/sub")

        val expectedAuth = Credentials.basic("alice", "secret", Charsets.UTF_8)
        val rootRequest = server.takeRequest()
        assertEquals("MKCOL", rootRequest.method)
        assertEquals("/Creamini/", rootRequest.path)
        assertEquals(expectedAuth, rootRequest.getHeader("Authorization"))

        val notesRequest = server.takeRequest()
        assertEquals("MKCOL", notesRequest.method)
        assertEquals("/Creamini/notes/", notesRequest.path)

        val subRequest = server.takeRequest()
        assertEquals("MKCOL", subRequest.method)
        assertEquals("/Creamini/notes/sub/", subRequest.path)
        assertEquals(3, server.requestCount)
    }

    @Test
    fun webDav_ensureDirectory_treats405AsAlreadyExists() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(405))
        server.enqueue(MockResponse().setResponseCode(301))

        webDavClient.ensureDirectory(webDavConfig, "notes")

        assertEquals(2, server.requestCount)
    }

    @Test
    fun webDav_putBytes_sendsPutWithBodyContentTypeAndAuthorization() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(201))
        val payload = "hello 世界".toByteArray(Charsets.UTF_8)

        webDavClient.putBytes(webDavConfig, "notes/a.md", payload, "text/markdown; charset=utf-8")

        val request = server.takeRequest()
        assertEquals("PUT", request.method)
        assertEquals("/Creamini/notes/a.md", request.path)
        assertEquals("hello 世界", request.body.readString(Charsets.UTF_8))
        assertTrue(request.getHeader("Content-Type")!!.startsWith("text/markdown"))
        assertEquals(Credentials.basic("alice", "secret", Charsets.UTF_8), request.getHeader("Authorization"))
    }

    @Test
    fun webDav_getBytes_returnsBodyOn200AndNullOn404() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(200).setBody("远端内容 body"))

        val bytes = webDavClient.getBytes(webDavConfig, "notes/a.md")
        assertNotNull(bytes)
        assertArrayEquals("远端内容 body".toByteArray(Charsets.UTF_8), bytes)

        val request = server.takeRequest()
        assertEquals("GET", request.method)
        assertEquals("/Creamini/notes/a.md", request.path)
        assertEquals(Credentials.basic("alice", "secret", Charsets.UTF_8), request.getHeader("Authorization"))

        server.enqueue(MockResponse().setResponseCode(404))
        assertNull(webDavClient.getBytes(webDavConfig, "notes/missing.md"))
    }

    @Test
    fun webDav_retriesWithExponentialBackoffAfterHttp429() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(429).setBody("Too Many Requests"))
        server.enqueue(MockResponse().setResponseCode(200).setBody("recovered"))

        val startedAtNanos = System.nanoTime()
        val result = webDavClient.getBytes(webDavConfig, "notes/a.md")
        val elapsedMillis = (System.nanoTime() - startedAtNanos) / 1_000_000L

        assertNotNull(result)
        assertEquals("recovered", result!!.toString(Charsets.UTF_8))
        assertEquals(2, server.requestCount)
        assertEquals("GET", server.takeRequest().method)
        assertEquals("GET", server.takeRequest().method)
        // First backoff delay is 800 ms; allow a generous lower bound to avoid flakiness.
        assertTrue("expected backoff before retry but took ${elapsedMillis}ms", elapsedMillis >= 500L)
    }

    @Test
    fun webDav_givesUpAfterRepeated429Responses() {
        repeat(6) { server.enqueue(MockResponse().setResponseCode(429)) }
        assertThrows(Exception::class.java) {
            runBlocking { webDavClient.getBytes(webDavConfig, "notes/a.md") }
        }
        // 1 initial attempt + 4 retries (attempt < 4) = 5 requests.
        assertEquals(5, server.requestCount)
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.1: v0.1.0 -> v0.1.1 lossless preferences upgrade compatibility
    // ---------------------------------------------------------------------------------------------

    /** Exact production JSON configuration (mirrors DataModule.provideJson()). */
    private val prefsJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        isLenient = true
        coerceInputValues = true
    }

    /**
     * Realistic persisted AppPreferences payload written by v0.1.0: it contains every v0.1.0 field
     * (with non-default values) and none of the keys introduced in v0.1.1.
     */
    private val legacyV010PreferencesJson = """
        {
          "themeMode": "DARK",
          "dayThemePreference": "LIGHT",
          "fontPreset": "BUNDLED_LITERARY",
          "selectedCustomFontId": "font-42",
          "customFonts": [
            {
              "id": "font-42",
              "displayName": "My Literary Serif",
              "filePath": "/data/user/0/com.creamini.app/files/fonts/my_serif.ttf"
            }
          ],
          "bodyFontSizeSp": 18.5,
          "lineHeightMultiplier": 1.75,
          "launchTab": "CALENDAR",
          "lastUsedTab": "TODO",
          "noteLayoutMode": "SINGLE_LIST",
          "noteSortOrder": "TITLE_ASC",
          "openMemoInReadMode": false,
          "autoSinkCheckedMemoTodos": true,
          "compressInsertedImages": true,
          "fetchLinkPreviewsOnline": false,
          "weekStartsOnMonday": false,
          "use24HourClock": false,
          "calendarShowNotesOverlay": true,
          "appLockEnabled": true,
          "biometricEnabled": false,
          "lockTimeout": "FIVE_MINUTES",
          "language": "EN",
          "webDavEnabled": true,
          "webDavUrl": "https://dav.jianguoyun.com/dav/",
          "webDavUsername": "creamini@example.com",
          "webDavRemoteDir": "/Notes/Creamini",
          "webDavSyncMode": "E2E_ENCRYPTED",
          "webDavWifiOnly": false,
          "webDavIntervalMinutes": 180,
          "lastSyncTimestamp": 1767225600000,
          "autoBackupEnabled": true,
          "autoBackupTreeUri": "content://com.android.externalstorage.documents/tree/primary%3ACreaminiBackup",
          "autoBackupKeepCount": 12,
          "customHolidayJson": "{\"2028-01-01\":{\"badge\":\"HOLIDAY\",\"name\":\"元旦\"}}"
        }
    """.trimIndent()

    @Test
    fun legacyV010PreferencesJson_decodesLosslesslyWithExactV011Defaults() {
        val v011Keys = listOf(
            "highlightColorKey",
            "applyHighlightAsAppAccent",
            "markdownSettings",
            "calendarShowTimedTodosOnTimeline",
            "customAiModels",
            "blurInRecents",
            "hasCompletedOnboarding",
            "batteryOptimizationManuallyConfirmed",
            "lastSeenVersionCode",
            "easterEggTapCount",
            "prefsSchemaVersion"
        )
        for (key in v011Keys) {
            assertFalse(
                "legacy v0.1.0 fixture must not contain v0.1.1 key $key",
                legacyV010PreferencesJson.contains("\"$key\"")
            )
        }

        val prefs = prefsJson.decodeFromString<AppPreferences>(legacyV010PreferencesJson)

        // --- Every persisted v0.1.0 field survives unchanged ---
        assertEquals(ThemeMode.DARK, prefs.themeMode)
        assertEquals(DayThemePreference.LIGHT, prefs.dayThemePreference)
        assertEquals(FontPreset.BUNDLED_LITERARY, prefs.fontPreset)
        assertEquals("font-42", prefs.selectedCustomFontId)
        assertEquals(
            listOf(
                CustomFontInfo(
                    id = "font-42",
                    displayName = "My Literary Serif",
                    filePath = "/data/user/0/com.creamini.app/files/fonts/my_serif.ttf"
                )
            ),
            prefs.customFonts
        )
        assertEquals(18.5f, prefs.bodyFontSizeSp)
        assertEquals(1.75f, prefs.lineHeightMultiplier)
        assertEquals(LaunchTab.CALENDAR, prefs.launchTab)
        assertEquals(LaunchTab.TODO, prefs.lastUsedTab)
        assertEquals(NoteLayoutMode.SINGLE_LIST, prefs.noteLayoutMode)
        assertEquals(NoteSortOrder.TITLE_ASC, prefs.noteSortOrder)
        assertFalse(prefs.openMemoInReadMode)
        assertTrue(prefs.autoSinkCheckedMemoTodos)
        // v0.1.0 persisted compressInsertedImages=true: decoding must not rewrite the stored value.
        assertTrue(prefs.compressInsertedImages)
        assertFalse(prefs.fetchLinkPreviewsOnline)
        assertFalse(prefs.weekStartsOnMonday)
        assertFalse(prefs.use24HourClock)
        assertTrue(prefs.calendarShowNotesOverlay)
        assertTrue(prefs.appLockEnabled)
        assertFalse(prefs.biometricEnabled)
        assertEquals(LockTimeoutOption.FIVE_MINUTES, prefs.lockTimeout)
        assertEquals(AppLanguage.EN, prefs.language)
        assertTrue(prefs.webDavEnabled)
        assertEquals("https://dav.jianguoyun.com/dav/", prefs.webDavUrl)
        assertEquals("creamini@example.com", prefs.webDavUsername)
        assertEquals("/Notes/Creamini", prefs.webDavRemoteDir)
        assertEquals(SyncMode.E2E_ENCRYPTED, prefs.webDavSyncMode)
        assertFalse(prefs.webDavWifiOnly)
        assertEquals(180L, prefs.webDavIntervalMinutes)
        assertEquals(1767225600000L, prefs.lastSyncTimestamp)
        assertTrue(prefs.autoBackupEnabled)
        assertEquals(
            "content://com.android.externalstorage.documents/tree/primary%3ACreaminiBackup",
            prefs.autoBackupTreeUri
        )
        assertEquals(12, prefs.autoBackupKeepCount)
        assertEquals(
            "{\"2028-01-01\":{\"badge\":\"HOLIDAY\",\"name\":\"元旦\"}}",
            prefs.customHolidayJson
        )

        // --- Every new v0.1.1 field receives its exact default ---
        assertEquals(HighlightColorKey.YELLOW, prefs.highlightColorKey)
        assertFalse(prefs.applyHighlightAsAppAccent)
        assertEquals(MarkdownRenderSettings(), prefs.markdownSettings)
        assertTrue(prefs.markdownSettings.highlightQuotedText)
        assertFalse(prefs.markdownSettings.codeWrapLines)
        assertFalse(prefs.markdownSettings.showCodeLineNumbers)
        assertTrue(prefs.markdownSettings.enableLatex)
        assertTrue(prefs.markdownSettings.enableMermaid)
        assertTrue(prefs.markdownSettings.defaultFoldThinking)
        assertTrue(prefs.calendarShowTimedTodosOnTimeline)
        assertEquals(emptyList<String>(), prefs.customAiModels)
        assertFalse(prefs.blurInRecents)
        assertFalse(prefs.hasCompletedOnboarding)
        assertFalse(prefs.batteryOptimizationManuallyConfirmed)
        assertEquals(0, prefs.lastSeenVersionCode)
        assertEquals(0, prefs.easterEggTapCount)
        assertEquals(2, prefs.prefsSchemaVersion)
    }

    @Test
    fun legacyV010PreferencesJson_decodesIdenticallyWithProductionJsonConfig() {
        val productionJson = DataModule.provideJson()
        val viaProduction = productionJson.decodeFromString<AppPreferences>(legacyV010PreferencesJson)
        val viaTestConfig = prefsJson.decodeFromString<AppPreferences>(legacyV010PreferencesJson)
        assertEquals(viaTestConfig, viaProduction)
        assertEquals(ThemeMode.DARK, viaProduction.themeMode)
        assertEquals(AppLanguage.EN, viaProduction.language)
        assertTrue(viaProduction.compressInsertedImages)
        assertEquals(HighlightColorKey.YELLOW, viaProduction.highlightColorKey)
        assertEquals(2, viaProduction.prefsSchemaVersion)
    }

    @Test
    fun sparseV010PreferencesJson_fillsAllMissingFieldsWithV011Defaults() {
        val sparse = """{"themeMode":"DARK","language":"EN","webDavUrl":"https://custom.example/dav","compressInsertedImages":true}"""
        val decoded = prefsJson.decodeFromString<AppPreferences>(sparse)
        val expected = AppPreferences().copy(
            themeMode = ThemeMode.DARK,
            language = AppLanguage.EN,
            webDavUrl = "https://custom.example/dav",
            compressInsertedImages = true
        )
        // Data-class equality proves every field absent from the payload took its v0.1.1 default.
        assertEquals(expected, decoded)
        assertEquals(HighlightColorKey.YELLOW, decoded.highlightColorKey)
        assertEquals(MarkdownRenderSettings(), decoded.markdownSettings)
        assertEquals(emptyList<String>(), decoded.customAiModels)
        assertEquals(2, decoded.prefsSchemaVersion)
    }

    @Test
    fun appPreferences_newInstallDefaults_reflectV011Changes() {
        val defaults = AppPreferences()

        // #2: v0.1.1 flipped the default image compression preference to false.
        assertFalse(defaults.compressInsertedImages)

        val markdown = defaults.markdownSettings
        assertEquals(
            MarkdownRenderSettings(
                highlightQuotedText = true,
                codeWrapLines = false,
                showCodeLineNumbers = false,
                enableLatex = true,
                enableMermaid = true,
                defaultFoldThinking = true
            ),
            markdown
        )
        assertTrue(markdown.highlightQuotedText)
        assertFalse(markdown.codeWrapLines)
        assertFalse(markdown.showCodeLineNumbers)
        assertTrue(markdown.enableLatex)
        assertTrue(markdown.enableMermaid)
        assertTrue(markdown.defaultFoldThinking)

        assertEquals(HighlightColorKey.YELLOW, defaults.highlightColorKey)
        assertFalse(defaults.applyHighlightAsAppAccent)
        assertTrue(defaults.calendarShowTimedTodosOnTimeline)
        assertTrue(defaults.customAiModels.isEmpty())
        assertFalse(defaults.blurInRecents)
        assertFalse(defaults.hasCompletedOnboarding)
        assertFalse(defaults.batteryOptimizationManuallyConfirmed)
        assertEquals(0, defaults.lastSeenVersionCode)
        assertEquals(0, defaults.easterEggTapCount)
        assertEquals(2, defaults.prefsSchemaVersion)
    }

    @Test
    fun markdownRenderSettings_jsonRoundTripAndPartialPayloadDecode() {
        val custom = MarkdownRenderSettings(
            highlightQuotedText = false,
            codeWrapLines = true,
            showCodeLineNumbers = true,
            enableLatex = false,
            enableMermaid = false,
            defaultFoldThinking = false
        )
        val encoded = prefsJson.encodeToString(custom)
        assertEquals(custom, prefsJson.decodeFromString<MarkdownRenderSettings>(encoded))
        assertTrue(encoded.contains("\"highlightQuotedText\":false"))
        assertTrue(encoded.contains("\"codeWrapLines\":true"))
        assertTrue(encoded.contains("\"showCodeLineNumbers\":true"))
        assertTrue(encoded.contains("\"enableLatex\":false"))
        assertTrue(encoded.contains("\"enableMermaid\":false"))
        assertTrue(encoded.contains("\"defaultFoldThinking\":false"))

        // Missing keys fall back to per-field defaults; unknown keys are ignored.
        val partial = prefsJson.decodeFromString<MarkdownRenderSettings>(
            """{"codeWrapLines": true, "someFutureOption": 42}"""
        )
        assertEquals(MarkdownRenderSettings(codeWrapLines = true), partial)
        assertTrue(partial.highlightQuotedText)
        assertFalse(partial.showCodeLineNumbers)
        assertTrue(partial.enableLatex)
        assertTrue(partial.enableMermaid)
        assertTrue(partial.defaultFoldThinking)
    }

    @Test
    fun customAiModels_andMarkdownSettings_roundTripThroughAppPreferencesJson() {
        val models = listOf("Gemini", "DeepSeek", "Claude", "Kimi", "我的本地模型")
        assertEquals(models, prefsJson.decodeFromString<List<String>>(prefsJson.encodeToString(models)))

        val settings = MarkdownRenderSettings(
            highlightQuotedText = false,
            codeWrapLines = true,
            showCodeLineNumbers = true,
            enableLatex = false,
            enableMermaid = true,
            defaultFoldThinking = false
        )
        val prefs = AppPreferences(
            highlightColorKey = HighlightColorKey.PURPLE,
            applyHighlightAsAppAccent = true,
            markdownSettings = settings,
            customAiModels = models
        )
        val encoded = prefsJson.encodeToString(prefs)
        val decoded = prefsJson.decodeFromString<AppPreferences>(encoded)

        assertEquals(prefs, decoded)
        assertEquals(HighlightColorKey.PURPLE, decoded.highlightColorKey)
        assertTrue(decoded.applyHighlightAsAppAccent)
        assertEquals(settings, decoded.markdownSettings)
        assertEquals(models, decoded.customAiModels)
        // encodeDefaults=true keeps untouched fields (and the schema version) in the payload.
        assertTrue(encoded.contains("\"themeMode\":\"CREAM\""))
        assertTrue(encoded.contains("\"prefsSchemaVersion\":2"))
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.2: backward-compatible codeFontScale (missing in v0.1.1 payloads) + custom round-trip
    // ---------------------------------------------------------------------------------------------

    @Test
    fun markdownRenderSettings_v011PayloadWithoutCodeFontScale_defaultsTo1_andCustomScaleRoundTrips() {
        // A v0.1.1 MarkdownRenderSettings JSON payload has no codeFontScale key at all.
        val legacySettingsJson = """
            {
              "highlightQuotedText": true,
              "codeWrapLines": true,
              "showCodeLineNumbers": false,
              "enableLatex": true,
              "enableMermaid": false,
              "defaultFoldThinking": true
            }
        """.trimIndent()
        assertFalse(legacySettingsJson.contains("codeFontScale"))
        val decodedSettings = prefsJson.decodeFromString<MarkdownRenderSettings>(legacySettingsJson)
        assertEquals(1.0f, decodedSettings.codeFontScale, 0.0001f)
        assertTrue(decodedSettings.highlightQuotedText)
        assertTrue(decodedSettings.codeWrapLines)
        assertFalse(decodedSettings.showCodeLineNumbers)
        assertTrue(decodedSettings.enableLatex)
        assertFalse(decodedSettings.enableMermaid)
        assertTrue(decodedSettings.defaultFoldThinking)
        assertEquals(
            MarkdownRenderSettings(
                highlightQuotedText = true,
                codeWrapLines = true,
                showCodeLineNumbers = false,
                enableLatex = true,
                enableMermaid = false,
                defaultFoldThinking = true,
                codeFontScale = 1.0f
            ),
            decodedSettings
        )

        // A v0.1.1 AppPreferences payload also lacks codeFontScale inside markdownSettings.
        val legacyPrefsJson = """
            {
              "themeMode": "CREAM",
              "language": "ZH",
              "markdownSettings": {
                "highlightQuotedText": false,
                "codeWrapLines": true,
                "showCodeLineNumbers": true,
                "enableLatex": false,
                "enableMermaid": true,
                "defaultFoldThinking": false
              },
              "compressInsertedImages": false,
              "prefsSchemaVersion": 2
            }
        """.trimIndent()
        assertFalse(legacyPrefsJson.contains("codeFontScale"))
        val decodedPrefs = prefsJson.decodeFromString<AppPreferences>(legacyPrefsJson)
        assertEquals(1.0f, decodedPrefs.markdownSettings.codeFontScale, 0.0001f)
        assertFalse(decodedPrefs.markdownSettings.highlightQuotedText)
        assertTrue(decodedPrefs.markdownSettings.codeWrapLines)
        assertTrue(decodedPrefs.markdownSettings.showCodeLineNumbers)
        assertFalse(decodedPrefs.markdownSettings.enableLatex)
        assertTrue(decodedPrefs.markdownSettings.enableMermaid)
        assertFalse(decodedPrefs.markdownSettings.defaultFoldThinking)

        // A custom codeFontScale (e.g. 1.25f from pinch-zoom) survives a settings round-trip.
        val custom = MarkdownRenderSettings(
            highlightQuotedText = false,
            codeWrapLines = true,
            showCodeLineNumbers = true,
            enableLatex = false,
            enableMermaid = false,
            defaultFoldThinking = false,
            codeFontScale = 1.25f
        )
        val settingsJson = prefsJson.encodeToString(custom)
        assertTrue(settingsJson.contains("\"codeFontScale\":1.25"))
        val roundTrippedSettings = prefsJson.decodeFromString<MarkdownRenderSettings>(settingsJson)
        assertEquals(custom, roundTrippedSettings)
        assertEquals(1.25f, roundTrippedSettings.codeFontScale, 0.0001f)

        // ... and survives a full AppPreferences round-trip.
        val prefsWithScale = AppPreferences(markdownSettings = custom)
        val prefsJsonText = prefsJson.encodeToString(prefsWithScale)
        assertTrue(prefsJsonText.contains("\"codeFontScale\":1.25"))
        val roundTrippedPrefs = prefsJson.decodeFromString<AppPreferences>(prefsJsonText)
        assertEquals(1.25f, roundTrippedPrefs.markdownSettings.codeFontScale, 0.0001f)
        assertEquals(custom, roundTrippedPrefs.markdownSettings)
    }

    @Test
    fun markdownRenderSettings_legacyPayloadWithoutBlockquoteThinkingAndHeadingColors_defaultsCleanlyAndRoundTrips() {
        // v0.1.1 / early v0.1.2 JSON payload lacking treatBlockquoteAsThinking, coloredHeadings, and headingColors.
        val legacySettingsJson = """
            {
              "highlightQuotedText": true,
              "codeWrapLines": false,
              "showCodeLineNumbers": true,
              "enableLatex": true,
              "enableMermaid": true,
              "defaultFoldThinking": true,
              "codeFontScale": 1.15
            }
        """.trimIndent()
        assertFalse(legacySettingsJson.contains("treatBlockquoteAsThinking"))
        assertFalse(legacySettingsJson.contains("coloredHeadings"))
        assertFalse(legacySettingsJson.contains("headingColors"))

        val decoded = prefsJson.decodeFromString<MarkdownRenderSettings>(legacySettingsJson)
        assertTrue(decoded.treatBlockquoteAsThinking)
        assertTrue(decoded.coloredHeadings)
        assertEquals(emptyMap<Int, String>(), decoded.headingColors)
        assertEquals(1.15f, decoded.codeFontScale, 0.0001f)
        assertTrue(decoded.showCodeLineNumbers)

        // Nested inside AppPreferences as well
        val legacyPrefsJson = """
            {
              "themeMode": "DARK",
              "markdownSettings": $legacySettingsJson,
              "prefsSchemaVersion": 2
            }
        """.trimIndent()
        val decodedPrefs = prefsJson.decodeFromString<AppPreferences>(legacyPrefsJson)
        assertTrue(decodedPrefs.markdownSettings.treatBlockquoteAsThinking)
        assertTrue(decodedPrefs.markdownSettings.coloredHeadings)
        assertEquals(emptyMap<Int, String>(), decodedPrefs.markdownSettings.headingColors)

        // Custom values round-trip cleanly (standalone and inside AppPreferences)
        val custom = MarkdownRenderSettings(
            treatBlockquoteAsThinking = false,
            coloredHeadings = true,
            headingColors = mapOf(1 to "#A85D2A", 2 to "#3B6E8C")
        )
        val encoded = prefsJson.encodeToString(custom)
        assertTrue(encoded.contains("\"treatBlockquoteAsThinking\":false"))
        assertTrue(encoded.contains("\"coloredHeadings\":true"))
        assertTrue(encoded.contains("#A85D2A"))
        assertTrue(encoded.contains("#3B6E8C"))
        assertEquals(custom, prefsJson.decodeFromString<MarkdownRenderSettings>(encoded))

        val prefsRoundTrip = prefsJson.decodeFromString<AppPreferences>(
            prefsJson.encodeToString(AppPreferences(markdownSettings = custom))
        )
        assertEquals(custom, prefsRoundTrip.markdownSettings)
        assertFalse(prefsRoundTrip.markdownSettings.treatBlockquoteAsThinking)
        assertTrue(prefsRoundTrip.markdownSettings.coloredHeadings)
        assertEquals(mapOf(1 to "#A85D2A", 2 to "#3B6E8C"), prefsRoundTrip.markdownSettings.headingColors)
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.1: reminder health diagnostics (Honor/Huawei ROM + battery whitelist)
    // ---------------------------------------------------------------------------------------------

    private fun reminderStatus(
        manufacturer: String,
        ignoringBatteryOptimizations: Boolean = false,
        batteryManuallyConfirmed: Boolean = false
    ): ReminderHealthStatus = ReminderHealthStatus(
        notificationsGranted = true,
        exactAlarmGranted = true,
        ignoringBatteryOptimizations = ignoringBatteryOptimizations,
        deviceManufacturer = manufacturer,
        batteryManuallyConfirmed = batteryManuallyConfirmed
    )

    @Test
    fun reminderHealthStatus_detectsHonorAndHuaweiRoms() {
        assertTrue(reminderStatus("HONOR").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("HUAWEI").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("HONOR / hihonor").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("Google").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("Samsung").isHonorOrHuaweiRom)

        // Matching is case-insensitive and works for combined manufacturer / brand strings.
        assertTrue(reminderStatus("honor").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("huawei").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("hihonor").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("Huawei / HONOR").isHonorOrHuaweiRom)
        assertTrue(reminderStatus("HONOR / HUAWEI").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("Xiaomi").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("OnePlus").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("Android").isHonorOrHuaweiRom)
        assertFalse(reminderStatus("").isHonorOrHuaweiRom)
    }

    @Test
    fun reminderHealthStatus_isBatteryEffectivelyAllowed_combinesDozeWhitelistAndManualConfirmation() {
        val neither = reminderStatus("HONOR", ignoringBatteryOptimizations = false, batteryManuallyConfirmed = false)
        assertFalse(neither.isBatteryEffectivelyAllowed)

        val dozeOnly = reminderStatus("HONOR", ignoringBatteryOptimizations = true, batteryManuallyConfirmed = false)
        assertTrue(dozeOnly.isBatteryEffectivelyAllowed)

        val manualOnly = reminderStatus("HONOR", ignoringBatteryOptimizations = false, batteryManuallyConfirmed = true)
        assertTrue(manualOnly.isBatteryEffectivelyAllowed)

        val both = reminderStatus("HONOR", ignoringBatteryOptimizations = true, batteryManuallyConfirmed = true)
        assertTrue(both.isBatteryEffectivelyAllowed)

        // batteryManuallyConfirmed defaults to false when omitted.
        val defaultConfirmed = ReminderHealthStatus(
            notificationsGranted = true,
            exactAlarmGranted = true,
            ignoringBatteryOptimizations = false,
            deviceManufacturer = "HUAWEI"
        )
        assertFalse(defaultConfirmed.batteryManuallyConfirmed)
        assertFalse(defaultConfirmed.isBatteryEffectivelyAllowed)

        // On non-Honor/Huawei devices, manual confirmation must NOT override real Doze state.
        val pixelManualOnly = reminderStatus("Google", ignoringBatteryOptimizations = false, batteryManuallyConfirmed = true)
        assertFalse(pixelManualOnly.isHonorOrHuaweiRom)
        assertFalse(pixelManualOnly.isBatteryEffectivelyAllowed)
        val pixelDozeGranted = reminderStatus("Google", ignoringBatteryOptimizations = true, batteryManuallyConfirmed = false)
        assertTrue(pixelDozeGranted.isBatteryEffectivelyAllowed)
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.3: SearchMatchEngine & EventReminderCalculator pure logic
    // ---------------------------------------------------------------------------------------------

    @Test
    fun searchMatchEngine_matchesTitlesChineseSpaceCollapsedMidWordAndSymbols() {
        // Exact title match outranks prefix, contains, and body hits
        val exact = SearchMatchEngine.evaluate("测试笔记", title = "测试笔记", body = "其他正文")
        val prefix = SearchMatchEngine.evaluate("测试笔记", title = "测试笔记 2025", body = "其他正文")
        val contains = SearchMatchEngine.evaluate("测试笔记", title = "我的测试笔记", body = "其他正文")
        val bodyOnly = SearchMatchEngine.evaluate("测试笔记", title = "无关标题", body = "正文包含测试笔记内容")
        assertNotNull(exact)
        assertNotNull(prefix)
        assertNotNull(contains)
        assertNotNull(bodyOnly)
        assertTrue(exact!!.score > prefix!!.score)
        assertTrue(prefix.score > contains!!.score)
        assertTrue(contains.score > bodyOnly!!.score)

        // Space/punctuation separated CJK phrase tolerance ("测试笔记" matches "测试 笔记" & "测试-笔记")
        val spacedTitle = SearchMatchEngine.evaluate("测试笔记", title = "测试 笔记", body = "")
        val dashedTitle = SearchMatchEngine.evaluate("测试笔记", title = "我的 测试-笔记", body = "")
        assertNotNull(spacedTitle)
        assertNotNull(dashedTitle)
        assertEquals(1000, spacedTitle!!.score)

        // Mid-word ASCII substring ("lin" matches "Kotlin")
        assertNotNull(SearchMatchEngine.evaluate("lin", title = "Kotlin Coroutines", body = ""))

        // Meaningful symbols ("C++", "v0.1.3") match accurately without false positives
        assertNotNull(SearchMatchEngine.evaluate("C++", title = "Learn C++", body = ""))
        assertNull(SearchMatchEngine.evaluate("C++", title = "Cat Notes", body = "Cafe"))
        assertNotNull(SearchMatchEngine.evaluate("v0.1.3", title = "Creamini v0.1.3 发布", body = ""))

        // Tag & subtask context in snippets
        val tagHit = SearchMatchEngine.evaluate("#工作", title = "周报", body = "本周完成需求评审", tags = listOf("工作"))
        assertNotNull(tagHit)
        assertTrue(tagHit!!.snippet.contains("#工作"))
    }

    @Test
    fun eventReminderCalculator_anchorsAllDayAt9amAndAdvancesRecurringEvents() {
        val zone = ZoneId.of("Asia/Shanghai")
        val today = LocalDate.of(2026, 6, 15)
        val startOfDay = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val endOfDay = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        val expected9am = today.atTime(9, 0).atZone(zone).toInstant().toEpochMilli()

        // All-day event at 08:00 local time with 0-min offset -> triggers at 09:00 local time (NOT 00:00!)
        val allDayEvent = CalendarEventEntity(
            id = "ev-allday",
            title = "全天会议",
            isAllDay = true,
            startAtMillis = startOfDay,
            endAtMillis = endOfDay,
            timezoneId = zone.id,
            reminderOffsetMinutes = 0,
            createdAt = startOfDay,
            updatedAt = startOfDay
        )
        val nowAt8am = today.atTime(8, 0).atZone(zone).toInstant().toEpochMilli()
        val allDayTrigger = EventReminderCalculator.computeNextTriggerMillis(
            event = allDayEvent,
            recurrence = null,
            nowMillis = nowAt8am
        )
        assertEquals(expected9am, allDayTrigger)

        // All-day event with 15-min offset -> triggers at 08:45 local time
        val allDay15 = allDayEvent.copy(reminderOffsetMinutes = 15)
        assertEquals(
            expected9am - 15 * 60_000L,
            EventReminderCalculator.computeNextTriggerMillis(allDay15, null, nowAt8am)
        )

        // Daily recurring event whose initial start was 3 days ago advances to tomorrow when today's already passed
        val threeDaysAgo9am = today.minusDays(3).atTime(9, 0).atZone(zone).toInstant().toEpochMilli()
        val recurringEvent = CalendarEventEntity(
            id = "ev-daily",
            title = "每日站会",
            isAllDay = false,
            startAtMillis = threeDaysAgo9am,
            endAtMillis = threeDaysAgo9am + 3_600_000L,
            timezoneId = zone.id,
            reminderOffsetMinutes = 15, // 08:45 each day
            createdAt = threeDaysAgo9am,
            updatedAt = threeDaysAgo9am
        )
        val dailyRule = RecurrenceRule(frequency = RecurrenceFrequency.DAILY)
        val nowAt10am = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val nextTrigger = EventReminderCalculator.computeNextTriggerMillis(
            event = recurringEvent,
            recurrence = dailyRule,
            nowMillis = nowAt10am
        )
        val expectedTomorrow845 = today.plusDays(1).atTime(8, 45).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedTomorrow845, nextTrigger)

        // After firing tomorrow 08:45, follow-up calculation advances to day+2 08:45
        val followUp = EventReminderCalculator.computeNextTriggerMillis(
            event = recurringEvent,
            recurrence = dailyRule,
            nowMillis = expectedTomorrow845,
            afterTriggerMillis = expectedTomorrow845
        )
        val expectedDayAfter845 = today.plusDays(2).atTime(8, 45).atZone(zone).toInstant().toEpochMilli()
        assertEquals(expectedDayAfter845, followUp)
    }
}

/**
 * Robolectric + real in-memory Room SQLite tests verifying FTS4 syntax execution, end-to-end
 * [SearchRepository] behavior (memo titles, Chinese/ASCII/mid-word/symbols, privacy isolation,
 * index rebuild), atomic [ReminderDao.markFiredIfPending], and [ReminderScheduler] channels.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CoreDataRoomSearchAndReminderTest {

    private lateinit var context: Context
    private lateinit var db: CreaminiDatabase
    private lateinit var bodyStorage: NoteBodyStorage
    private lateinit var noteRepository: NoteRepository
    private lateinit var searchRepository: SearchRepository
    private lateinit var reminderScheduler: ReminderScheduler

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "note_bodies").deleteRecursively()
        CrashLogStore.clearLastCrash(context)
        db = Room.inMemoryDatabaseBuilder(context, CreaminiDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        bodyStorage = NoteBodyStorage(context)
        reminderScheduler = ReminderScheduler(context)
        noteRepository = NoteRepository(db, reminderScheduler, bodyStorage)
        searchRepository = SearchRepository(db, bodyStorage)
    }

    @After
    fun tearDown() {
        db.close()
        File(context.filesDir, "note_bodies").deleteRecursively()
        CrashLogStore.clearLastCrash(context)
    }

    @Test
    fun sqliteFts4_executesAllSanitizedQueriesWithoutSyntaxException() = runBlocking {
        val now = System.currentTimeMillis()
        db.noteDao().upsert(
            NoteEntity(
                id = "n1",
                type = NoteType.MEMO_RICH.name,
                title = "Kotlin 测试笔记 2026",
                contentRaw = RichDocConverter.encode(RichDocument(blocks = listOf(RichBlock.Paragraph(text = "Android foo_bar and or not near")))),
                plainText = "Android foo_bar and or not near",
                createdAt = now,
                updatedAt = now
            )
        )
        searchRepository.rebuildSearchIndex()

        val testQueries = listOf(
            "Kotlin",
            "测试",
            "测试笔记",
            "Kotlin 测试 2026",
            "foo_bar",
            "AND OR NOT NEAR",
            "\"quoted\" * (test)",
            "C++",
            "v0.1.3"
        )
        for (q in testQueries) {
            val fts = ChineseTokenizer.buildFtsQuery(q)
            if (fts.isNotBlank()) {
                // Must NEVER throw SQLiteException on SQLite FTS4
                db.searchDao().searchFts(fts, includePrivateOnly = false)
            }
        }
        val hits = db.searchDao().searchFts(ChineseTokenizer.buildFtsQuery("Kotlin 测试"), includePrivateOnly = false)
        assertEquals(1, hits.size)
        assertEquals("n1", hits.first().itemId)
    }

    @Test
    fun searchRepository_findsMemoTitlesChineseAsciiMidWordTagsSubtasksEventsAndRespectsPrivacy() = runBlocking {
        val now = 1_750_000_000_000L
        // 1. Rich memo with title-only (blank body) inserted directly via DAO (simulating backup restore / stale index!)
        db.noteDao().upsert(
            NoteEntity(
                id = "memo-title-only",
                type = NoteType.MEMO_RICH.name,
                title = "奶油 笔记架构",
                contentRaw = RichDocConverter.encode(RichDocument()),
                plainText = "",
                colorKey = CardColorKey.AMBER.name,
                createdAt = now,
                updatedAt = now + 100
            )
        )
        // 2. Markdown memo with ASCII & symbols
        db.noteDao().upsert(
            NoteEntity(
                id = "memo-md",
                type = NoteType.MEMO_MD.name,
                title = "Kotlin v0.1.3 & C++ Guide",
                contentRaw = "# Guide\nUse coroutines cleanly.",
                plainText = "", // Blank plainText tests fallback extraction from contentRaw!
                createdAt = now,
                updatedAt = now + 50
            )
        )
        // 3. Private vault note (must NEVER leak into normal search!)
        db.noteDao().upsert(
            NoteEntity(
                id = "memo-private",
                type = NoteType.MEMO_RICH.name,
                title = "奶油私密密码",
                contentRaw = RichDocConverter.encode(RichDocument(blocks = listOf(RichBlock.Paragraph(text = "secret")))),
                plainText = "secret",
                isPrivate = true,
                createdAt = now,
                updatedAt = now + 200
            )
        )
        // 4. Soft-deleted note (must NEVER appear!)
        db.noteDao().upsert(
            NoteEntity(
                id = "memo-deleted",
                type = NoteType.MEMO_RICH.name,
                title = "奶油回收站笔记",
                contentRaw = "",
                plainText = "",
                createdAt = now,
                updatedAt = now + 300,
                deletedAt = now + 300
            )
        )
        // 5. AI chat with custom model tag + #tag
        db.noteDao().upsert(
            NoteEntity(
                id = "ai-1",
                type = NoteType.AI_CHAT.name,
                title = "System Design",
                contentRaw = "Discuss caching layers",
                plainText = "Discuss caching layers",
                aiModelTag = "MyCustomLLM",
                createdAt = now,
                updatedAt = now + 150
            )
        )
        db.tagDao().upsert(TagEntity("tag-1", "架构设计", now, now))
        db.tagDao().attachTagToNote(NoteTagCrossRef("ai-1", "tag-1"))

        // 6. Todo with subtask
        db.todoDao().upsertTodo(
            TodoEntity(
                id = "todo-1",
                title = "周末采购",
                notes = "去超市",
                createdAt = now,
                updatedAt = now + 10
            )
        )
        db.todoDao().upsertSubtask(SubtaskEntity("sub-1", "todo-1", "买燕麦牛奶", false, 0))

        // 7. Calendar event with location
        db.calendarEventDao().upsert(
            CalendarEventEntity(
                id = "ev-1",
                title = "季度复盘",
                location = "望京会议室B",
                description = "讨论下季度路线图",
                startAtMillis = now + 3_600_000L,
                endAtMillis = now + 7_200_000L,
                createdAt = now,
                updatedAt = now + 20
            )
        )

        // Even WITHOUT calling rebuildSearchIndex(), live search finds title-only memos & collapsed Chinese phrases!
        val collapsedHits = searchRepository.search(SearchFilter(query = "奶油笔记"))
        assertEquals(listOf("memo-title-only"), collapsedHits.map { it.itemId })

        // Privacy isolation: "奶油" returns ONLY public memo, NEVER private or deleted
        val publicCreamHits = searchRepository.search(SearchFilter(query = "奶油"), searchPrivateOnly = false)
        assertEquals(listOf("memo-title-only"), publicCreamHits.map { it.itemId })

        // Private vault search returns ONLY private note (no todos/events/public notes)
        val privateHits = searchRepository.search(SearchFilter(query = "奶油"), searchPrivateOnly = true)
        assertEquals(listOf("memo-private"), privateHits.map { it.itemId })

        // Mid-word ASCII, symbols, and fallback contentRaw extraction
        assertEquals(listOf("memo-md"), searchRepository.search(SearchFilter(query = "lin")).map { it.itemId })
        assertEquals(listOf("memo-md"), searchRepository.search(SearchFilter(query = "C++")).map { it.itemId })
        assertEquals(listOf("memo-md"), searchRepository.search(SearchFilter(query = "v0.1.3")).map { it.itemId })
        assertEquals(listOf("memo-md"), searchRepository.search(SearchFilter(query = "coroutines")).map { it.itemId })

        // Tag search & case-insensitive custom AI model filter
        assertEquals(listOf("ai-1"), searchRepository.search(SearchFilter(query = "#架构设计")).map { it.itemId })
        assertEquals(
            listOf("ai-1"),
            searchRepository.search(SearchFilter(query = "caching", aiModelTag = "mycustomllm")).map { it.itemId }
        )

        // Subtask search
        val todoHits = searchRepository.search(SearchFilter(query = "燕麦牛奶"))
        assertEquals(listOf("todo-1"), todoHits.map { it.itemId })
        assertEquals(LinkItemType.TODO, todoHits.first().itemType)

        // Calendar event location search
        val eventHits = searchRepository.search(SearchFilter(query = "望京会议室"))
        assertEquals(listOf("ev-1"), eventHits.map { it.itemId })
        assertEquals(LinkItemType.EVENT, eventHits.first().itemType)
    }

    @Test
    fun reminderDao_markFiredIfPending_isAtomicAndIdempotent() = runBlocking {
        val now = System.currentTimeMillis()
        val rem = ReminderEntity(
            id = "rem_test_1",
            targetType = ReminderTargetType.TODO.name,
            targetId = "todo-1",
            title = "喝水提醒",
            body = "记得喝水",
            triggerAtMillis = now + 60_000L,
            isFired = false,
            isDismissed = false,
            createdAt = now,
            updatedAt = now
        )
        db.reminderDao().upsert(rem)

        // First claim wins (AlarmManager OR FallbackWorker)
        assertEquals(1, db.reminderDao().markFiredIfPending("rem_test_1", now + 100L))
        // Second claim sees isFired=1 and returns 0 (zero duplicate notifications!)
        assertEquals(0, db.reminderDao().markFiredIfPending("rem_test_1", now + 200L))

        // After snoozing, isFired resets to 0 so the next trigger can be claimed once again
        db.reminderDao().snooze("rem_test_1", now + 600_000L, now + 300L)
        assertEquals(1, db.reminderDao().markFiredIfPending("rem_test_1", now + 600_000L))
    }

    @Test
    fun reminderScheduler_createsHighImportanceV2ChannelsAndReportsHealth() {
        reminderScheduler.ensureChannels()
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        val eventCh = nm.getNotificationChannel(ReminderScheduler.CHANNEL_EVENT)
        val todoCh = nm.getNotificationChannel(ReminderScheduler.CHANNEL_TODO)
        val memoCh = nm.getNotificationChannel(ReminderScheduler.CHANNEL_MEMO)
        assertNotNull(eventCh)
        assertNotNull(todoCh)
        assertNotNull(memoCh)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, eventCh.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, todoCh.importance)
        assertEquals(android.app.NotificationManager.IMPORTANCE_HIGH, memoCh.importance)

        val health = reminderScheduler.checkHealth(batteryManuallyConfirmed = false)
        assertNotNull(health)
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.4: Oversized SQLite row recovery, externalized body storage, backup round-trip, crash log
    // ---------------------------------------------------------------------------------------------

    @Test
    fun repairOversizedRowsOnOpen_recovers3_5MbRowLosslesslyAndEnablesFullEndSearch() = runBlocking {
        val now = 1_760_000_000_000L
        val noteId = "oversized-ai-chat-v013"
        val uniqueEndNeedle = "CREAMINI_RECOVERY_END_NEEDLE_74291"

        // Build ~1.8 MB contentRaw with ASCII, CJK, and 4-byte emoji (UTF-16 surrogate pairs)
        val unitBlock = "## 对话轮次 🚀\n这是一段模拟超长 AI 对话记录的测试内容，包含中文、English 与代码块 `val x = 42`。\n"
        val rawBuilder = StringBuilder(1_900_000)
        while (rawBuilder.length < 1_760_000) {
            rawBuilder.append(unitBlock)
        }
        rawBuilder.append("\n## 最终结论\n").append(uniqueEndNeedle).append(" — 收尾验证完成✨\n")
        val hugeContentRaw = rawBuilder.toString()
        val rawByteLen = hugeContentRaw.toByteArray(Charsets.UTF_8).size
        assertTrue("Expected contentRaw >= 1.8 MB UTF-8, was $rawByteLen", rawByteLen >= 1_800_000)

        // Build ~1.7 MB plainText so combined SQLite row is >= 3.5 MB (far above Android's 2 MB CursorWindow)
        val hugePlainText = "plain text segment ".repeat(90_000) + uniqueEndNeedle
        val plainByteLen = hugePlainText.toByteArray(Charsets.UTF_8).size
        assertTrue("Expected plainText >= 1.7 MB UTF-8, was $plainByteLen", plainByteLen >= 1_700_000)
        assertTrue("Expected combined row >= 3.5 MB, was ${rawByteLen + plainByteLen}", rawByteLen + plainByteLen >= 3_500_000)

        val expectedSha256 = RichDocConverter.sha256(hugeContentRaw)
        val sqliteDb = db.openHelper.writableDatabase

        // 1. Insert the 3.5 MB broken row directly into SQLite (simulating the user's v0.1.3 database)
        sqliteDb.execSQL(
            """
            INSERT INTO notes (
                id, type, title, contentRaw, plainText, folderId, colorKey, aiModelTag,
                readProgress, lastReadAnchor, isPinned, isStarred, isArchived, isPrivate,
                isConflictCopy, sortOrder, contentHash, thumbnailPath, hasImage, hasAudio,
                hasSketch, hasAttachment, createdAt, updatedAt, deletedAt
            ) VALUES (
                ?, ?, ?, ?, ?, NULL, 'DEFAULT', 'DeepSeek',
                0.0, NULL, 0, 0, 0, 0,
                0, 0, ?, NULL, 0, 0,
                0, 0, ?, ?, NULL
            )
            """.trimIndent(),
            arrayOf<Any>(
                noteId,
                NoteType.AI_CHAT.name,
                "超长 AI 对话记录",
                hugeContentRaw,
                hugePlainText,
                expectedSha256,
                now,
                now
            )
        )

        // 2. Also insert oversized draft_recovery, search_index_meta, and ai_annotations rows
        val hugeDraftContent = "draft-line-内容-".repeat(15_000) + "DRAFT_TAIL_99"
        assertTrue(hugeDraftContent.toByteArray(Charsets.UTF_8).size > 200_000)
        sqliteDb.execSQL(
            "INSERT INTO draft_recovery (noteId, noteType, title, contentRaw, savedAt) VALUES (?, ?, ?, ?, ?)",
            arrayOf<Any>("draft-oversized", NoteType.AI_CHAT.name, "草稿", hugeDraftContent, now)
        )
        sqliteDb.execSQL(
            """
            INSERT INTO search_index_meta (
                itemKey, itemType, itemId, isPrivate, titleTokens, bodyTokens, titleRaw,
                snippetSource, colorKey, aiModelTag, timestampMillis
            ) VALUES (?, ?, ?, 0, ?, ?, ?, ?, 'DEFAULT', 'DeepSeek', ?)
            """.trimIndent(),
            arrayOf<Any>(
                "AI_CHAT:$noteId",
                LinkItemType.AI_CHAT.name,
                noteId,
                "超 超长 长",
                "tok ".repeat(110_000),
                "超长 AI 对话记录",
                "preview",
                now
            )
        )
        sqliteDb.execSQL(
            """
            INSERT INTO ai_annotations (
                id, noteId, quoteText, prefixContext, suffixContext, startOffset,
                highlightColorKey, comment, createdAt, updatedAt
            ) VALUES (?, ?, ?, ?, ?, 0, 'YELLOW', ?, ?, ?)
            """.trimIndent(),
            arrayOf<Any>(
                "ann-oversized",
                noteId,
                "Q".repeat(120_000),
                "P".repeat(5_000),
                "S".repeat(5_000),
                "C".repeat(120_000),
                now,
                now
            )
        )

        // Run the exact RoomDatabase.Callback.onOpen recovery hook
        NoteBodyStorage.repairOversizedRowsOnOpen(context, sqliteDb)

        // Subsequent DAO reads must succeed cleanly without SQLiteBlobTooBigException
        val allRaw = db.noteDao().getAllRaw()
        assertEquals(1, allRaw.size)
        val repairedEntity = allRaw.single()
        assertTrue("Repaired contentRaw must be an external body pointer", NoteBodyStorage.isPointer(repairedEntity.contentRaw))
        assertTrue(
            "Repaired plainText must be bounded to <= 12000 chars",
            repairedEntity.plainText.length <= NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS
        )
        val repairedRowBytes = repairedEntity.contentRaw.toByteArray(Charsets.UTF_8).size +
            repairedEntity.plainText.toByteArray(Charsets.UTF_8).size
        assertTrue("Repaired SQLite row must be < 250 KB, was $repairedRowBytes", repairedRowBytes < 250_000)

        val activeAiChats = db.noteDao().observeActiveAiChats().first()
        assertEquals(1, activeAiChats.size)
        assertEquals(noteId, activeAiChats.single().id)

        // Hydrated read via NoteRepository.getNote must match the original 1.8 MB content byte-for-byte
        val hydrated = noteRepository.getNote(noteId)
        assertNotNull(hydrated)
        assertEquals(expectedSha256, RichDocConverter.sha256(hydrated!!.contentRaw))
        assertEquals(hugeContentRaw, hydrated.contentRaw)

        // Search must find the unique needle located near the very end (offset > 1,700,000)
        val searchHits = searchRepository.search(SearchFilter(query = uniqueEndNeedle))
        assertEquals(listOf(noteId), searchHits.map { it.itemId })
        assertTrue(searchHits.single().snippet.contains(uniqueEndNeedle))

        // Draft recovery row was externalized cleanly and hydrates back to full content
        val rawDraft = db.draftRecoveryDao().getByNoteId("draft-oversized")
        assertNotNull(rawDraft)
        assertTrue(NoteBodyStorage.isPointer(rawDraft!!.contentRaw))
        val hydratedDraft = noteRepository.getLatestCrashDraft()
        assertNotNull(hydratedDraft)
        assertEquals(hugeDraftContent, hydratedDraft!!.contentRaw)

        // Oversized annotation was trimmed safely
        val repairedAnn = db.aiAnnotationDao().getForNote(noteId).single()
        assertEquals(4000, repairedAnn.quoteText.length)
        assertEquals(400, repairedAnn.prefixContext.length)
        assertEquals(400, repairedAnn.suffixContext.length)
        assertEquals(4000, repairedAnn.comment.length)

        // Oversized search_index_meta row was deleted, and rebuildSearchIndex stays cleanly bounded
        searchRepository.rebuildSearchIndex()
        val ftsHits = db.searchDao().searchFts(ChineseTokenizer.buildFtsQuery("超长"), includePrivateOnly = false)
        assertEquals(listOf(noteId), ftsHits.map { it.itemId })
    }

    @Test
    fun saveNote_3MbAiChat_externalizesSafelyPreservesCountsHandlesPointerMetadataUpdateAndCleansUpOnHardDelete() = runBlocking {
        val now = 1_760_000_000_000L
        val noteId = "saved-3mb-ai-chat"
        val unit = "### Section\n这是一段用于验证 3MB 超长对话落盘外置存储的测试正文 with English words 12345.\n\n"
        val builder = StringBuilder(3_200_000)
        while (builder.toString().toByteArray(Charsets.UTF_8).size < 3_050_000) {
            repeat(500) { builder.append(unit) }
        }
        val content3Mb = builder.toString()
        val contentUtf8Bytes = content3Mb.toByteArray(Charsets.UTF_8).size
        assertTrue("Expected content >= 3 MB UTF-8, was $contentUtf8Bytes", contentUtf8Bytes >= 3_000_000)

        val expectedSha256 = RichDocConverter.sha256(content3Mb)
        val expectedPlain = RichDocConverter.extractPlainText(NoteType.AI_CHAT, content3Mb)
        val expectedPlainChars = expectedPlain.length
        val expectedNonWs = expectedPlain.count { !it.isWhitespace() }

        val saved = noteRepository.saveNote(
            Note(
                id = noteId,
                type = NoteType.AI_CHAT,
                title = "3MB AI 对话",
                contentRaw = content3Mb,
                aiModelTag = "Claude",
                createdAt = now,
                updatedAt = now
            )
        )
        assertEquals(expectedSha256, RichDocConverter.sha256(saved.contentRaw))
        assertTrue(saved.plainText.length <= NoteBodyStorage.MAX_SQLITE_PLAIN_TEXT_CHARS)

        // Inspect SQLite row directly: must be a pointer + bounded plainText well under 250 KB
        val dbRow = db.noteDao().getById(noteId)
        assertNotNull(dbRow)
        assertTrue(NoteBodyStorage.isPointer(dbRow!!.contentRaw))
        val sqliteRowBytes = dbRow.contentRaw.toByteArray(Charsets.UTF_8).size +
            dbRow.plainText.toByteArray(Charsets.UTF_8).size
        assertTrue("Expected SQLite row < 250 KB, was $sqliteRowBytes", sqliteRowBytes < 250_000)

        // Accurate char / non-whitespace count estimation from pointer metadata
        assertEquals(
            expectedPlainChars,
            NoteBodyStorage.estimatePlainCharCount(dbRow.contentRaw, dbRow.plainText)
        )
        assertEquals(
            expectedNonWs,
            NoteBodyStorage.estimateNonWhitespaceCount(dbRow.contentRaw, dbRow.plainText)
        )

        // Simulate metadata update passing a lightweight list-item Note whose contentRaw is still a pointer
        val listNote = noteRepository.observeAiChats().first().single { it.id == noteId }
        assertTrue("List flow must stay lightweight with pointer", NoteBodyStorage.isPointer(listNote.contentRaw))
        val updated = noteRepository.saveNote(
            listNote.copy(title = "3MB AI 对话（已置顶）", isPinned = true)
        )
        assertEquals("3MB AI 对话（已置顶）", updated.title)
        assertTrue(updated.isPinned)
        assertEquals(expectedSha256, RichDocConverter.sha256(updated.contentRaw))

        // Re-reading from repository must still return the exact uncorrupted 3 MB content
        val reloaded = noteRepository.getNote(noteId)
        assertNotNull(reloaded)
        assertEquals(expectedSha256, RichDocConverter.sha256(reloaded!!.contentRaw))

        // External body file must exist on disk and be removed on hardDelete
        val bodyFile = File(File(context.filesDir, "note_bodies"), "note_$noteId.body")
        assertTrue("Expected external body file to exist", bodyFile.exists())

        noteRepository.hardDelete(listOf(noteId))
        assertFalse("Expected external body file to be deleted on hardDelete", bodyFile.exists())
        assertNull(noteRepository.getNote(noteId))

        // Path traversal pointer must be strictly rejected
        assertEquals("", NoteBodyStorage.resolveContentFromContext(context, "${NoteBodyStorage.BODY_FILE_PREFIX}../etc/passwd"))
        assertEquals("", NoteBodyStorage.resolveContentFromContext(context, "${NoteBodyStorage.BODY_FILE_PREFIX}sub/file.body"))
    }

    @Test
    fun localBackupManager_exportAndRestoreZip_roundTripsExternalizedLargeAiChatSafely() = runBlocking {
        val now = 1_760_000_000_000L
        val noteId = "backup-large-ai-chat"
        val tailMarker = "BACKUP_ROUNDTRIP_TAIL_MARKER_88123"
        val largeContent = ("# 大型对话导出\n这是一段用于备份导出和恢复测试的对话内容，包含中文与 Markdown。\n").repeat(8_000) +
            "\n" + tailMarker
        assertTrue(largeContent.toByteArray(Charsets.UTF_8).size > 400_000)
        val expectedSha256 = RichDocConverter.sha256(largeContent)

        noteRepository.saveNote(
            Note(
                id = noteId,
                type = NoteType.AI_CHAT,
                title = "大型备份测试对话",
                contentRaw = largeContent,
                aiModelTag = "Gemini",
                createdAt = now,
                updatedAt = now
            )
        )
        assertTrue(NoteBodyStorage.isPointer(db.noteDao().getById(noteId)!!.contentRaw))

        val json = DataModule.provideJson()
        val mediaStorage = MediaStorageManager(context, db.mediaAssetDao(), json)
        val backupManager = LocalBackupManager(
            context = context,
            database = db,
            mediaStorage = mediaStorage,
            searchRepository = searchRepository,
            reminderScheduler = reminderScheduler,
            bodyStorage = bodyStorage,
            json = json
        )

        // 1. Export full ZIP and confirm data.json contains real content, never internal pointers
        val fullZipOut = ByteArrayOutputStream()
        val exportedCount = backupManager.exportFullZip(fullZipOut)
        assertEquals(1, exportedCount)
        val fullZipBytes = fullZipOut.toByteArray()

        var dataJsonText = ""
        ZipInputStream(ByteArrayInputStream(fullZipBytes)).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "data.json") {
                    dataJsonText = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertFalse("Exported backup JSON must never contain internal body pointers", dataJsonText.contains(NoteBodyStorage.BODY_FILE_PREFIX))
        assertTrue("Exported backup JSON must contain full note text", dataJsonText.contains(tailMarker))

        // 2. Pure Markdown ZIP export must also resolve full content cleanly
        val mdZipOut = ByteArrayOutputStream()
        backupManager.exportPureMarkdownZip(mdZipOut)
        var mdText = ""
        ZipInputStream(ByteArrayInputStream(mdZipOut.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name.endsWith(".md")) {
                    mdText = zis.readBytes().toString(Charsets.UTF_8)
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertFalse(mdText.contains(NoteBodyStorage.BODY_FILE_PREFIX))
        assertEquals(largeContent, mdText)

        // 3. Delete note & body file completely, then restore from ZIP
        noteRepository.hardDelete(listOf(noteId))
        assertNull(db.noteDao().getById(noteId))

        val restoredCount = backupManager.restoreFromZip(ByteArrayInputStream(fullZipBytes))
        assertEquals(1, restoredCount)

        // Restored SQLite row must remain safely externalized & bounded
        val restoredEntity = db.noteDao().getById(noteId)
        assertNotNull(restoredEntity)
        assertTrue(NoteBodyStorage.isPointer(restoredEntity!!.contentRaw))
        val restoredRowBytes = restoredEntity.contentRaw.toByteArray(Charsets.UTF_8).size +
            restoredEntity.plainText.toByteArray(Charsets.UTF_8).size
        assertTrue("Restored SQLite row must be < 250 KB, was $restoredRowBytes", restoredRowBytes < 250_000)

        // Restored note via NoteRepository must match original full content byte-for-byte
        val restoredNote = noteRepository.getNote(noteId)
        assertNotNull(restoredNote)
        assertEquals(expectedSha256, RichDocConverter.sha256(restoredNote!!.contentRaw))
        assertEquals(largeContent, restoredNote.contentRaw)
    }

    @Test
    fun crashLogStore_installWriteReadAndClear_roundTripWith32KbCap() {
        CrashLogStore.clearLastCrash(context)
        assertNull(CrashLogStore.readLastCrash(context))

        val originalHandler = Thread.getDefaultUncaughtExceptionHandler()
        var delegatedThrowable: Throwable? = null
        try {
            Thread.setDefaultUncaughtExceptionHandler { _, t -> delegatedThrowable = t }
            CrashLogStore.install(context, versionName = "0.1.4", versionCode = 5)
            // Calling install twice must not nest duplicate handlers
            CrashLogStore.install(context, versionName = "0.1.4", versionCode = 5)

            val installedHandler = Thread.getDefaultUncaughtExceptionHandler()
            assertNotNull(installedHandler)

            val hugeError = IllegalStateException("SimulatedCursorWindowBoom: " + "X".repeat(60_000))
            installedHandler!!.uncaughtException(Thread.currentThread(), hugeError)

            assertEquals(hugeError, delegatedThrowable)

            val crashLog = CrashLogStore.readLastCrash(context)
            assertNotNull(crashLog)
            assertTrue(crashLog!!.contains("0.1.4"))
            assertTrue(crashLog.contains("5"))
            assertTrue(crashLog.contains("SimulatedCursorWindowBoom"))
            assertTrue(
                "Crash log must be capped to <= 32 KB, was ${crashLog.toByteArray(Charsets.UTF_8).size}",
                crashLog.toByteArray(Charsets.UTF_8).size <= 32 * 1024
            )

            CrashLogStore.clearLastCrash(context)
            assertNull(CrashLogStore.readLastCrash(context))
        } finally {
            Thread.setDefaultUncaughtExceptionHandler(originalHandler)
        }
    }
}
