package dev.velatv.app.data

import dev.velatv.app.model.EpgProgramme
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserException
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Streaming XMLTV parser. Only keeps programme entries; ignores channel metadata.
 */
object XmltvParser {

    @Throws(XmlPullParserException::class)
    fun parse(input: InputStream): List<EpgProgramme> {
        val parser = android.util.Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(input, null)

        val out = mutableListOf<EpgProgramme>()
        var current: MutableProgramme? = null
        var event = parser.eventType

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "programme" -> current = MutableProgramme(
                        channelId = parser.getAttributeValue(null, "channel").orEmpty(),
                        start = parseXmltvTime(parser.getAttributeValue(null, "start")),
                        end = parseXmltvTime(parser.getAttributeValue(null, "stop")),
                    )

                    "title" -> current?.let { it.title = parser.nextText().trim() }
                    "desc" -> current?.let { it.description = parser.nextText().trim() }
                }

                XmlPullParser.END_TAG -> if (parser.name == "programme") {
                    current?.let {
                        if (it.channelId.isNotEmpty() && it.start > 0L && it.end > it.start) {
                            out += EpgProgramme(
                                channelId = it.channelId,
                                title = it.title.ifBlank { "Untitled" },
                                startUtcMillis = it.start,
                                endUtcMillis = it.end,
                                description = it.description.takeIf { d -> d.isNotBlank() },
                            )
                        }
                    }
                    current = null
                }
            }
            event = parser.next()
        }
        return out
    }

    private fun parseXmltvTime(raw: String?): Long {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return 0L
        val patterns = listOf("yyyyMMddHHmmss Z", "yyyyMMddHHmmssZ", "yyyyMMddHHmmss")
        for (pattern in patterns) {
            try {
                val format = SimpleDateFormat(pattern, Locale.US)
                format.timeZone = if (pattern.endsWith("Z")) TimeZone.getTimeZone("UTC") else TimeZone.getTimeZone("UTC")
                val parsed = format.parse(text)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
                // try next pattern
            }
        }
        return 0L
    }

    private class MutableProgramme(
        val channelId: String,
        val start: Long,
        val end: Long,
        var title: String = "",
        var description: String = "",
    )
}
