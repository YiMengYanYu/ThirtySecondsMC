package org.ymyu.thirtySecondsMC.data

import org.bukkit.command.CommandSender
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.util.ResourceFiles
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale

/** 读取 lang/<locale>.yml；内置语言固定为 zh_cn，缺失时自动回退到中文。 */
class LangManager(private val plugin: ThirtySecondsMC) {
    var locale: String = "zh_cn"; private set
    private val messages: MutableMap<String, Any?> = linkedMapOf()
    private val fallback: MutableMap<String, Any?> = linkedMapOf()

    init { reload() }

    fun reload() {
        locale = plugin.configManager.language
        messages.clear(); fallback.clear()
        loadInto("zh_cn", fallback)
        // 服务器没有提供对应语言文件时，一律回退到内置中文，不显示英文提示。
        if (locale != "zh_cn" && plugin.getResource("lang/$locale.yml") != null) {
            loadInto(locale, messages)
        } else {
            locale = "zh_cn"
            messages.putAll(fallback)
        }
    }

    private fun loadInto(lang: String, target: MutableMap<String, Any?>) {
        val file = ResourceFiles.ensureMerged(
            plugin, "lang/$lang.yml",
            upgradeKeys = setOf("supply.title", "supply.bag_full", "ration.help", "ration.clear_lore", "event.book_hint", "help.lines"),
            versionKey = "lang_version", versionValue = 4
        )
        if (!file.isFile) return
        try {
            Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8).use { reader ->
                val yaml = YamlConfiguration.loadConfiguration(reader)
                flatten(yaml, "", target)
            }
        } catch (ex: Exception) {
            plugin.logger.warning("读取语言文件 lang/$lang.yml 失败：${ex.message}")
        }
    }

    private fun flatten(section: ConfigurationSection, prefix: String, target: MutableMap<String, Any?>) {
        for (key in section.getKeys(false)) {
            val path = if (prefix.isEmpty()) key else "$prefix.$key"
            val value = section.get(key)
            if (value is ConfigurationSection) flatten(value, path, target)
            else if (value != null) target[path] = value
        }
    }

    fun has(key: String): Boolean = messages.containsKey(key) || fallback.containsKey(key)
    fun raw(key: String): Any? = messages[key] ?: fallback[key]
    fun text(key: String): String = when (val value = raw(key)) {
        null -> key
        is List<*> -> value.joinToString("\n") { it.toString() }
        else -> value.toString()
    }
    fun list(key: String): List<String> = when (val value = raw(key)) {
        is List<*> -> value.map { it.toString() }
        null -> emptyList()
        else -> listOf(value.toString())
    }
    fun tr(key: String, vararg pairs: Any?): String = format(text(key), *pairs)
    fun format(raw: String?, vararg pairs: Any?): String {
        var result = raw ?: ""
        var i = 0
        while (i + 1 < pairs.size) { result = result.replace("{${pairs[i]}}", pairs[i + 1].toString()); i += 2 }
        return color(result)
    }
    fun color(input: String?): String = input?.replace('&', '\u00A7') ?: ""
    fun msg(sender: CommandSender, key: String, vararg pairs: Any?) = sender.sendMessage(tr("prefix") + tr(key, *pairs))
    fun plain(sender: CommandSender, key: String, vararg pairs: Any?) = sender.sendMessage(tr(key, *pairs))
    fun lowerLocale(): String = locale.lowercase(Locale.ROOT)
}
