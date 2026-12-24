package com.pampatv.player.data.parser

import com.pampatv.player.data.local.EpgProgramEntity
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

object XmltvParser {
    private val dateFormats = listOf(
        SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US),
        SimpleDateFormat("yyyyMMddHHmmss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }
    )

    fun parse(xmlContent: String): List<EpgProgramEntity> {
        val programs = mutableListOf<EpgProgramEntity>()
        val factory = XmlPullParserFactory.newInstance().apply {
            isNamespaceAware = false
            setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xmlContent))

        var currentChannel: String? = null
        var currentStart: Long? = null
        var currentEnd: Long? = null
        var currentTitle = ""
        var currentDesc = ""
        var currentCategory: String? = null
        var activeTag: String? = null
        var idx = 0

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    activeTag = parser.name.lowercase()
                    if (activeTag == "programme") {
                        currentChannel = parser.getAttributeValue(null, "channel")
                        currentStart = parseDate(parser.getAttributeValue(null, "start"))
                        currentEnd = parseDate(parser.getAttributeValue(null, "stop"))
                        currentTitle = ""
                        currentDesc = ""
                        currentCategory = null
                    }
                }
                XmlPullParser.TEXT -> {
                    val text = parser.text?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        when (activeTag) {
                            "title" -> currentTitle += text
                            "desc" -> currentDesc += text
                            "category" -> currentCategory = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name.equals("programme", true)) {
                        val ch = currentChannel
                        val s = currentStart
                        val e = currentEnd
                        if (!ch.isNullOrBlank() && s != null && e != null) {
                            programs.add(
                                EpgProgramEntity(
                                    id = "epg_${idx++}_$ch",
                                    channelId = ch.trim(),
                                    title = currentTitle.ifBlank { "Programa" },
                                    description = currentDesc,
                                    startMs = s,
                                    endMs = e,
                                    category = currentCategory
                                )
                            )
                        }
                        currentChannel = null
                        currentStart = null
                        currentEnd = null
                    }
                    activeTag = null
                }
            }
            event = parser.next()
        }
        return programs
    }

    private fun parseDate(raw: String?): Long? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
        for (fmt in dateFormats) {
            runCatching { return fmt.parse(cleaned)?.time }
        }
        return null
    }
}
