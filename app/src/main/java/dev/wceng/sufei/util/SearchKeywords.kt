package dev.wceng.sufei.util

/**
 * 将搜索框输入拆分为多个关键字。
 *
 * 以空白字符分隔（包含中文输入法常见的全角空格 U+3000），忽略空段。
 * 拆分出的关键字之间为 AND 关系；单个关键字可命中标题/作者/内容等任一字段。
 * 例如 "李白  月" -> ["李白", "月"]
 */
fun String.splitSearchKeywords(): List<String> =
    trim().split(Regex("[\\s　]+"))
        .filter { it.isNotEmpty() }
