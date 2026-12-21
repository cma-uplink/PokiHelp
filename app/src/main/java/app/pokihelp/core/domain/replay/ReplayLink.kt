package app.pokihelp.core.domain.replay

private const val REPLAY_HOST = "replay.pokemonshowdown.com"
private val ID = Regex("[a-z0-9]+-[0-9]+(-[a-z0-9]+pw)?")

/** The replay id in [text] (a pasted or shared link, with or without https, .json, .log or a query); null otherwise.
 *  Host must be exactly replay.pokemonshowdown.com; id = [a-z0-9]+-[0-9]+ with an optional -[a-z0-9]+pw suffix. */
fun replayIdOf(text: String): String? = text.split(Regex("\\s+")).firstNotNullOfOrNull { token ->
    val rest = token.trimStart('<', '"', '\'', '(').trimEnd('>', '"', '\'', ')', '.', ',', ';', ':', '!', '?').replaceFirst(Regex("^https?://", RegexOption.IGNORE_CASE), "")
    val host = rest.substringBefore('/')
    // Exact host: "replay.pokemonshowdown.com.evil.com", a port or user info ("...@evil.com") all fail here.
    if (!host.equals(REPLAY_HOST, ignoreCase = true) || '/' !in rest) return@firstNotNullOfOrNull null
    val id = rest.substringAfter('/').substringBefore('?').substringBefore('#').trimEnd('/').removeSuffix(".json").removeSuffix(".log")
    id.takeIf { ID.matches(it) }
}

/** [id] without a private replay's -{password}pw suffix: the id Showdown's JSON carries, which keeps the password apart. */
fun replayBareId(id: String): String = id.replace(Regex("-[a-z0-9]+pw$"), "")

fun replayJsonUrl(id: String): String = "https://replay.pokemonshowdown.com/$id.json"
