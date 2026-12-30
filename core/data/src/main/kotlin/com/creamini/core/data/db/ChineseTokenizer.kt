package com.creamini.core.data.db

/**
 * Splits CJK character runs into unigrams + bigrams while keeping ASCII/alphanumeric words intact
 * so SQLite FTS5 unicode61 matches arbitrary 1-2+ Chinese character substrings reliably.
 */
object ChineseTokenizer {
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
     * Converts a user search query into an FTS5 MATCH expression compatible with [tokenizeForIndex].
     */
    fun buildFtsQuery(userQuery: String): String {
        val trimmed = userQuery.trim()
        if (trimmed.isEmpty()) return ""
        val tokens = mutableListOf<String>()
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
            val clean = latinRun.toString().lowercase().replace("\"", "")
            if (clean.isNotEmpty()) {
                tokens.add("\"$clean\"*")
            }
            latinRun.setLength(0)
        }

        for (ch in trimmed) {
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
        return tokens.joinToString(" AND ")
    }
}
