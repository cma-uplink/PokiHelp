package app.pokihelp.core.data.meta

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** One Mystery Gift code every player can use once. [start] and [end] are days (yyyy-MM-dd); [over]: ended, though no page gives the day. */
@Serializable
data class GiftCode(val code: String, val reward: String, val start: String? = null, val end: String? = null, val over: Boolean = false) {
    val startDay: LocalDate? get() = start?.let(LocalDate::parse)
    val endDay: LocalDate? get() = end?.let(LocalDate::parse)

    /** The last day still counts: the hour a code ends is not known. */
    fun activeOn(today: LocalDate): Boolean = !over && endDay?.isBefore(today) != true
}

/** codes.json: made every hour from public pages, a code only when two of them name it (data-pipeline/src/meta/codes.ts). */
@Serializable
data class CodeFile(val schema: Int, val version: Long, val generatedAt: String, val codes: List<GiftCode>)

fun parseCodeFile(text: String): CodeFile = GameJson.decodeFromString(CodeFile.serializer(), text)

private val CODE = Regex("[A-Z0-9]{6,20}")

/** Problems that make a downloaded file unusable; empty = fine. */
fun codeProblems(f: CodeFile): List<String> {
    val p = mutableListOf<String>()
    if (f.schema != META_SCHEMA) p += "unsupported schema ${f.schema}"
    if (f.codes.isEmpty()) p += "no codes"
    if (f.codes.distinctBy { it.code }.size != f.codes.size) p += "a code twice"
    f.codes.forEach { c ->
        if (!CODE.matches(c.code) || c.reward.isBlank() || c.reward.length > 80) p += "${c.code}: bad code or reward"
        if (listOfNotNull(c.start, c.end).any { d -> runCatching { LocalDate.parse(d) }.isFailure }) p += "${c.code}: a bad date"
    }
    return p
}
