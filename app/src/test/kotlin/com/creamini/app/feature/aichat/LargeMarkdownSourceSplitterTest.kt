package com.creamini.app.feature.aichat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeMarkdownSourceSplitterTest {

    // -----------------------------------------------------------------------
    // MarkdownInlineAssetFolder Tests
    // -----------------------------------------------------------------------

    @Test
    fun foldAndRestore_realistic4MbPharmacologyChatWith6JpegImages() {
        // 6 × ~680 KB Base64 JPEG payloads (~4.08 MB total) + clean Chinese pharmacology Q&A
        val jpegBlock = "C08JASXkg4TRn6pojuABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val singleImageBase64 = jpegBlock.repeat(8_500) + "==" // ~697,002 chars (~522 KB decoded)
        assertTrue(singleImageBase64.length > 680_000)

        val altLabels = listOf(
            "β受体阻滞剂机制图",
            "药物代谢曲线",
            "胆碱能神经递质图谱",
            "抗菌谱对比表",
            "肾上腺素升压翻转效应示意图超长标题会被截断",
            ""
        )

        val rawMarkdown = buildString(4_200_000) {
            append("# 药理习题答案解析\n\n")
            append("## 第一章 传出神经系统药理\n\n")
            append("1. **阿托品**竞争性阻断 M 胆碱受体，可用于解除平滑肌痉挛与有机磷中毒解救。\n\n")
            append("![${altLabels[0]}](data:image/jpeg;base64,$singleImageBase64)\n\n")
            append("2. **普萘洛尔**属于非选择性 β 受体阻断药，禁用于支气管哮喘患者。\n\n")
            append("![${altLabels[1]}](data:image/jpeg;base64,$singleImageBase64)\n\n")
            append("## 第二章 综合图片汇总\n\n")
            // Multiple large Base64 images on a single line (mirrors real L1206 in user's chat)
            append("![${altLabels[2]}](data:image/jpeg;base64,$singleImageBase64) ")
            append("![${altLabels[3]}](data:image/jpeg;base64,$singleImageBase64)\n")
            append("![${altLabels[4]}](data:image/jpeg;base64,$singleImageBase64)\n")
            append("![${altLabels[5]}](data:image/jpeg;base64,$singleImageBase64)\n\n")
            append("总结：掌握受体分布与效应器反应是药理学解题核心。\n")
        }

        assertTrue("Expected > 4.1 MB raw Markdown, got ${rawMarkdown.length}", rawMarkdown.length > 4_100_000)

        val foldStart = System.nanoTime()
        val folded = MarkdownInlineAssetFolder.fold(rawMarkdown)
        val foldElapsedMs = (System.nanoTime() - foldStart) / 1_000_000L

        assertTrue("4.1 MB fold should be fast (<1500ms), took ${foldElapsedMs}ms", foldElapsedMs < 1_500L)
        assertTrue(
            "Folded editable Markdown should drop below 5 KB, got ${folded.editableMarkdown.length}",
            folded.editableMarkdown.length < 5_000
        )
        assertEquals(6, folded.assets.size)

        folded.assets.forEachIndexed { idx, asset ->
            assertEquals(idx + 1, asset.index)
            assertEquals("creamini-img://${idx + 1}", asset.token)
            assertEquals("image/jpeg", asset.mimeType)
            assertTrue(asset.isImage)
            assertTrue("Expected approxBytes > 500KB, got ${asset.approxBytes}", asset.approxBytes > 500_000)
            assertTrue(folded.editableMarkdown.contains("creamini-img://${idx + 1}"))
        }
        assertEquals("β受体阻滞剂机制图", folded.assets[0].altHint)
        assertEquals("药物代谢曲线", folded.assets[1].altHint)
        assertEquals("胆碱能神经递质图谱", folded.assets[2].altHint)
        assertEquals("抗菌谱对比表", folded.assets[3].altHint)
        assertTrue(folded.assets[4].altHint.length <= 24)
        assertEquals("", folded.assets[5].altHint)

        // Should land directly in Tier 1 continuous Compose editor (zero chunk cards!)
        assertEquals(MarkdownEditorTier.COMPOSE_FIELD, MarkdownEditorTierSelector.selectTier(folded.editableMarkdown))

        val restoreStart = System.nanoTime()
        val restored = MarkdownInlineAssetFolder.restore(folded.editableMarkdown, folded.assets)
        val restoreElapsedMs = (System.nanoTime() - restoreStart) / 1_000_000L

        assertTrue("4.1 MB restore should be fast (<1500ms), took ${restoreElapsedMs}ms", restoreElapsedMs < 1_500L)
        assertEquals("100% lossless byte-for-byte restore failed", rawMarkdown, restored)
    }

    @Test
    fun foldAndRestore_htmlImgNewlineWrappedBase64ReferenceAndUrlEncodedSvg() {
        val pngBase64Line = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg"
        val wrappedBase64 = "$pngBase64Line\n$pngBase64Line\n$pngBase64Line=="
        val singleLineBase64 = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".repeat(4) + "=="
        val longEncodedSvg = "%3Csvg%20xmlns%3D%22http%3A%2F%2Fwww.w3.org%2F2000%2Fsvg%22%20viewBox%3D%220%200%20100%20100%22%3E" +
            "%3Ccircle%20cx%3D%2250%22%20cy%3D%2250%22%20r%3D%2240%22%20fill%3D%22%23C67D3B%22%2F%3E".repeat(4) +
            "%3C%2Fsvg%3E"
        val longRawSvg = "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 200 100'>" +
            "<rect x='10' y='10' width='180' height='80' rx='8' fill='#FFFBEF' stroke='#C67D3B'/>".repeat(4) +
            "</svg>"
        val tinySpacerGif = "R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7" // 56 chars (< 128 threshold)

        val raw = buildString {
            append("# Mixed Embedded Media Test\n\n")
            // 1. HTML <img> with alt BEFORE src and newline-wrapped base64 in double quotes
            append("<img class=\"hero\" alt=\"Wrapped PNG\" src=\"data:image/png;base64,\n$wrappedBase64\" width=\"320\" />\n\n")
            // 2. HTML <img> with alt AFTER src and newline-wrapped base64 in single quotes
            append("<img src='data:image/jpeg;base64,\n$wrappedBase64' alt='After Src Alt' />\n\n")
            // 3. Markdown image with newline-wrapped base64 inside parens
            append("![Paren Wrapped](data:image/webp;base64,\n$wrappedBase64)\n\n")
            // 4. Markdown image with optional title after data URI
            append("![With Title](data:image/png;base64,$singleLineBase64 \"Diagram Title\")\n\n")
            // 5. URL-encoded SVG >= 256 chars in Markdown parens
            append("![Encoded SVG](data:image/svg+xml;utf8,$longEncodedSvg)\n\n")
            // 6. Raw inline SVG >= 256 chars in HTML double quotes
            append("<img alt=\"Raw Inline SVG\" src=\"data:image/svg+xml;utf8,$longRawSvg\" />\n\n")
            // 7. Markdown reference-style image
            append("[ref-img]: data:image/png;base64,$singleLineBase64\n\n")
            // 8. Non-image application/pdf base64
            append("Attachment: [Spec PDF](data:application/pdf;base64,$singleLineBase64)\n\n")
            // 9. Tiny 1x1 GIF (< 128 chars) must NOT be folded
            append("Tiny spacer: ![spacer](data:image/gif;base64,$tinySpacerGif)\n")
        }

        val folded = MarkdownInlineAssetFolder.fold(raw)

        // 7 images + 1 PDF = 8 folded assets (tiny spacer left untouched)
        assertEquals(8, folded.assets.size)

        val images = folded.assets.filter { it.isImage }
        val nonImages = folded.assets.filterNot { it.isImage }
        assertEquals(7, images.size)
        assertEquals(1, nonImages.size)

        assertEquals("creamini-img://1", images[0].token)
        assertEquals("Wrapped PNG", images[0].altHint)
        assertEquals("creamini-img://2", images[1].token)
        assertEquals("After Src Alt", images[1].altHint)
        assertEquals("creamini-img://3", images[2].token)
        assertEquals("Paren Wrapped", images[2].altHint)
        assertEquals("creamini-img://4", images[3].token)
        assertEquals("With Title", images[3].altHint)
        assertTrue(folded.editableMarkdown.contains("![With Title](creamini-img://4 \"Diagram Title\")"))
        assertEquals("creamini-img://5", images[4].token)
        assertEquals("image/svg+xml", images[4].mimeType)
        assertEquals("Encoded SVG", images[4].altHint)
        assertEquals("creamini-img://6", images[5].token)
        assertEquals("Raw Inline SVG", images[5].altHint)
        assertEquals("creamini-img://7", images[6].token)
        assertTrue(folded.editableMarkdown.contains("[ref-img]: creamini-img://7"))

        assertEquals("creamini-data://1", nonImages[0].token)
        assertEquals("application/pdf", nonImages[0].mimeType)
        assertTrue(folded.editableMarkdown.contains("[Spec PDF](creamini-data://1)"))

        // Tiny 1x1 GIF remains visible verbatim
        assertTrue(folded.editableMarkdown.contains("data:image/gif;base64,$tinySpacerGif"))

        // 100% lossless byte-for-byte restore
        assertEquals(raw, MarkdownInlineAssetFolder.restore(folded.editableMarkdown, folded.assets))
    }

    @Test
    fun restore_preservesProseEditsMovesDeletionsAndDoubleDigitTokens() {
        val payloads = (1..12).map { idx ->
            val ch = ('A' + (idx % 26))
            "data:image/png;base64," + ch.toString().repeat(180)
        }
        val raw = buildString {
            append("# Gallery\n")
            payloads.forEachIndexed { idx, uri ->
                append("Item ${idx + 1}: ![img${idx + 1}]($uri)\n")
            }
        }

        val folded = MarkdownInlineAssetFolder.fold(raw)
        assertEquals(12, folded.assets.size)
        assertEquals(raw, MarkdownInlineAssetFolder.restore(folded.editableMarkdown, folded.assets))

        // Verify double-digit tokens creamini-img://10..12 do NOT collide with creamini-img://1
        assertTrue(folded.editableMarkdown.contains("creamini-img://1)"))
        assertTrue(folded.editableMarkdown.contains("creamini-img://10)"))
        assertTrue(folded.editableMarkdown.contains("creamini-img://12)"))

        // Edit prose, swap image 1 and image 12, and delete image 2
        val edited = folded.editableMarkdown
            .replace("# Gallery", "# Updated Pharmacology Gallery")
            .replace("Item 2: ![img2](creamini-img://2)\n", "")
            .replace("creamini-img://1)", "__TMP_SWAP__)")
            .replace("creamini-img://12)", "creamini-img://1)")
            .replace("__TMP_SWAP__)", "creamini-img://12)")

        val restored = MarkdownInlineAssetFolder.restore(edited, folded.assets)

        assertTrue(restored.startsWith("# Updated Pharmacology Gallery\n"))
        assertFalse("Deleted image 2 payload should be gone", restored.contains(payloads[1]))
        assertTrue("Item 1 should now contain image 12 payload", restored.contains("Item 1: ![img1](${payloads[11]})"))
        assertTrue("Item 12 should now contain image 1 payload", restored.contains("Item 12: ![img12](${payloads[0]})"))
        assertTrue("Item 10 should still contain exact image 10 payload", restored.contains("Item 10: ![img10](${payloads[9]})"))
    }

    @Test
    fun foldAndRestore_collisionSafetyWhenUserProseContainsLiteralPlaceholderTokens() {
        val imgUri = "data:image/jpeg;base64," + "Q".repeat(220)
        val pdfUri = "data:application/pdf;base64," + "R".repeat(220)
        val raw = """
            # Documentation
            Creamini folds images using literal tokens like `creamini-img://1` and `creamini-data://1`.
            Real image: ![chart]($imgUri)
            Real attachment: [manual]($pdfUri)
        """.trimIndent()

        val folded = MarkdownInlineAssetFolder.fold(raw)
        assertEquals(2, folded.assets.size)
        assertEquals("creamini-img-2://1", folded.assets[0].token)
        assertEquals("creamini-data-2://1", folded.assets[1].token)

        // User's literal prose tokens stay untouched in editableMarkdown
        assertTrue(folded.editableMarkdown.contains("`creamini-img://1`"))
        assertTrue(folded.editableMarkdown.contains("`creamini-data://1`"))
        assertTrue(folded.editableMarkdown.contains("![chart](creamini-img-2://1)"))
        assertTrue(folded.editableMarkdown.contains("[manual](creamini-data-2://1)"))

        // Restoring expands ONLY the real folded tokens and leaves prose untouched
        val restored = MarkdownInlineAssetFolder.restore(folded.editableMarkdown, folded.assets)
        assertEquals(raw, restored)
    }

    @Test
    fun fold_normalMarkdownWithoutBase64ReturnsUntouchedStringAndEmptyAssets() {
        val normal = """
            # Normal AI Conversation

            ## User
            What is `metadata:image/png;base64,fake` and how do inline equations like ${'$'}E = mc^2${'$'} work?

            ## Assistant
            Here is a normal Markdown response with **bold**, `code`, and a link [Creamini](https://example.com).
        """.trimIndent()

        val result = MarkdownInlineAssetFolder.fold(normal)
        assertTrue(result.assets.isEmpty())
        assertEquals(normal, result.editableMarkdown)
        assertEquals(normal, MarkdownInlineAssetFolder.restore(result.editableMarkdown, result.assets))
    }

    // -----------------------------------------------------------------------
    // 3-Tier Editor Selection Tests
    // -----------------------------------------------------------------------

    @Test
    fun selectTier_classifiesComposeNativeContinuousAndPaginatedTiersAccurately() {
        assertEquals(MarkdownEditorTier.COMPOSE_FIELD, MarkdownEditorTierSelector.selectTier(""))
        assertEquals(MarkdownEditorTier.COMPOSE_FIELD, MarkdownEditorTierSelector.selectTier("# Short doc\nHello"))

        // 1,206 lines (~48k chars) like the user's pharmacology Q&A after Base64 folding -> Tier 2 (single native EditText)
        val pharmProse = buildString {
            repeat(1_206) { i ->
                append("第 ${i + 1} 行：药理学重点解析与习题答案说明内容。\n")
            }
        }
        assertEquals(MarkdownEditorTier.NATIVE_CONTINUOUS, MarkdownEditorTierSelector.selectTier(pharmProse))

        // Over 500 lines even with < 25k chars -> Tier 2
        val overLines = "a\n".repeat(520)
        assertTrue(overLines.length < MarkdownEditorTierSelector.TIER1_MAX_CHARS)
        assertEquals(MarkdownEditorTier.NATIVE_CONTINUOUS, MarkdownEditorTierSelector.selectTier(overLines))

        // Single long line > 3,000 chars -> Tier 2
        val longSingleLine = "x".repeat(3_500)
        assertEquals(MarkdownEditorTier.NATIVE_CONTINUOUS, MarkdownEditorTierSelector.selectTier(longSingleLine))

        // Extreme outlier > 350,000 chars pure prose -> Tier 3
        val hugePureProse = ("Line of pure prose markdown content without images.\n").repeat(8_000)
        assertTrue(hugePureProse.length > MarkdownEditorTierSelector.TIER2_MAX_CHARS)
        assertEquals(MarkdownEditorTier.NATIVE_PAGINATED, MarkdownEditorTierSelector.selectTier(hugePureProse))
    }

    // -----------------------------------------------------------------------
    // Tier 3 MarkdownChapterPaginator Tests
    // -----------------------------------------------------------------------

    @Test
    fun chapterPaginator_500kPureTextSplitsIntoAtMost5LargeChaptersLosslessly() {
        val sb = StringBuilder(520_000)
        var idx = 1
        while (sb.length < 500_000) {
            sb.append("## Section ").append(idx).append('\n')
            sb.append("Detailed continuous Markdown prose for section ").append(idx)
                .append(" including Chinese 药理学知识整理 and `code()`.\n\n")
            idx++
        }
        val original = sb.toString()
        assertTrue(original.length in 500_000..520_000)

        val chapters = MarkdownChapterPaginator.paginate(original)
        assertTrue("Expected <= 5 large chapters for 500k pure text, got ${chapters.size}", chapters.size <= 5)
        assertTrue("Expected > 1 chapter for 500k text", chapters.size >= 4)

        // Exact lossless round-trip
        assertEquals(original, MarkdownChapterPaginator.reassemble(chapters))
        assertEquals(original, chapters.joinToString("") { it.text })

        // Every chapter respects CHAPTER_MAX_CHARS and contiguous line numbers
        var expectedNextLine = 1
        chapters.forEachIndexed { i, chapter ->
            assertEquals(i, chapter.index)
            assertTrue(
                "Chapter $i exceeded CHAPTER_MAX_CHARS: ${chapter.text.length}",
                chapter.text.length <= MarkdownChapterPaginator.CHAPTER_MAX_CHARS
            )
            assertEquals(expectedNextLine, chapter.startLine)
            expectedNextLine = chapter.endLine + 1
        }

        // Edit middle chapter and verify exact reassembly & line recalculation
        val mid = chapters.size / 2
        val editedMid = "<!-- Edited Chapter -->\nInserted line\n" + chapters[mid].text
        val updated = chapters.toMutableList().apply {
            this[mid] = this[mid].copy(text = editedMid)
        }
        val recalculated = MarkdownChapterPaginator.recalculateLineNumbers(updated)
        val expectedEdited = chapters.subList(0, mid).joinToString("") { it.text } +
            editedMid +
            chapters.subList(mid + 1, chapters.size).joinToString("") { it.text }
        assertEquals(expectedEdited, MarkdownChapterPaginator.reassemble(recalculated))
        assertEquals(chapters[mid + 1].startLine + 2, recalculated[mid + 1].startLine)
    }

    @Test
    fun chapterPaginator_handlesEmptyCrlfTrailingNewlinesAndUtf16SurrogatesSafely() {
        val emptyChapters = MarkdownChapterPaginator.paginate("")
        assertEquals(1, emptyChapters.size)
        assertEquals("", MarkdownChapterPaginator.reassemble(emptyChapters))
        assertEquals(1, emptyChapters[0].startLine)
        assertEquals(1, emptyChapters[0].endLine)

        val edgeCases = listOf(
            "single line without newline",
            "trailing newline\n",
            "\n\n\n",
            "CRLF line 1\r\nCRLF line 2\r\nCRLF line 3",
            "CRLF trailing\r\n"
        )
        for (input in edgeCases) {
            val chapters = MarkdownChapterPaginator.paginate(input, maxCharsPerChapter = 20)
            assertEquals("Round-trip failed for: $input", input, MarkdownChapterPaginator.reassemble(chapters))
            // Ensure CRLF was never split mid-pair
            for (chapter in chapters) {
                if (chapter.text.endsWith('\r')) {
                    val next = chapters.getOrNull(chapter.index + 1)
                    assertFalse(
                        "CRLF pair split across chapter boundary",
                        next != null && next.text.startsWith('\n')
                    )
                }
            }
        }

        // UTF-16 surrogate pair safety on a single > 150,000-char emoji line (odd prefix forces odd alignment)
        val megaEmojiLine = "X" + "\uD83D\uDE00".repeat(75_500)
        assertTrue(megaEmojiLine.length > MarkdownChapterPaginator.CHAPTER_MAX_CHARS)
        val emojiChapters = MarkdownChapterPaginator.paginate(megaEmojiLine)
        assertEquals(2, emojiChapters.size)
        assertEquals(megaEmojiLine, MarkdownChapterPaginator.reassemble(emojiChapters))
        for (chapter in emojiChapters) {
            assertFalse(
                "Chapter ended with orphaned high surrogate",
                chapter.text.isNotEmpty() && Character.isHighSurrogate(chapter.text.last())
            )
            assertFalse(
                "Chapter started with orphaned low surrogate",
                chapter.text.isNotEmpty() && Character.isLowSurrogate(chapter.text.first())
            )
        }
    }
}
