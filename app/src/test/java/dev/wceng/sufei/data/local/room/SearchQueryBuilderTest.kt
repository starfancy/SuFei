package dev.wceng.sufei.data.local.room

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchQueryBuilderTest {

    @Test
    fun `poem query without filters or keywords only applies limit`() {
        val result = PoemSearchQueryBuilder.build(
            keywords = emptyList(),
            dynasty = null,
            tag = null,
            tune = null,
            limit = 50
        )

        assertEquals("SELECT * FROM poems LIMIT ?", result.sql)
        assertEquals(listOf<Any?>(50), result.bindArgs)
    }

    @Test
    fun `single keyword builds one OR group across title author content`() {
        val result = PoemSearchQueryBuilder.build(
            keywords = listOf("月"),
            dynasty = null,
            tag = null,
            tune = null,
            limit = 50
        )

        assertEquals(
            "SELECT * FROM poems WHERE (title LIKE ? OR author LIKE ? OR content LIKE ?) LIMIT ?",
            result.sql
        )
        assertEquals(listOf<Any?>("%月%", "%月%", "%月%", 50), result.bindArgs)
    }

    @Test
    fun `multiple keywords are joined with AND and each can hit any field`() {
        val result = PoemSearchQueryBuilder.build(
            keywords = listOf("李白", "月"),
            dynasty = null,
            tag = null,
            tune = null,
            limit = 50
        )

        assertEquals(
            "SELECT * FROM poems " +
                    "WHERE (title LIKE ? OR author LIKE ? OR content LIKE ?) " +
                    "AND (title LIKE ? OR author LIKE ? OR content LIKE ?) LIMIT ?",
            result.sql
        )
        assertEquals(
            listOf<Any?>("%李白%", "%李白%", "%李白%", "%月%", "%月%", "%月%", 50),
            result.bindArgs
        )
    }

    @Test
    fun `dynasty tag tune filters keep original semantics and bind order`() {
        val result = PoemSearchQueryBuilder.build(
            keywords = listOf("月"),
            dynasty = "唐",
            tag = "思乡",
            tune = "水调歌头",
            limit = 20
        )

        assertEquals(
            "SELECT * FROM poems WHERE dynasty = ? AND tags LIKE ? AND title LIKE ? " +
                    "AND (title LIKE ? OR author LIKE ? OR content LIKE ?) LIMIT ?",
            result.sql
        )
        assertEquals(
            listOf<Any?>("唐", "%思乡%", "%水调歌头%", "%月%", "%月%", "%月%", 20),
            result.bindArgs
        )
    }

    @Test
    fun `poet query requires every keyword to match name`() {
        val result = PoetSearchQueryBuilder.build(keywords = listOf("李", "白"), limit = 20)

        assertEquals("SELECT * FROM poets WHERE name LIKE ? AND name LIKE ? LIMIT ?", result.sql)
        assertEquals(listOf<Any?>("%李%", "%白%", 20), result.bindArgs)
    }

    @Test
    fun `poet query without keywords only applies limit`() {
        val result = PoetSearchQueryBuilder.build(keywords = emptyList(), limit = 20)

        assertEquals("SELECT * FROM poets LIMIT ?", result.sql)
        assertEquals(listOf<Any?>(20), result.bindArgs)
    }
}
