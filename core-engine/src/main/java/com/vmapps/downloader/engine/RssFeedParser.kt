package com.vmapps.downloader.engine

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader

data class FeedEntry(
    val title: String,
    val link: String,
    val pubDate: String = ""
)

object RssFeedParser {
    fun parse(xml: String): List<FeedEntry> = runCatching {
        val parser = XmlPullParserFactory.newInstance().newPullParser()
        parser.setInput(StringReader(xml))

        val items = mutableListOf<FeedEntry>()
        var insideItem = false
        var tag = ""
        var title = ""
        var link = ""
        var pubDate = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name.lowercase()
                    if (tag == "item" || tag == "entry") {
                        insideItem = true
                        title = ""
                        link = ""
                        pubDate = ""
                    } else if (insideItem && tag == "enclosure") {
                        val encUrl = parser.getAttributeValue(null, "url").orEmpty()
                        if (encUrl.isNotBlank()) link = encUrl
                    }
                }
                XmlPullParser.TEXT -> if (insideItem) {
                    val text = parser.text.orEmpty().trim()
                    if (text.isNotEmpty()) {
                        when (tag) {
                            "title" -> title += text
                            "link" -> if (link.isBlank()) link = text
                            "pubdate", "updated" -> pubDate = text
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    val endTag = parser.name.lowercase()
                    if (endTag == "item" || endTag == "entry") {
                        if (title.isNotBlank() && link.isNotBlank()) {
                            items.add(FeedEntry(title = title.trim(), link = link.trim(), pubDate = pubDate.trim()))
                        }
                        insideItem = false
                    }
                    tag = ""
                }
            }
            event = parser.next()
        }
        items
    }.getOrDefault(emptyList())
}
