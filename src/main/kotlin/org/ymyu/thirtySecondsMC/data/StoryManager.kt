package org.ymyu.thirtySecondsMC.data

import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.configuration.ConfigurationSection
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.util.ResourceFiles
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale
import java.util.Random

/** 读取 stories/<locale>.yml；所有旁白、选项文本与结果段落都存放在这里。内置剧情为 zh_cn。 */
class StoryManager(private val plugin: ThirtySecondsMC) {
    private val trees: MutableMap<String, Map<String, Any?>> = linkedMapOf()

    init { reload() }

    fun reload() {
        trees.clear()
        ResourceFiles.resetIfOlder(plugin, "stories/zh_cn.yml", "data_version", 2)
        for (file in ResourceFiles.yamlFiles(plugin, "stories")) {
            val locale = file.name.removeSuffix(".yml").lowercase(Locale.ROOT)
            try {
                Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8).use { reader ->
                    trees[locale] = normalizeMap(YamlConfiguration.loadConfiguration(reader).getValues(false))
                }
            } catch (ex: Exception) {
                plugin.logger.warning("读取剧情文件 stories/${file.name} 失败：${ex.message}")
            }
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun normalizeMap(input: Map<*, *>): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        for ((k, v) in input) out[k.toString()] = normalizeValue(v)
        return out
    }

    private fun normalizeValue(value: Any?): Any? = when (value) {
        is ConfigurationSection -> normalizeMap(value.getValues(false))
        is Map<*, *> -> normalizeMap(value)
        is List<*> -> value.map { normalizeValue(it) }
        else -> value
    }

    fun hasLocale(locale: String): Boolean = trees.containsKey(locale)

    fun raw(locale: String, path: String): Any? = resolve(trees[locale], path) ?: resolve(trees["zh_cn"], path)

    private fun resolve(tree: Map<String, Any?>?, path: String): Any? {
        if (tree == null || path.isEmpty()) return null
        var current: Any? = tree
        for (part in path.split(".")) {
            current = (current as? Map<*, *>)?.get(part) ?: return null
        }
        return current
    }

    fun text(locale: String, path: String): String = when (val value = raw(locale, path)) {
        null -> "&c[$path]"
        is List<*> -> value.joinToString("\n") { it.toString() }
        else -> value.toString()
    }

    fun list(locale: String, path: String): List<String> = when (val value = raw(locale, path)) {
        is List<*> -> value.map { it.toString() }
        null -> emptyList()
        else -> listOf(value.toString())
    }

    fun random(locale: String, path: String, random: Random): String {
        val value = raw(locale, path)
        return if (value is List<*> && value.isNotEmpty()) value[random.nextInt(value.size)].toString() else text(locale, path)
    }

    fun locale(): String = plugin.lang.locale
    fun formatted(locale: String, path: String, vararg pairs: Any?): String = plugin.lang.format(text(locale, path), *pairs)
    fun randomFormatted(locale: String, path: String, random: Random, vararg pairs: Any?): String =
        plugin.lang.format(random(locale, path, random), *pairs)
}
