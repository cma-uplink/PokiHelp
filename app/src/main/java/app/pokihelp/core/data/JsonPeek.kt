package app.pokihelp.core.data

import java.io.InputStream
import java.io.InputStreamReader
import java.io.Reader
import java.io.StringReader

/**
 * The whole-number value of [key] in the top-level object of the JSON in [input], or null when it is not there or is not a
 * plain whole number. A single pass that only tracks nesting and strings, so it costs a few milliseconds where a full parse of
 * champions.json costs hundreds: the loaders read each copy's version this way and fully parse only the copy that wins.
 * A null answer never decides anything: callers fall back to a full parse. Closes [input].
 */
internal fun peekTopLevelLong(input: InputStream, key: String): Long? = peekTopLevelLong(InputStreamReader(input, Charsets.UTF_8), key)

/** [peekTopLevelLong] for text already read (the meta files). */
internal fun peekTopLevelLong(text: String, key: String): Long? = peekTopLevelLong(StringReader(text), key)

private fun peekTopLevelLong(input: Reader, key: String): Long? = input.use { reader ->
    val buf = CharArray(16 * 1024)
    var depth = 0
    var inString = false
    var escaped = false
    var matched = 0 // chars of [key] matched so far in the current string; -1 once it can no longer match
    var keyClosed = false // a top-level string equal to [key] just ended: a ':' next makes it the key
    var number: StringBuilder? = null // the value's text while it is being read
    while (true) {
        val n = reader.read(buf)
        if (n < 0) break
        for (i in 0 until n) {
            val c = buf[i]
            val sb = number
            if (sb != null) {
                when {
                    sb.isEmpty() && (c == ' ' || c == '\t' || c == '\n' || c == '\r') -> Unit
                    c in '0'..'9' || (c == '-' && sb.isEmpty()) -> sb.append(c)
                    c == ',' || c == '}' || c == ' ' || c == '\t' || c == '\n' || c == '\r' -> return@use sb.toString().toLongOrNull()
                    else -> return@use null // a string, a fraction, an exponent or broken JSON: let the full parse decide
                }
                continue
            }
            if (inString) {
                when {
                    escaped -> { escaped = false; matched = -1 } // an escaped key never matches: the full parse still would
                    c == '\\' -> escaped = true
                    c == '"' -> { inString = false; keyClosed = depth == 1 && matched == key.length }
                    matched >= 0 -> matched = if (matched < key.length && key[matched] == c) matched + 1 else -1
                }
                continue
            }
            when (c) {
                '"' -> { inString = true; matched = 0; keyClosed = false }
                ':' -> { if (keyClosed) number = StringBuilder(); keyClosed = false }
                '{', '[' -> { depth++; keyClosed = false }
                '}', ']' -> { depth--; keyClosed = false }
                ' ', '\t', '\n', '\r' -> Unit
                else -> keyClosed = false
            }
        }
    }
    number?.toString()?.toLongOrNull()
}
