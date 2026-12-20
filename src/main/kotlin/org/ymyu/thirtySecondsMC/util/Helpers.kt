package org.ymyu.thirtySecondsMC.util

import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.Registry
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemFlag
import org.bukkit.inventory.ItemStack
import org.bukkit.plugin.java.JavaPlugin
import org.ymyu.thirtySecondsMC.compat.VersionCompat
import java.io.File
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Locale

object ItemBuilder {
    private val glowEnchantment: Enchantment? by lazy {
        val unbreaking = NamespacedKey.minecraft("unbreaking")
        val durability = NamespacedKey.minecraft("durability")
        runCatching { Registry.ENCHANTMENT.get(unbreaking) }.getOrNull()
            ?: runCatching { Registry.ENCHANTMENT.get(durability) }.getOrNull()
            ?: runCatching { Enchantment.getByKey(unbreaking) }.getOrNull()
            ?: runCatching { Enchantment.getByName("UNBREAKING") }.getOrNull()
            ?: runCatching { Enchantment.getByName("DURABILITY") }.getOrNull()
    }

    fun make(material: String, name: String?, lore: List<String>, amount: Int = 1, glow: Boolean = false): ItemStack =
        make(VersionCompat.resolveMaterial(material), name, lore, amount, glow)

    fun make(material: Material?, name: String?, lore: List<String>, amount: Int = 1, glow: Boolean = false): ItemStack {
        val safe = if (material == null || material.isAir) Material.PAPER else material
        val item = ItemStack(safe, amount.coerceIn(1, 64))
        val meta = item.itemMeta
        if (meta != null) {
            if (name != null) meta.setDisplayName(name.replace('&', '\u00A7'))
            if (lore.isNotEmpty()) meta.lore = lore.map { it.replace('&', '\u00A7') }
            if (glow) {
                // 附魔光效只负责高亮选中项，隐藏原版附魔说明文字，避免 lore 被“耐久 I”污染
                glowEnchantment?.let { enchantment ->
                    meta.addEnchant(enchantment, 1, true)
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS)
                }
            }
            item.itemMeta = meta
        }
        return item
    }

    fun pane(colorMaterial: String): ItemStack = make(VersionCompat.resolveMaterial(colorMaterial), " ", emptyList(), 1)
}

object ResourceFiles {
    /** 若数据目录中尚无该文件，则把 jar 内置默认文件释放出来。 */
    fun ensure(plugin: JavaPlugin, relativePath: String): File {
        val target = File(plugin.dataFolder, relativePath)
        if (target.isFile) return target
        target.parentFile?.mkdirs()
        try {
            val input = plugin.getResource(relativePath.replace('\\', '/'))
            if (input == null) {
                plugin.logger.warning("jar 中缺少内置资源：$relativePath")
                return target
            }
            input.use { Files.copy(it, target.toPath(), StandardCopyOption.REPLACE_EXISTING) }
        } catch (ex: Exception) {
            plugin.logger.warning("释放内置资源 $relativePath 失败：${ex.message}")
        }
        return target
    }

    /** 内置资源带版本号且比本地副本新时，整份刷新为内置内容（用于剧情文本这类强一致的资源）。 */
    fun resetIfOlder(plugin: JavaPlugin, relativePath: String, versionKey: String, versionValue: Int): File {
        val target = ensure(plugin, relativePath)
        if (!target.isFile) return target
        val input = plugin.getResource(relativePath.replace('\\', '/')) ?: return target
        try {
            val defaults = YamlConfiguration.loadConfiguration(InputStreamReader(input, StandardCharsets.UTF_8))
            val bundledVersion = defaults.getInt(versionKey, 0)
            if (bundledVersion <= 0) return target
            val userVersion = YamlConfiguration.loadConfiguration(target).getInt(versionKey, 0)
            if (userVersion < bundledVersion) {
                plugin.getResource(relativePath.replace('\\', '/'))?.use { stream ->
                    Files.copy(stream, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
                plugin.logger.info("已把 $relativePath 升级到内置版本 $bundledVersion")
            }
        } catch (ex: Exception) {
            plugin.logger.warning("升级 $relativePath 失败：${ex.message}")
        }
        return target
    }

    fun yamlFiles(plugin: JavaPlugin, relativeDir: String, vararg bundledDefaults: String): List<File> {
        bundledDefaults.forEach { ensure(plugin, "$relativeDir/$it") }
        val dir = File(plugin.dataFolder, relativeDir)
        val files = dir.listFiles() ?: return emptyList()
        return files.filter { it.isFile && it.name.lowercase(Locale.ROOT).endsWith(".yml") }
            .sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /**
     * 把新版本 jar 内置 YAML 中新增的键合并进旧数据文件：已有的玩家自定义内容保持不变，
     * 缺失的新键（例如升级后新增的 storage.* 语言键）自动补齐。这样替换插件 jar 后旧数据目录可直接生效。
     */
    fun ensureMerged(
        plugin: JavaPlugin,
        relativePath: String,
        upgradeKeys: Set<String> = emptySet(),
        versionKey: String? = null,
        versionValue: Int? = null
    ): File {
        val target = ensure(plugin, relativePath)
        if (!target.isFile) return target
        val input = plugin.getResource(relativePath.replace('\\', '/')) ?: return target
        try {
            input.use { stream ->
                val defaults = YamlConfiguration.loadConfiguration(InputStreamReader(stream, StandardCharsets.UTF_8))
                val user = YamlConfiguration.loadConfiguration(target)
                val flat = linkedMapOf<String, Any?>()
                flattenDefaults(defaults, "", flat)
                val legacyUpgrade = versionKey != null && versionValue != null && user.getInt(versionKey, 0) < versionValue
                var changed = false
                for ((path, value) in flat) {
                    if (!user.contains(path) || (legacyUpgrade && path in upgradeKeys)) {
                        user.set(path, value)
                        changed = true
                    }
                }
                if (legacyUpgrade && versionKey != null && versionValue != null) {
                    user.set(versionKey, versionValue)
                    changed = true
                }
                if (changed) {
                    user.save(target)
                    plugin.logger.info("已为新版本补齐默认配置键：$relativePath")
                }
            }
        } catch (ex: Exception) {
            plugin.logger.warning("合并默认 YAML 键到 $relativePath 失败：${ex.message}")
        }
        return target
    }

    private fun flattenDefaults(section: ConfigurationSection, prefix: String, out: MutableMap<String, Any?>) {
        for (key in section.getKeys(false)) {
            val path = if (prefix.isEmpty()) key else "$prefix.$key"
            val value = section.get(key)
            if (value is ConfigurationSection) flattenDefaults(value, path, out)
            else if (value != null) out[path] = value
        }
    }
}
