package app.pokihelp.feature.teams.share

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.feature.teams.ImportResult
import app.pokihelp.feature.teams.formatShowdownTeam
import app.pokihelp.feature.teams.parseShowdownTeam
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

/** Marks a PokiHelp team code: version 1 is raw-Deflate Showdown text, base64url without padding. */
const val TEAM_CODE_PREFIX = "PKH1:"

/** A scanned code can't make us unpack more than this (a tiny code can inflate to a huge text). */
private const val MAX_TEXT_BYTES = 64 * 1024

/** The Showdown text a team code carries: "=== [] name ===" (the "[]" keeps a name with "]" whole) and the sets. */
internal fun teamCodeText(team: Team, data: GameData): String =
    "=== [] ${team.name.replace('\n', ' ').trim()} ===\n" + formatShowdownTeam(team, data)

/** The compact string the QR code holds. */
fun encodeTeamCode(team: Team, data: GameData): String {
    val input = teamCodeText(team, data).toByteArray(Charsets.UTF_8)
    val deflater = Deflater(Deflater.BEST_COMPRESSION, true)
    try {
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!deflater.finished()) out.write(buf, 0, deflater.deflate(buf))
        return TEAM_CODE_PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(out.toByteArray())
    } finally {
        deflater.end()
    }
}

/** Showdown text from a scanned code: a [TEAM_CODE_PREFIX] code unpacked, anything else as it is. Null for a broken PokiHelp code. */
fun decodeTeamCode(code: String): String? {
    val trimmed = code.trim()
    if (!trimmed.startsWith(TEAM_CODE_PREFIX)) return trimmed
    val bytes = try { Base64.getUrlDecoder().decode(trimmed.removePrefix(TEAM_CODE_PREFIX)) } catch (e: IllegalArgumentException) { return null }
    val inflater = Inflater(true)
    try {
        inflater.setInput(bytes + 0) // raw inflate may want one byte past the stream
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        while (!inflater.finished()) {
            val n = inflater.inflate(buf)
            if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) return null
            out.write(buf, 0, n)
            if (out.size() > MAX_TEXT_BYTES) return null
        }
        return out.toString(Charsets.UTF_8.name())
    } catch (e: DataFormatException) {
        return null
    } finally {
        inflater.end()
    }
}

/** A scanned code as a team, or null when it holds no Pokémon we know. */
fun scanTeam(code: String, data: GameData): ImportResult? =
    decodeTeamCode(code)?.let { parseShowdownTeam(it, data) }?.takeIf { it.slots.isNotEmpty() }
