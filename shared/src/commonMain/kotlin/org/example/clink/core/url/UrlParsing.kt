package org.example.clink.core.url

private val UrlCandidate = Regex("""(?i)https?://\S+""")
private const val TrailingPunctuation = ".,;:!?)]}'\""

/** First http(s) URL in [text] that has a domain, with trailing punctuation trimmed. Null if there is none. */
internal fun firstUrlIn(text: String): String? =
    UrlCandidate.findAll(text)
        .map { m -> m.value.trimEnd { it in TrailingPunctuation } }
        .firstOrNull { domainOf(it) != null }

/** Host of an http(s) [url] without userinfo, port or a leading "www.". Null if that leaves nothing. */
internal fun domainOf(url: String): String? {
    val host = url.substringAfter("://").substringBefore('/').substringBefore('?')
        .substringBefore('#').substringAfterLast('@').substringBefore(':')
    val domain = if (host.startsWith("www.", ignoreCase = true)) host.drop(4) else host
    return domain.ifBlank { null }
}
