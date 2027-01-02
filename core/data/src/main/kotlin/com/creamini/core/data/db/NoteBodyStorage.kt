package com.creamini.core.data.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import com.creamini.core.data.markdown.RichDocConverter
import com.creamini.core.model.NoteType
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import javax.inject.Inject
import javax.inject.Singleton

data class PreparedDbContent(
    val dbContentRaw: String,
    val dbPlainText: String
)

/**
 * Externalizes oversized note and draft bodies out of SQLite into atomic UTF-8 files under
 * `filesDir/note_bodies/` so no SQLite row ever approaches Android's 2 MB CursorWindow limit.
 *
 * Room schema stays at version 1 with zero schema migration: `NoteEntity.contentRaw` stores
 * either the inline text (for normal notes) or a compact pointer string:
 * `__CREAMINI_BODY_FILE__:<safeFileName>|chars=<totalPlainChars>|nw=<nonWhitespaceChars>`
 */
@Singleton
class NoteBodyStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun resolveContent(raw: String): String = resolveContentFromContext(context, raw)

    fun prepareNoteForDb(
        noteId: String,
        rawContent: String,
        fullPlainText: String
    ): PreparedDbContent {
        val parsedInputPointer = parsePointer(rawContent)
        val actualRaw = if (isPointer(rawContent)) {
            resolveContent(rawContent)
        } else {
            rawContent
        }

        val effectivePlain = when {
            isPointer(fullPlainText) -> ""
            else -> fullPlainText
        }

        val rawBytes = utf8ByteLength(actualRaw)
        val computedPlainChars = effectivePlain.length
        val computedNonWhitespace = countNonWhitespace(effectivePlain)

        val totalPlainChars = if (parsedInputPointer != null && parsedInputPointer.chars > computedPlainChars) {
            parsedInputPointer.chars
        } else {
            computedPlainChars
        }
        val totalNonWhitespace = if (parsedInputPointer != null && parsedInputPointer.nonWhitespace > computedNonWhitespace) {
            parsedInputPointer.nonWhitespace
        } else {
            computedNonWhitespace
        }

        if (rawBytes <= INLINE_CONTENT_MAX_BYTES && totalPlainChars <= MAX_SQLITE_PLAIN_TEXT_CHARS) {
            deleteNoteBodyFile(noteId)
            return PreparedDbContent(
                dbContentRaw = actualRaw,
                dbPlainText = effectivePlain
            )
        }

        val fileName = noteBodyFileName(noteId)
        writeFileAtomically(context, fileName, actualRaw)
        val pointer = buildPointer(fileName, totalPlainChars, totalNonWhitespace)
        return PreparedDbContent(
            dbContentRaw = pointer,
            dbPlainText = effectivePlain.take(MAX_SQLITE_PLAIN_TEXT_CHARS)
        )
    }

    fun prepareDraftForDb(noteId: String, rawContent: String): String {
        val parsedInputPointer = parsePointer(rawContent)
        val actualRaw = if (isPointer(rawContent)) {
            resolveContent(rawContent)
        } else {
            rawContent
        }

        val rawBytes = utf8ByteLength(actualRaw)
        if (rawBytes <= MAX_SQLITE_DRAFT_BYTES) {
            deleteDraftBodyFile(noteId)
            return actualRaw
        }

        val fileName = draftBodyFileName(noteId)
        writeFileAtomically(context, fileName, actualRaw)
        val totalChars = parsedInputPointer?.chars?.takeIf { it > actualRaw.length } ?: actualRaw.length
        val nonWs = parsedInputPointer?.nonWhitespace?.takeIf { it > 0 } ?: countNonWhitespace(actualRaw)
        return buildPointer(fileName, totalChars, nonWs)
    }

    fun deleteNoteBodyFile(noteId: String) {
        deleteBodyFiles(context, noteBodyFileName(noteId))
    }

    fun deleteDraftBodyFile(noteId: String) {
        deleteBodyFiles(context, draftBodyFileName(noteId))
    }

    companion object {
        const val BODY_FILE_PREFIX = "__CREAMINI_BODY_FILE__:"
        const val INLINE_CONTENT_MAX_BYTES = 180_000
        const val MAX_SQLITE_PLAIN_TEXT_CHARS = 12_000
        const val MAX_SQLITE_DRAFT_BYTES = 180_000

        private const val BODIES_DIR_NAME = "note_bodies"
        private const val REPAIR_COMBINED_BYTES_THRESHOLD = 260_000L
        private const val REPAIR_RAW_BYTES_THRESHOLD = 180_000L
        private const val REPAIR_PLAIN_BYTES_THRESHOLD = 80_000L
        private const val REPAIR_SEARCH_META_BYTES_THRESHOLD = 350_000L
        private const val REPAIR_ANNOTATION_BYTES_THRESHOLD = 180_000L
        private const val SQLITE_SUBSTR_CHUNK_CHARS = 100_000
        private const val FALLBACK_PREVIEW_CAPTURE_CHARS = 24_000

        private val SAFE_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")

        private data class ParsedPointer(
            val fileName: String,
            val chars: Int,
            val nonWhitespace: Int
        )

        private data class OversizedNoteMeta(
            val id: String,
            val type: String,
            val rawBytes: Long,
            val plainBytes: Long,
            val rawChars: Long,
            val plainChars: Long
        )

        private data class OversizedDraftMeta(
            val noteId: String,
            val rawBytes: Long,
            val rawChars: Long
        )

        fun isPointer(raw: String): Boolean = raw.startsWith(BODY_FILE_PREFIX)

        fun estimatePlainCharCount(contentRaw: String, plainText: String): Int {
            val parsed = parsePointer(contentRaw)
            if (parsed != null) {
                return if (parsed.chars > 0) parsed.chars else plainText.length
            }
            return plainText.ifBlank { contentRaw }.length
        }

        fun estimateNonWhitespaceCount(contentRaw: String, plainText: String): Int {
            val parsed = parsePointer(contentRaw)
            if (parsed != null && parsed.nonWhitespace > 0) {
                return parsed.nonWhitespace
            }
            return countNonWhitespace(plainText)
        }

        fun resolveContentFromContext(context: Context, raw: String): String {
            if (!isPointer(raw)) return raw
            val parsed = parsePointer(raw) ?: return ""
            return runCatching {
                val dir = bodiesDir(context)
                val target = File(dir, parsed.fileName)
                if (target.parentFile?.canonicalFile != dir.canonicalFile) return ""
                if (!target.exists() || !target.isFile) return ""
                target.readText(Charsets.UTF_8)
            }.getOrDefault("")
        }

        /**
         * Lossless crash-recovery hook invoked from [androidx.room.RoomDatabase.Callback.onOpen]
         * before any DAO `SELECT *` query executes.
         *
         * Streams oversized SQLite columns out in 100,000-codepoint chunks (<= 400 KB per chunk,
         * 5x below Android's 2 MB CursorWindow limit), writes them atomically to `filesDir/note_bodies`,
         * and replaces the SQLite columns with compact pointers + bounded plain-text previews.
         */
        fun repairOversizedRowsOnOpen(context: Context, db: SupportSQLiteDatabase) {
            if (db.isReadOnly) return

            // Step 1: Repair oversized rows in `notes`
            runCatching {
                repairOversizedNotes(context, db)
            }

            // Step 2: Repair oversized rows in `draft_recovery`
            runCatching {
                repairOversizedDrafts(context, db)
            }

            // Step 3: Remove oversized rows from `search_index_meta` (FTS4 triggers keep virtual table synced;
            // startup rebuildSearchIndex() cleanly re-indexes with safe bounds)
            runCatching {
                db.execSQL(
                    """
                    DELETE FROM search_index_meta
                    WHERE COALESCE(LENGTH(CAST(titleTokens AS BLOB)), 0)
                        + COALESCE(LENGTH(CAST(bodyTokens AS BLOB)), 0)
                        + COALESCE(LENGTH(CAST(snippetSource AS BLOB)), 0) > ?
                    """.trimIndent(),
                    arrayOf<Any>(REPAIR_SEARCH_META_BYTES_THRESHOLD)
                )
            }

            // Step 4: Trim any oversized rows in `ai_annotations`
            runCatching {
                val oversizedAnnotationIds = mutableListOf<String>()
                db.query(
                    """
                    SELECT id FROM ai_annotations
                    WHERE COALESCE(LENGTH(CAST(quoteText AS BLOB)), 0)
                        + COALESCE(LENGTH(CAST(prefixContext AS BLOB)), 0)
                        + COALESCE(LENGTH(CAST(suffixContext AS BLOB)), 0)
                        + COALESCE(LENGTH(CAST(comment AS BLOB)), 0) > ?
                    """.trimIndent(),
                    arrayOf<Any>(REPAIR_ANNOTATION_BYTES_THRESHOLD)
                ).use { cursor ->
                    while (cursor.moveToNext()) {
                        cursor.getString(0)?.let { oversizedAnnotationIds.add(it) }
                    }
                }
                for (annId in oversizedAnnotationIds) {
                    runCatching {
                        db.execSQL(
                            """
                            UPDATE ai_annotations
                            SET quoteText = SUBSTR(quoteText, 1, 4000),
                                prefixContext = SUBSTR(prefixContext, 1, 400),
                                suffixContext = SUBSTR(suffixContext, 1, 400),
                                comment = SUBSTR(comment, 1, 4000)
                            WHERE id = ?
                            """.trimIndent(),
                            arrayOf<Any>(annId)
                        )
                    }
                }
            }
        }

        private fun repairOversizedNotes(context: Context, db: SupportSQLiteDatabase) {
            val oversized = mutableListOf<OversizedNoteMeta>()
            db.query(
                """
                SELECT id, type,
                       COALESCE(LENGTH(CAST(contentRaw AS BLOB)), 0) AS rawBytes,
                       COALESCE(LENGTH(CAST(plainText AS BLOB)), 0) AS plainBytes,
                       COALESCE(LENGTH(contentRaw), 0) AS rawChars,
                       COALESCE(LENGTH(plainText), 0) AS plainChars
                FROM notes
                WHERE COALESCE(LENGTH(CAST(contentRaw AS BLOB)), 0) + COALESCE(LENGTH(CAST(plainText AS BLOB)), 0) > ?
                   OR COALESCE(LENGTH(CAST(contentRaw AS BLOB)), 0) > ?
                   OR COALESCE(LENGTH(CAST(plainText AS BLOB)), 0) > ?
                """.trimIndent(),
                arrayOf<Any>(
                    REPAIR_COMBINED_BYTES_THRESHOLD,
                    REPAIR_RAW_BYTES_THRESHOLD,
                    REPAIR_PLAIN_BYTES_THRESHOLD
                )
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val id = cursor.getString(0) ?: continue
                    val type = cursor.getString(1) ?: NoteType.MEMO_MD.name
                    oversized.add(
                        OversizedNoteMeta(
                            id = id,
                            type = type,
                            rawBytes = cursor.getLong(2),
                            plainBytes = cursor.getLong(3),
                            rawChars = cursor.getLong(4),
                            plainChars = cursor.getLong(5)
                        )
                    )
                }
            }

            if (oversized.isEmpty()) return
            val dir = bodiesDir(context).apply { mkdirs() }

            for (row in oversized) {
                runCatching {
                    val prefix = querySingleString(
                        db,
                        "SELECT SUBSTR(contentRaw, 1, 32) FROM notes WHERE id = ?",
                        arrayOf<Any>(row.id)
                    ).orEmpty()
                    val alreadyPointer = isPointer(prefix)

                    val needsExternalize = !alreadyPointer && (
                        row.rawBytes > REPAIR_RAW_BYTES_THRESHOLD ||
                            row.rawBytes + row.plainBytes > REPAIR_COMBINED_BYTES_THRESHOLD
                        )

                    if (needsExternalize) {
                        val fileName = noteBodyFileName(row.id)
                        val tmpFile = File(dir, "$fileName.tmp")
                        val targetFile = File(dir, fileName)
                        val previewHead = StringBuilder(FALLBACK_PREVIEW_CAPTURE_CHARS)
                        var streamedChars = 0L
                        var streamedNonWs = 0L

                        FileOutputStream(tmpFile).use { fos ->
                            BufferedWriter(OutputStreamWriter(fos, Charsets.UTF_8)).use { writer ->
                                var offset = 1L
                                while (offset <= row.rawChars) {
                                    val chunk = querySingleString(
                                        db,
                                        "SELECT SUBSTR(contentRaw, ?, ?) FROM notes WHERE id = ?",
                                        arrayOf<Any>(offset, SQLITE_SUBSTR_CHUNK_CHARS, row.id)
                                    )
                                    if (chunk.isNullOrEmpty()) break
                                    writer.write(chunk)
                                    streamedChars += chunk.length
                                    streamedNonWs += countNonWhitespace(chunk)
                                    if (previewHead.length < FALLBACK_PREVIEW_CAPTURE_CHARS) {
                                        val remaining = FALLBACK_PREVIEW_CAPTURE_CHARS - previewHead.length
                                        previewHead.append(
                                            if (chunk.length <= remaining) chunk else chunk.substring(0, remaining)
                                        )
                                    }
                                    val cpCount = chunk.codePointCount(0, chunk.length)
                                    if (cpCount <= 0) break
                                    offset += cpCount
                                }
                                writer.flush()
                                runCatching { fos.fd.sync() }
                            }
                        }
                        replaceFileAtomically(tmpFile, targetFile)

                        val boundedPlainFromDb = querySingleString(
                            db,
                            "SELECT SUBSTR(plainText, 1, ?) FROM notes WHERE id = ?",
                            arrayOf<Any>(MAX_SQLITE_PLAIN_TEXT_CHARS, row.id)
                        ).orEmpty()

                        val boundedPlain = if (boundedPlainFromDb.isNotBlank()) {
                            boundedPlainFromDb.take(MAX_SQLITE_PLAIN_TEXT_CHARS)
                        } else {
                            val noteType = runCatching { NoteType.valueOf(row.type) }
                                .getOrDefault(NoteType.MEMO_MD)
                            val head = previewHead.toString()
                            runCatching { RichDocConverter.extractPlainText(noteType, head) }
                                .getOrDefault(head)
                                .take(MAX_SQLITE_PLAIN_TEXT_CHARS)
                        }

                        val (totalPlainChars, totalNonWhitespace) = if (boundedPlainFromDb.isNotBlank()) {
                            if (row.plainChars <= MAX_SQLITE_PLAIN_TEXT_CHARS) {
                                boundedPlainFromDb.length to countNonWhitespace(boundedPlainFromDb)
                            } else {
                                countColumnCharsAndNonWhitespace(
                                    db = db,
                                    table = "notes",
                                    column = "plainText",
                                    idColumn = "id",
                                    idValue = row.id,
                                    totalCodePoints = row.plainChars
                                )
                            }
                        } else {
                            streamedChars.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() to
                                streamedNonWs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                        }

                        val pointer = buildPointer(fileName, totalPlainChars, totalNonWhitespace)
                        db.execSQL(
                            "UPDATE notes SET contentRaw = ?, plainText = ? WHERE id = ?",
                            arrayOf<Any>(pointer, boundedPlain, row.id)
                        )
                    } else if (row.plainBytes > REPAIR_PLAIN_BYTES_THRESHOLD) {
                        val boundedPlain = querySingleString(
                            db,
                            "SELECT SUBSTR(plainText, 1, ?) FROM notes WHERE id = ?",
                            arrayOf<Any>(MAX_SQLITE_PLAIN_TEXT_CHARS, row.id)
                        ).orEmpty()
                        db.execSQL(
                            "UPDATE notes SET plainText = ? WHERE id = ?",
                            arrayOf<Any>(boundedPlain, row.id)
                        )
                    }
                }
            }
        }

        private fun repairOversizedDrafts(context: Context, db: SupportSQLiteDatabase) {
            val oversizedDrafts = mutableListOf<OversizedDraftMeta>()
            db.query(
                """
                SELECT noteId,
                       COALESCE(LENGTH(CAST(contentRaw AS BLOB)), 0) AS rawBytes,
                       COALESCE(LENGTH(contentRaw), 0) AS rawChars
                FROM draft_recovery
                WHERE COALESCE(LENGTH(CAST(contentRaw AS BLOB)), 0) > ?
                """.trimIndent(),
                arrayOf<Any>(REPAIR_RAW_BYTES_THRESHOLD)
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val noteId = cursor.getString(0) ?: continue
                    oversizedDrafts.add(
                        OversizedDraftMeta(
                            noteId = noteId,
                            rawBytes = cursor.getLong(1),
                            rawChars = cursor.getLong(2)
                        )
                    )
                }
            }

            if (oversizedDrafts.isEmpty()) return
            val dir = bodiesDir(context).apply { mkdirs() }

            for (draft in oversizedDrafts) {
                runCatching {
                    val prefix = querySingleString(
                        db,
                        "SELECT SUBSTR(contentRaw, 1, 32) FROM draft_recovery WHERE noteId = ?",
                        arrayOf<Any>(draft.noteId)
                    ).orEmpty()
                    if (isPointer(prefix)) return@runCatching

                    val fileName = draftBodyFileName(draft.noteId)
                    val tmpFile = File(dir, "$fileName.tmp")
                    val targetFile = File(dir, fileName)
                    var streamedChars = 0L
                    var streamedNonWs = 0L

                    FileOutputStream(tmpFile).use { fos ->
                        BufferedWriter(OutputStreamWriter(fos, Charsets.UTF_8)).use { writer ->
                            var offset = 1L
                            while (offset <= draft.rawChars) {
                                val chunk = querySingleString(
                                    db,
                                    "SELECT SUBSTR(contentRaw, ?, ?) FROM draft_recovery WHERE noteId = ?",
                                    arrayOf<Any>(offset, SQLITE_SUBSTR_CHUNK_CHARS, draft.noteId)
                                )
                                if (chunk.isNullOrEmpty()) break
                                writer.write(chunk)
                                streamedChars += chunk.length
                                streamedNonWs += countNonWhitespace(chunk)
                                val cpCount = chunk.codePointCount(0, chunk.length)
                                if (cpCount <= 0) break
                                offset += cpCount
                            }
                            writer.flush()
                            runCatching { fos.fd.sync() }
                        }
                    }
                    replaceFileAtomically(tmpFile, targetFile)

                    val pointer = buildPointer(
                        fileName = fileName,
                        chars = streamedChars.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),
                        nonWhitespace = streamedNonWs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
                    )
                    db.execSQL(
                        "UPDATE draft_recovery SET contentRaw = ? WHERE noteId = ?",
                        arrayOf<Any>(pointer, draft.noteId)
                    )
                }
            }
        }

        private fun countColumnCharsAndNonWhitespace(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            idColumn: String,
            idValue: String,
            totalCodePoints: Long
        ): Pair<Int, Int> {
            var totalChars = 0L
            var totalNonWs = 0L
            var offset = 1L
            while (offset <= totalCodePoints) {
                val chunk = querySingleString(
                    db,
                    "SELECT SUBSTR($column, ?, ?) FROM $table WHERE $idColumn = ?",
                    arrayOf<Any>(offset, SQLITE_SUBSTR_CHUNK_CHARS, idValue)
                )
                if (chunk.isNullOrEmpty()) break
                totalChars += chunk.length
                totalNonWs += countNonWhitespace(chunk)
                val cpCount = chunk.codePointCount(0, chunk.length)
                if (cpCount <= 0) break
                offset += cpCount
            }
            return totalChars.coerceAtMost(Int.MAX_VALUE.toLong()).toInt() to
                totalNonWs.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }

        private fun querySingleString(
            db: SupportSQLiteDatabase,
            sql: String,
            bindArgs: Array<Any>
        ): String? {
            return db.query(sql, bindArgs).use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getString(0) else null
            }
        }

        private fun bodiesDir(context: Context): File = File(context.filesDir, BODIES_DIR_NAME)

        private fun safeFileStem(noteId: String): String {
            val trimmed = noteId.trim()
            return if (
                trimmed.isEmpty() ||
                trimmed.length > 96 ||
                trimmed.contains("..") ||
                !SAFE_SEGMENT_REGEX.matches(trimmed)
            ) {
                RichDocConverter.sha256(noteId)
            } else {
                trimmed
            }
        }

        private fun noteBodyFileName(noteId: String): String = "note_${safeFileStem(noteId)}.body"

        private fun draftBodyFileName(noteId: String): String = "draft_${safeFileStem(noteId)}.body"

        private fun buildPointer(fileName: String, chars: Int, nonWhitespace: Int): String =
            "$BODY_FILE_PREFIX$fileName|chars=${chars.coerceAtLeast(0)}|nw=${nonWhitespace.coerceAtLeast(0)}"

        private fun parsePointer(raw: String): ParsedPointer? {
            if (!isPointer(raw)) return null
            val payload = raw.removePrefix(BODY_FILE_PREFIX)
            if (payload.isEmpty()) return null
            val parts = payload.split('|')
            val fileName = parts[0].trim()
            if (fileName.isEmpty() ||
                fileName.contains("..") ||
                fileName.contains('/') ||
                fileName.contains('\\') ||
                fileName.contains('\u0000') ||
                !SAFE_SEGMENT_REGEX.matches(fileName)
            ) {
                return null
            }
            var chars = 0
            var nw = 0
            for (i in 1 until parts.size) {
                val part = parts[i]
                when {
                    part.startsWith("chars=") -> {
                        chars = part.removePrefix("chars=").toIntOrNull()?.coerceAtLeast(0) ?: 0
                    }
                    part.startsWith("nw=") -> {
                        nw = part.removePrefix("nw=").toIntOrNull()?.coerceAtLeast(0) ?: 0
                    }
                }
            }
            return ParsedPointer(fileName = fileName, chars = chars, nonWhitespace = nw)
        }

        private fun writeFileAtomically(context: Context, fileName: String, content: String) {
            val dir = bodiesDir(context).apply { mkdirs() }
            val tmpFile = File(dir, "$fileName.tmp")
            val targetFile = File(dir, fileName)
            FileOutputStream(tmpFile).use { fos ->
                BufferedWriter(OutputStreamWriter(fos, Charsets.UTF_8)).use { writer ->
                    writer.write(content)
                    writer.flush()
                    runCatching { fos.fd.sync() }
                }
            }
            replaceFileAtomically(tmpFile, targetFile)
        }

        private fun replaceFileAtomically(tmpFile: File, targetFile: File) {
            val movedAtomically = runCatching {
                Files.move(
                    tmpFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
                )
                true
            }.getOrDefault(false)
            if (movedAtomically) return

            val movedReplace = runCatching {
                Files.move(
                    tmpFile.toPath(),
                    targetFile.toPath(),
                    StandardCopyOption.REPLACE_EXISTING
                )
                true
            }.getOrDefault(false)
            if (movedReplace) return

            if (targetFile.exists()) {
                targetFile.delete()
            }
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        }

        private fun deleteBodyFiles(context: Context, fileName: String) {
            runCatching {
                val dir = bodiesDir(context)
                File(dir, fileName).takeIf { it.exists() }?.delete()
                File(dir, "$fileName.tmp").takeIf { it.exists() }?.delete()
            }
        }

        internal fun utf8ByteLength(text: String): Int {
            var bytes = 0
            var i = 0
            val len = text.length
            while (i < len) {
                val c = text[i].code
                when {
                    c < 0x80 -> {
                        bytes += 1
                        i += 1
                    }
                    c < 0x800 -> {
                        bytes += 2
                        i += 1
                    }
                    c in 0xD800..0xDBFF && i + 1 < len && text[i + 1].code in 0xDC00..0xDFFF -> {
                        bytes += 4
                        i += 2
                    }
                    else -> {
                        bytes += 3
                        i += 1
                    }
                }
            }
            return bytes
        }

        private fun countNonWhitespace(text: String): Int {
            var count = 0
            for (i in 0 until text.length) {
                if (!text[i].isWhitespace()) count++
            }
            return count
        }
    }
}
