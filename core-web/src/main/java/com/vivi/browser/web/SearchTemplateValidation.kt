package com.vivi.browser.web

import java.net.HttpURLConnection
import java.net.URL
data class SearchTemplateValidation(
    val ok: Boolean,
    val summary: String,
    val hints: List<String> = emptyList(),
)

object SearchTemplateValidator {

    private const val TEST_QUERY = "vivi_test"

    fun validateLocal(raw: String): SearchTemplateValidation {
        val template = raw.trim()
        if (template.isEmpty()) {
            return fail(
                "请填写搜索 URL 模板",
                "示例：https://www.baidu.com/s?wd=%s",
                "在搜索网址中用 %s 代替关键词（无需自己编码）",
            )
        }
        if (!template.contains("%s")) {
            val hints = mutableListOf<String>()
            when {
                template.contains("{query}", ignoreCase = true) ->
                    hints += "将 {query} 替换为 %s"
                template.contains("{q}", ignoreCase = true) ->
                    hints += "将 {q} 替换为 %s"
                template.contains("\${q}") || template.contains("\$q") ->
                    hints += "不要使用 \${q} 这类写法，请改用单个 %s"
                "?" in template && "=" in template ->
                    hints += "已有查询参数时，把关键词位置写成 %s，例如：...&wd=%s"
                else ->
                    hints += "模板必须包含 %s，例如：https://站点/search?q=%s"
            }
            return SearchTemplateValidation(false, "缺少关键词占位符 %s", hints)
        }
        val doublePlaceholder = Regex("%s.*%s").containsMatchIn(template)
        if (doublePlaceholder) {
            return fail(
                "模板中只需一个 %s",
                "请保留一处 %s 作为搜索词位置",
            )
        }
        if (!template.startsWith("http://", ignoreCase = true) &&
            !template.startsWith("https://", ignoreCase = true)
        ) {
            return fail(
                "请以 http:// 或 https:// 开头",
                "若你复制的是主机名后的路径，请补全为完整 URL",
            )
        }
        if (template.contains(" ")) {
            return fail(
                "模板中不应包含空格",
                "检查是否误粘贴了整段“关键词 + 空格 + 其它文字”",
            )
        }
        return try {
            SearchEngine(SearchEngines.CUSTOM_ID, "自定义", template).searchUrlFor("test")
            SearchTemplateValidation(
                ok = false,
                summary = "格式正确，可点击「测试可用性」联网验证",
            )
        } catch (e: Exception) {
            fail("模板无法生成搜索链接", e.message ?: "请检查 URL 是否合法")
        }
    }

    fun probeNetwork(template: String, userAgent: String): SearchTemplateValidation {
        val local = validateLocal(template)
        if (!local.ok) return local
        val searchUrl = try {
            SearchEngines.resolve(SearchEngines.CUSTOM_ID, template.trim())
                .searchUrlFor(TEST_QUERY)
        } catch (e: Exception) {
            return fail("无法生成测试链接", e.message ?: "")
        }
        return try {
            val conn = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", userAgent)
                setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")
            }
            val code = conn.responseCode
            conn.disconnect()
            when (code) {
                in 200..399 -> SearchTemplateValidation(
                    ok = true,
                    summary = "测试通过（HTTP $code）",
                    hints = listOf("测试词：$TEST_QUERY"),
                )
                403, 401 -> fail(
                    "服务器拒绝访问（HTTP $code）",
                    "部分站点会拦截非浏览器请求，地址栏直接搜索可能仍正常",
                    "可改用该站移动版搜索链接，或换用预设搜索引擎",
                )
                404 -> suggestFromUrl(template, "地址不存在（HTTP 404）")
                in 500..599 -> fail(
                    "服务器错误（HTTP $code）",
                    "稍后再试，或检查模板是否过期",
                )
                else -> suggestFromUrl(template, "异常响应 HTTP $code")
            }
        } catch (e: Exception) {
            val msg = e.message ?: e.javaClass.simpleName
            fail(
                "无法连接：$msg",
                "检查网络与 URL 是否可在系统浏览器打开",
                "若仅在内网可用，请确认手机与该网络互通",
                suggestExampleForHost(template),
            ).let { base ->
                base.copy(hints = base.hints.filter { it.isNotBlank() })
            }
        }
    }

    private fun suggestFromUrl(template: String, summary: String): SearchTemplateValidation {
        val hints = mutableListOf<String>()
        hints += "在电脑或手机浏览器中搜索任意词，复制地址栏完整 URL"
        hints += "把 URL 里的关键词换成 %s（只保留一处）"
        suggestExampleForHost(template).let { if (it.isNotBlank()) hints += it }
        if (!template.contains("?")) {
            hints += "若原链接没有 ?，常见写法为在路径后加 ?q=%s 或 ?wd=%s"
        }
        return SearchTemplateValidation(false, summary, hints)
    }

    private fun suggestExampleForHost(template: String): String {
        val lower = template.lowercase()
        return when {
            "baidu.com" in lower -> "百度示例：https://www.baidu.com/s?wd=%s"
            "bing.com" in lower -> "必应示例：https://www.bing.com/search?q=%s"
            "google" in lower -> "Google 示例：https://www.google.com/search?q=%s"
            "sogou.com" in lower -> "搜狗示例：https://www.sogou.com/web?query=%s"
            else -> ""
        }
    }

    private fun fail(summary: String, vararg hints: String): SearchTemplateValidation =
        SearchTemplateValidation(ok = false, summary = summary, hints = hints.toList())
}