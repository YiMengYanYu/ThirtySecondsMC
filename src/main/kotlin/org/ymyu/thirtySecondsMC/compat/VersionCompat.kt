package org.ymyu.thirtySecondsMC.compat

import org.bukkit.Bukkit
import org.bukkit.Material
import java.util.Locale

/**
 * 运行时版本探测 + Material 别名表。所有可能被重命名的材料都只通过字符串解析，
 * 不直接引用新版已删除的枚举常量，避免 NoSuchFieldError。
 */
object VersionCompat {
    private val version: IntArray = detectVersion()

    private val aliases: Map<String, List<String>> = mapOf(
        "GRASS" to listOf("SHORT_GRASS", "GRASS"),
        "GRASS_PATH" to listOf("DIRT_PATH", "GRASS_PATH"),
        "SCUTE" to listOf("TURTLE_SCUTE", "SCUTE"),
        "RAW_FISH" to listOf("COD", "RAW_FISH"),
        "COOKED_FISH" to listOf("COOKED_COD", "COOKED_FISH"),
        "SIGN" to listOf("OAK_SIGN", "SIGN"),
        "WALL_SIGN" to listOf("OAK_WALL_SIGN", "WALL_SIGN")
    )

    private fun detectVersion(): IntArray = try {
        val parts = Bukkit.getBukkitVersion().substringBefore("-").split(".")
        intArrayOf(
            parts.getOrNull(0)?.replace(Regex("[^0-9].*"), "")?.toIntOrNull() ?: 1,
            parts.getOrNull(1)?.replace(Regex("[^0-9].*"), "")?.toIntOrNull() ?: 20,
            parts.getOrNull(2)?.replace(Regex("[^0-9].*"), "")?.toIntOrNull() ?: 0
        )
    } catch (_: Throwable) { intArrayOf(1, 20, 1) }

    fun version(): IntArray = version.clone()
    fun describe(): String = "${version[0]}.${version[1]}.${version[2]}"

    private fun atLeast(major: Int, minor: Int, patch: Int): Boolean {
        if (version[0] != major) return version[0] > major
        if (version[1] != minor) return version[1] > minor
        return version[2] >= patch
    }

    fun resolveMaterial(requested: String?): Material {
        if (requested.isNullOrBlank()) return Material.PAPER
        val key = requested.trim().uppercase(Locale.ROOT)
        for (candidate in candidates(key)) {
            Material.matchMaterial(candidate)?.let { return it }
        }
        return Material.PAPER
    }

    fun resolveMaterialName(requested: String?): String = resolveMaterial(requested).name

    /** 暴露给单元测试，用于验证不同版本的别名策略。 */
    fun candidates(requestedUpper: String): List<String> {
        val key = requestedUpper.uppercase(Locale.ROOT)
        val mapped = aliases[key] ?: return listOf(key)
        return if ((key == "GRASS" && atLeast(1, 20, 3)) ||
            (key == "GRASS_PATH" && atLeast(1, 21, 5)) ||
            (key == "SCUTE" && atLeast(1, 20, 5))) mapped
        else listOf(mapped[1], mapped[0])
    }
}
