package com.gungun.music.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocalizationResourcesTest {

    private val placeholderRegex = Regex("""%\d+\$[sd]""")

    private fun parseStrings(file: File): Map<String, String> {
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        val map = LinkedHashMap<String, String>()
        for (i in 0 until nodes.length) {
            val el = nodes.item(i) as Element
            val name = el.getAttribute("name")
            assertTrue("Duplicate string key '$name' in ${file.path}", name !in map)
            val text = el.textContent.trim()
            assertTrue("Empty string value for '$name' in ${file.path}", text.isNotEmpty())
            map[name] = text
        }
        return map
    }

    @Test
    fun englishAndHindiStringResourcesHaveMatchingKeysAndPlaceholders() {
        val enFile = File("src/main/res/values/strings.xml")
        val hiFile = File("src/main/res/values-hi/strings.xml")
        assertTrue("Missing ${enFile.path}", enFile.isFile)
        assertTrue("Missing ${hiFile.path}", hiFile.isFile)

        val en = parseStrings(enFile)
        val hi = parseStrings(hiFile)

        val missingInHi = en.keys - hi.keys
        val extraInHi = hi.keys - en.keys
        assertTrue("Keys missing in values-hi/strings.xml: $missingInHi", missingInHi.isEmpty())
        assertTrue("Extra keys in values-hi/strings.xml: $extraInHi", extraInHi.isEmpty())

        for ((key, enVal) in en) {
            val hiVal = hi.getValue(key)
            val enPlaceholders = placeholderRegex.findAll(enVal).map { it.value }.sorted().toList()
            val hiPlaceholders = placeholderRegex.findAll(hiVal).map { it.value }.sorted().toList()
            assertEquals("Placeholder mismatch for '$key'", enPlaceholders, hiPlaceholders)
        }
    }
}
