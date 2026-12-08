package dev.wceng.sufei.data.local.room

import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * 动态搜索语句。SQL 中的用户输入全部以 `?` 占位符绑定，不做字符串拼接。
 */
data class SqlQuery(val sql: String, val bindArgs: List<Any?>) {
    fun toSupportSQLiteQuery(): SupportSQLiteQuery =
        SimpleSQLiteQuery(sql, bindArgs.toTypedArray())
}

/**
 * 诗词多关键字搜索语句构建。
 *
 * 语义：
 * - 多个关键字之间为 AND；
 * - 单个关键字可命中 title / author / content 任一字段（字段间 OR）；
 * - dynasty / tag / tune 过滤与原 @Query 实现保持一致。
 */
object PoemSearchQueryBuilder {

    fun build(
        keywords: List<String>,
        dynasty: String?,
        tag: String?,
        tune: String?,
        limit: Int
    ): SqlQuery {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<Any?>()

        if (dynasty != null) {
            clauses += "dynasty = ?"
            args += dynasty
        }
        if (tag != null) {
            clauses += "tags LIKE ?"
            args += "%$tag%"
        }
        if (tune != null) {
            clauses += "title LIKE ?"
            args += "%$tune%"
        }
        keywords.forEach { keyword ->
            clauses += "(title LIKE ? OR author LIKE ? OR content LIKE ?)"
            args.addAll(listOf("%$keyword%", "%$keyword%", "%$keyword%"))
        }

        val where = if (clauses.isEmpty()) "" else clauses.joinToString(prefix = " WHERE ", separator = " AND ")
        args += limit
        return SqlQuery("SELECT * FROM poems$where LIMIT ?", args)
    }
}

/**
 * 诗人多关键字搜索语句构建：每个关键字都需命中 name（关键字间 AND）。
 */
object PoetSearchQueryBuilder {

    fun build(keywords: List<String>, limit: Int): SqlQuery {
        val clauses = keywords.map { "name LIKE ?" }
        val args = keywords.map { "%$it%" }.toMutableList<Any?>()

        val where = if (clauses.isEmpty()) "" else clauses.joinToString(prefix = " WHERE ", separator = " AND ")
        args += limit
        return SqlQuery("SELECT * FROM poets$where LIMIT ?", args)
    }
}
