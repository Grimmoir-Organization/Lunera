package org.grimmoir.lunera
object LocalLyricsTiming {
    private val timestampPattern = Regex("(?m)^\\s*\\[\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?]")
    fun hasTimestamps(text: String): Boolean = timestampPattern.containsMatchIn(text)
    fun cleanPlainText(text: String): String = text.lines().mapNotNull { line ->
        val trimmed = line.trim()
        when {
            trimmed.matches(Regex("(?i)^\\d+\\s+contributors?$")) -> null
            trimmed.matches(Regex("(?i)^(you might also like|\\d+embed|embed)$")) -> null
            trimmed.matches(Regex("(?i)^\\d+\\s+contributors?.*lyrics.*")) ->
                Regex("(?i)lyrics").find(trimmed)?.let { trimmed.substring(it.range.last + 1).trim().takeIf(String::isNotEmpty) }
            else -> line
        }
    }.joinToString("\n").trim()

    fun timestamp(milliseconds: Long): String {
        val time = milliseconds.coerceAtLeast(0)
        return "[%02d:%02d.%02d]".format(java.util.Locale.US, time / 60000, time / 1000 % 60, time / 10 % 100)
    }
    fun stamp(line: String, milliseconds: Long): String = timestamp(milliseconds) + line.replace(Regex("^(?:\\[\\d+:\\d+(?:[.,]\\d+)?])+"), "")
    fun normalize(text: String): String {
        val clean = text.removePrefix("\uFEFF").replace("\r\n", "\n")
        if (!clean.contains("-->")) return if (hasTimestamps(clean)) clean else cleanPlainText(clean)
        val cue = Regex("(?:(\\d{1,3}):)?(\\d{2}):(\\d{2})[.,](\\d{1,3})\\s*-->")
        val output = mutableListOf<String>()
        var active: Long? = null
        for (line in clean.lines()) {
            val match = cue.find(line)
            when {
                match != null -> {
                    val parts = match.groupValues
                    active = ((parts[1].toLongOrNull() ?: 0) * 3600 + parts[2].toLong() * 60 + parts[3].toLong()) * 1000 + parts[4].padEnd(3, '0').take(3).toLong()
                }
                line.isBlank() -> active = null
                active != null -> output += timestamp(active) + line.replace(Regex("<[^>]*>"), "").trim()
            }
        }
        return output.joinToString("\n").ifBlank { clean }
    }
}
