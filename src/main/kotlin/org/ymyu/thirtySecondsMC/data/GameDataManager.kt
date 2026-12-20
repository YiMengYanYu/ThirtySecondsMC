package org.ymyu.thirtySecondsMC.data

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.compat.VersionCompat
import org.ymyu.thirtySecondsMC.game.ConditionParser
import org.ymyu.thirtySecondsMC.game.EffectEngine
import org.ymyu.thirtySecondsMC.model.EggDef
import org.ymyu.thirtySecondsMC.model.EndingDef
import org.ymyu.thirtySecondsMC.model.EventDef
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.ui.BookPaginator
import org.ymyu.thirtySecondsMC.util.ResourceFiles
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.util.Locale

/** 读取并校验全部数据驱动的玩法定义文件。 */
class GameDataManager(private val plugin: ThirtySecondsMC) {
    val items: MutableMap<String, ItemDef> = linkedMapOf()
    val events: MutableMap<String, EventDef> = linkedMapOf()
    val endingsById: MutableMap<String, EndingDef> = linkedMapOf()
    val endings: MutableList<EndingDef> = mutableListOf()
    val eggs: MutableMap<String, EggDef> = linkedMapOf()

    init { reload() }

    fun reload() {
        items.clear(); events.clear(); endingsById.clear(); endings.clear(); eggs.clear()
        loadItems(); loadEvents(); loadEndings(); loadEggs()
        validateCrossReferences(); validateStories()
    }

    private fun yaml(relative: String): YamlConfiguration {
        val upgradeKeys = when (relative) {
            "game/items.yml" -> setOf("items.firstaid.description.zh_cn")
            "game/easter_eggs.yml" -> setOf(
                "easter_eggs.disco_roach.source.zh_cn", "easter_eggs.morse_code.source.zh_cn",
                "easter_eggs.tv_channel.source.zh_cn", "easter_eggs.dancing_cats.source.zh_cn",
                "easter_eggs.hidden_behind_map.source.zh_cn", "easter_eggs.golden_cat.source.zh_cn",
                "easter_eggs.family_memory.source.zh_cn", "easter_eggs.all_madness.source.zh_cn",
                "easter_eggs.perfect_rescue.source.zh_cn"
            )
            else -> emptySet()
        }
        val file = ResourceFiles.ensureMerged(plugin, relative, upgradeKeys, "data_version", 2)
        if (!file.isFile) throw DataException("缺少内置或数据文件：$relative")
        return try {
            Files.newBufferedReader(file.toPath(), StandardCharsets.UTF_8).use { YamlConfiguration.loadConfiguration(it) }
        } catch (ex: Exception) { throw DataException("读取 $relative 失败：${ex.message}", ex) }
    }

    private fun loadItems() {
        val root = yaml("game/items.yml").getConfigurationSection("items") ?: throw DataException("game/items.yml 缺少 items 节点")
        for (id in root.getKeys(false)) {
            val sec = root.getConfigurationSection(id) ?: continue
            val def = ItemDef(id)
            readLocalized(sec, "name", def.name)
            readLocalized(sec, "description", def.description)
            def.material = sec.getString("material", "PAPER")!!
            def.rarity = sec.getString("rarity", "common")!!.lowercase(Locale.ROOT)
            def.easter = sec.getBoolean("easter", false)
            def.supplyWeight = sec.getDouble("supply_weight", 0.0)
            def.category = sec.getString("category", "misc")!!.lowercase(Locale.ROOT)
            def.expeditionBonus = sec.getDouble("expedition_bonus", 0.0)
            def.use = sec.getString("use", "")!!
            if (def.name.isEmpty()) { def.name["en"] = id; def.name["zh_cn"] = id }
            if (def.material.uppercase(Locale.ROOT) !in listOf("PAPER", "MUSHROOM_STEW", "POTION") &&
                VersionCompat.resolveMaterialName(def.material) == "PAPER") {
                plugin.logger.warning("items.yml：物品「$id」使用了未知材料「${def.material}」")
            }
            items[id] = def
        }
        if (items.isEmpty()) throw DataException("game/items.yml 没有定义任何物资")
    }

    private fun readLocalized(sec: ConfigurationSection, key: String, target: MutableMap<String, String>) {
        if (sec.isConfigurationSection(key)) {
            val loc = sec.getConfigurationSection(key) ?: return
            for (locale in loc.getKeys(false)) target[locale.lowercase(Locale.ROOT)] = loc.getString(locale, "") ?: ""
        } else if (sec.isString(key)) {
            val value = sec.getString(key, "") ?: ""
            target["en"] = value; target["zh_cn"] = value
        }
    }

    private fun loadEvents() {
        val root = yaml("game/events.yml").getConfigurationSection("events") ?: throw DataException("game/events.yml 缺少 events 节点")
        for (id in root.getKeys(false)) {
            val sec = root.getConfigurationSection(id) ?: continue
            val def = EventDef(id)
            def.type = sec.getString("type", "generic")!!
            def.weight = sec.getDouble("weight", 1.0)
            def.minDay = sec.getInt("min_day", 1)
            def.maxDay = sec.getInt("max_day", 100000)
            def.recurrence = sec.getInt("recurrence", 0)
            val require = sec.getString("require", "true")!!
            val compiled = compile(require, "events.$id.require")
            def.require = require
            def.requireTest = { ctx -> compiled.test(ctx) }
            for (rawOption in sec.getMapList("options")) {
                val om = stringMap(rawOption)
                val optionId = om["id"]?.toString()?.trim().orEmpty()
                if (optionId.isEmpty()) throw DataException("事件 $id：存在没有 id 的选项")
                val option = EventDef.OptionDef(optionId)
                option.icon = om["icon"]?.toString() ?: "PAPER"
                val optRequire = om["require"]?.toString() ?: "true"
                val optCompiled = compile(optRequire, "events.$id.options.$optionId.require")
                option.require = optRequire
                option.requireTest = { ctx -> optCompiled.test(ctx) }
                option.action = om["action"]?.toString() ?: ""
                option.decision = om["decision"]?.toString() ?: ""
                val outcomesRaw = om["outcomes"]
                if (outcomesRaw is List<*>) {
                    for (item in outcomesRaw) {
                        if (item !is Map<*, *>) throw DataException("事件 $id 的选项 $optionId：结果格式不正确")
                        val m = stringMap(item)
                        val ref = m["ref"]?.toString()?.trim().orEmpty()
                        if (ref.isEmpty()) throw DataException("事件 $id 的选项 $optionId：存在没有 ref 的结果")
                        val weight = (m["weight"] as? Number)?.toDouble() ?: 1.0
                        if (weight <= 0) throw DataException("事件 $id 的选项 $optionId 的结果 $ref：权重必须为正数")
                        val outcome = EventDef.OutcomeDef(ref, weight)
                        (m["effects"] as? List<*>)?.forEach { eff ->
                            val effect = eff.toString().trim()
                            val error = EffectEngine.validate(effect, items)
                            if (error != null) throw DataException("events.$id.options.$optionId.outcomes.$ref: $error")
                            outcome.effects.add(effect)
                        }
                        outcome.ending = m["ending"]?.toString() ?: ""
                        option.addOutcome(outcome)
                    }
                }
                if (option.action != "expedition" && option.outcomes.isEmpty()) {
                    throw DataException("事件 $id 的选项 $optionId：必须配置 outcomes 或 action: expedition")
                }
                def.options.add(option)
            }
            if (def.options.isEmpty() || def.options.size > 4) throw DataException("事件 $id：必须定义 1..4 个选项")
            events[id] = def
        }
        if (events.isEmpty()) throw DataException("game/events.yml 没有定义任何事件")
    }

    private fun loadEndings() {
        val root = yaml("game/endings.yml").getConfigurationSection("endings") ?: throw DataException("game/endings.yml 缺少 endings 节点")
        for (id in root.getKeys(false)) {
            val sec = root.getConfigurationSection(id) ?: continue
            val def = EndingDef(id)
            readLocalized(sec, "title", def.title)
            readLocalized(sec, "text", def.text)
            def.priority = sec.getInt("priority", 50)
            val condition = sec.getString("condition", "false")!!
            val compiled = compile(condition, "endings.$id.condition")
            def.condition = condition; def.compiled = { ctx -> compiled.test(ctx) }
            def.rarity = sec.getString("rarity", "common")!!
            def.icon = sec.getString("icon", "PAPER")!!
            def.endingPage = sec.getBoolean("ending_page", true)
            if (def.title.isEmpty() || def.text.isEmpty()) throw DataException("结局 $id：必须填写 title 与 text")
            endingsById[id] = def; endings.add(def)
        }
        endings.sortByDescending { it.priority }
    }

    private fun loadEggs() {
        val root = yaml("game/easter_eggs.yml").getConfigurationSection("easter_eggs")
            ?: throw DataException("game/easter_eggs.yml 缺少 easter_eggs 节点")
        for (id in root.getKeys(false)) {
            val sec = root.getConfigurationSection(id) ?: continue
            val def = EggDef(id)
            readLocalized(sec, "name", def.name)
            readLocalized(sec, "hint", def.hint)
            readLocalized(sec, "source", def.source)
            val condition = sec.getString("condition", "false")!!
            val compiled = compile(condition, "easter_eggs.$id.condition")
            def.condition = condition; def.compiled = { ctx -> compiled.test(ctx) }
            def.rarity = sec.getString("rarity", "rare")!!
            def.icon = sec.getString("icon", "NETHER_STAR")!!
            for (reward in sec.getStringList("rewards")) {
                val error = EffectEngine.validate(reward, items)
                if (error != null) throw DataException("easter_eggs.$id: $error")
                def.rewards.add(reward)
            }
            if (def.name.isEmpty()) throw DataException("彩蛋 $id：必须填写 name")
            eggs[id] = def
        }
    }

    private fun validateCrossReferences() {
        for (event in events.values) for (option in event.options) for (outcome in option.outcomes) {
            if (outcome.ending.isNotEmpty() && !endingsById.containsKey(outcome.ending)) {
                throw DataException("事件 ${event.id} 的选项 ${option.id} 引用了未知结局「${outcome.ending}」")
            }
        }
    }

    private fun validateStories() {
        val stories = plugin.stories
        for (locale in listOf("zh_cn")) {
            if (!stories.hasLocale(locale)) throw DataException("缺少剧情文件 stories/$locale.yml")
            for (event in events.values) {
                val base = "events.${event.id}"
                if (stories.list(locale, "$base.narrations").isEmpty()) throw DataException("stories/$locale.yml 缺少 $base.narrations")
                for (option in event.options) {
                    val optBase = "$base.options.${option.id}"
                    if (stories.raw(locale, "$optBase.text") == null) throw DataException("stories/$locale.yml 缺少 $optBase.text")
                    for (outcome in option.outcomes) {
                        if (stories.raw(locale, "$optBase.outcomes.${outcome.ref}") == null) {
                            throw DataException("stories/$locale.yml 缺少 $optBase.outcomes.${outcome.ref}")
                        }
                    }
                }
            }
            for (egg in eggs.values) {
                if (stories.raw(locale, "egg.${egg.id}.unlock") == null) throw DataException("stories/$locale.yml 缺少 egg.${egg.id}.unlock")
            }
        }
        val maxPages = plugin.configManager.bookMaxEventPages
        for (locale in listOf("zh_cn")) for (event in events.values) {
            val pages = BookPaginator.paginate(stories.text(locale, "events.${event.id}.narrations"),
                plugin.configManager.bookLineWidth, plugin.configManager.bookLinesPerPage, plugin.configManager.bookMaxCharsPerPage)
            if (pages.size > maxPages) throw DataException("事件 ${event.id} 的文本超过 book.max_event_pages 页数上限")
        }
    }

    private fun compile(expression: String, where: String) = try {
        ConditionParser.compile(expression)
    } catch (ex: IllegalArgumentException) { throw DataException("$where 的条件表达式不合法：${ex.message}", ex) }

    private fun stringMap(raw: Map<*, *>): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        for ((k, v) in raw) out[k.toString()] = v
        return out
    }

    fun getItem(id: String): ItemDef? = items[id]
    fun getEvent(id: String): EventDef? = events[id]
    fun getEnding(id: String): EndingDef? = endingsById[id]
    fun getEgg(id: String): EggDef? = eggs[id]

    class DataException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)
}
