package com.topikvideo.app.data.torznab

import com.topikvideo.app.data.DataError
import java.io.InputStream
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler

/** SAX-разбор Torznab RSS (работает и на Android, и в JVM-тестах). */
object TorznabXmlParser {

    fun parse(input: InputStream): List<TorznabItem> {
        val handler = Handler()
        SAXParserFactory.newInstance().newSAXParser().parse(InputSource(input), handler)
        return handler.items
    }

    private class Handler : DefaultHandler() {
        val items = mutableListOf<TorznabItem>()
        private var current: TorznabItem? = null
        private val text = StringBuilder()

        override fun startElement(uri: String?, localName: String?, qName: String?, attributes: Attributes) {
            text.setLength(0)
            val tag = tagName(localName, qName)
            if (tag == "error") {
                throw DataError.Torznab(attributes.getValue("description") ?: "код ${attributes.getValue("code")}")
            }
            if (tag == "item") {
                current = TorznabItem(title = "")
                return
            }
            val item = current ?: return
            current = when (tag) {
                "enclosure" -> item.copy(
                    enclosureUrl = attributes.getValue("url"),
                    sizeBytes = item.sizeBytes ?: positive(attributes.getValue("length")),
                )
                "attr" -> applyAttr(item, attributes.getValue("name"), attributes.getValue("value"))
                else -> item
            }
        }

        override fun characters(ch: CharArray, start: Int, length: Int) {
            text.append(ch, start, length)
        }

        override fun endElement(uri: String?, localName: String?, qName: String?) {
            val tag = tagName(localName, qName)
            val item = current ?: return
            val value = text.toString().trim()
            text.setLength(0)
            if (tag == "item") {
                if (item.title.isNotEmpty()) items += item
                current = null
                return
            }
            if (value.isEmpty()) return
            current = when (tag) {
                "title" -> item.copy(title = value)
                "link" -> item.copy(link = value)
                "guid" -> item.copy(guid = value)
                "size" -> item.copy(sizeBytes = positive(value) ?: item.sizeBytes)
                "category" -> value.toIntOrNull()?.let { item.copy(categories = item.categories + it) } ?: item
                else -> item
            }
        }

        private fun applyAttr(item: TorznabItem, name: String?, value: String?): TorznabItem {
            if (value.isNullOrBlank()) return item
            return when (name?.lowercase()) {
                "seeders" -> item.copy(seeders = value.toIntOrNull())
                "magneturl" -> item.copy(magnetUrl = value)
                "infohash" -> item.copy(infoHash = value)
                "size" -> item.copy(sizeBytes = positive(value) ?: item.sizeBytes)
                "category" -> value.toIntOrNull()?.let { item.copy(categories = item.categories + it) } ?: item
                else -> item
            }
        }

        private fun positive(value: String?): Long? = value?.toLongOrNull()?.takeIf { it > 0 }

        private fun tagName(localName: String?, qName: String?): String =
            (qName?.takeIf { it.isNotEmpty() } ?: localName.orEmpty()).substringAfter(':')
    }
}
