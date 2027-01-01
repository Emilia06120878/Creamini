package com.creamini.core.data.db

/**
 * Splits CJK character runs into unigrams + bigrams while keeping ASCII/alphanumeric words intact
 * so SQLite FTS4 matches arbitrary 1-2+ Chinese character substrings and ASCII prefixes reliably.
 */
object ChineseTokenizer {
    private val FTS4_RESERVED_OPERATORS = setOf("and", "or", "not", "near")

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x4E00..0x9FFF) ||
            (code in 0x3400..0x4DBF) ||
            (code in 0xF900..0xFAFF) ||
            (code in 0x3040..0x30FF) ||
            (code in 0xAC00..0xD7AF)
    }

    fun tokenizeForIndex(raw: String): String {
        if (raw.isBlank()) return ""
        val sb = StringBuilder(raw.length * 2)
        val cjkRun = StringBuilder()
        val latinRun = StringBuilder()

        fun flushCjk() {
            if (cjkRun.isEmpty()) return
            val s = cjkRun.toString()
            for (i in s.indices) {
                if (sb.isNotEmpty()) sb.append(' ')
                sb.append(s[i])
                if (i + 1 < s.length) {
                    sb.append(' ').append(s[i]).append(s[i + 1])
                }
            }
            cjkRun.setLength(0)
        }

        fun flushLatin() {
            if (latinRun.isEmpty()) return
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(latinRun.toString().lowercase())
            latinRun.setLength(0)
        }

        for (ch in raw) {
            when {
                isCjk(ch) -> {
                    flushLatin()
                    cjkRun.append(ch)
                }
                ch.isLetterOrDigit() || ch == '_' -> {
                    flushCjk()
                    latinRun.append(ch)
                }
                else -> {
                    flushCjk()
                    flushLatin()
                }
            }
        }
        flushCjk()
        flushLatin()
        return sb.toString()
    }

    /**
     * Converts a user search query into a 100% valid SQLite **FTS4** MATCH expression compatible
     * with [tokenizeForIndex].
     *
     * Important SQLite FTS4 rules respected here:
     * - Prefix wildcards MUST be unquoted (`kotlin*`, NOT `"kotlin"*` which is FTS5-only and throws
     *   `SQLiteException: malformed MATCH expression` on FTS4!).
     * - Underscores and punctuation are stripped/split so we never emit invalid `_*` tokens.
     * - Reserved FTS4 operators (`AND`, `OR`, `NOT`, `NEAR`) are safely emitted in lowercase prefix
     *   form without breaking query parsing.
     */
    fun buildFtsQuery(userQuery: String): String {
        val trimmed = userQuery.trim()
        if (trimmed.isEmpty()) return ""
        val tokens = LinkedHashSet<String>()
        val cjkRun = StringBuilder()
        val latinRun = StringBuilder()

        fun flushCjk() {
            if (cjkRun.isEmpty()) return
            val s = cjkRun.toString()
            if (s.length == 1) {
                tokens.add("\"$s\"")
            } else {
                for (i in 0 until s.length - 1) {
                    tokens.add("\"${s[i]}${s[i + 1]}\"")
                }
            }
            cjkRun.setLength(0)
        }

        fun flushLatin() {
            if (latinRun.isEmpty()) return
            val clean = latinRun.toString()
                .lowercase()
                .filter { it.isLetterOrDigit() }
            if (clean.isNotEmpty()) {
                // In SQLite FTS4, unquoted lowercase `token*` is valid even for words like
                // `and*` / `or*` / `not*` / `near*` (FTS4 operators are strictly uppercase),
                // and for exact reserved-word safety we keep them lowercase with prefix `*`.
                if (clean in FTS4_RESERVED_OPERATORS) {
                    tokens.add("\"$clean\"")
                } else {
                    tokens.add("$clean*")
                }
            }
            latinRun.setLength(0)
        }

        for (ch in trimmed) {
            when {
                isCjk(ch) -> {
                    flushLatin()
                    cjkRun.append(ch)
                }
                ch.isLetterOrDigit() -> {
                    flushCjk()
                    latinRun.append(ch)
                }
                else -> {
                    flushCjk()
                    flushLatin()
                }
            }
        }
        flushCjk()
        flushLatin()
        return tokens.joinToString(" AND ")
    }
}
