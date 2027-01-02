package com.sharkord.android.ui.home.components

import okhttp3.ResponseBody.Companion.asResponseBody
import okio.buffer
import okio.source
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkPreviewReadTest {
    @Test
    fun limitsHtmlAndJsonByBytesEvenInTheMiddleOfUtf8() {
        val limit = 512 * 1024
        for (prefix in listOf("<title>テスト</title>", """{"title":"テスト"}""")) {
            for (size in listOf(0, 1024, limit - 1, limit, limit + 1, limit * 2)) {
                val data = (prefix + "あ".repeat(size / 3 + 1)).toByteArray().copyOf(size)
                for (length in listOf(-1L, size.toLong())) {
                    val source = data.inputStream().source().buffer()
                    source.asResponseBody(contentLength = length).use { body ->
                        val expected = minOf(size, limit)
                        assertEquals(String(data, 0, expected, Charsets.UTF_8), LinkPreviewEnricher.readLimitedText(body))
                        assertEquals(size - expected, source.readByteArray().size)
                    }
                }
            }
        }
    }
}
