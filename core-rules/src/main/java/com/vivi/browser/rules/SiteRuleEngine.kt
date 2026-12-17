package com.vivi.browser.rules

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONArray
import org.json.JSONObject
import javax.inject.Inject
import javax.inject.Singleton

data class SiteRule(
    val id: String,
    val match: List<String>,
    val priority: Int,
    val hideSelectors: List<String>,
    val css: String?,
    val js: String?,
)

@Singleton
class SiteRuleEngine @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val rules: List<SiteRule> = loadRules(context)

    fun match(url: String): SiteRule? {
        val host = Uri.parse(url).host ?: return null
        return rules
            .filter { rule -> rule.match.any { pattern -> hostMatches(host, pattern) } }
            .maxByOrNull { it.priority }
    }

    private fun hostMatches(host: String, pattern: String): Boolean {
        if (pattern == "*") return true
        if (pattern.startsWith("*.")) {
            val suffix = pattern.removePrefix("*.")
            return host == suffix || host.endsWith(".$suffix")
        }
        return host == pattern || host.endsWith(".$pattern")
    }

    private fun loadRules(context: Context): List<SiteRule> {
        val manifest = context.assets.open("rules/rules_manifest.json").bufferedReader().readText()
        val json = JSONObject(manifest)
        val files = json.getJSONArray("rules")
        return buildList {
            for (i in 0 until files.length()) {
                val name = files.getString(i)
                val ruleJson = JSONObject(
                    context.assets.open("rules/$name").bufferedReader().readText(),
                )
                add(ruleJson.toRule())
            }
        }
    }

    private fun JSONObject.toRule(): SiteRule {
        val hide = mutableListOf<String>()
        optJSONArray("hide")?.let { arr ->
            for (i in 0 until arr.length()) hide.add(arr.getString(i))
        }
        return SiteRule(
            id = getString("id"),
            match = getJSONArray("match").toStringList(),
            priority = optInt("priority", 0),
            hideSelectors = hide,
            css = if (has("css")) getString("css") else null,
            js = if (has("js")) getString("js") else null,
        )
    }

    private fun JSONArray.toStringList(): List<String> = buildList {
        for (i in 0 until length()) add(getString(i))
    }
}