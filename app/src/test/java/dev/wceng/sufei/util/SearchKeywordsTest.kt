package dev.wceng.sufei.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchKeywordsTest {

    @Test
    fun `single keyword is preserved`() {
        assertEquals(listOf("李白"), "李白".splitSearchKeywords())
    }

    @Test
    fun `multiple keywords split by whitespace are AND terms`() {
        assertEquals(listOf("李白", "月"), "李白 月".splitSearchKeywords())
    }

    @Test
    fun `repeated and leading trailing whitespace is ignored`() {
        assertEquals(listOf("春", "江"), "  春   江  ".splitSearchKeywords())
    }

    @Test
    fun `ideographic space is treated as separator`() {
        assertEquals(listOf("李白", "月"), "李白　月".splitSearchKeywords())
    }

    @Test
    fun `tab and newline are separators`() {
        assertEquals(listOf("山", "水"), "山\t水".splitSearchKeywords())
        assertEquals(listOf("风", "雨"), "风\n雨".splitSearchKeywords())
    }

    @Test
    fun `blank input produces no keywords`() {
        assertEquals(emptyList<String>(), "".splitSearchKeywords())
        assertEquals(emptyList<String>(), "   　 ".splitSearchKeywords())
    }

    @Test
    fun `punctuation remains part of keyword`() {
        assertEquals(listOf("李白，", "月"), "李白， 月".splitSearchKeywords())
    }
}
