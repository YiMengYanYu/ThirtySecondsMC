package org.ymyu.thirtySecondsMC

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.ymyu.thirtySecondsMC.game.ConditionParser
import org.ymyu.thirtySecondsMC.game.EffectEngine
import org.ymyu.thirtySecondsMC.game.SessionContext
import org.ymyu.thirtySecondsMC.model.EndingDef
import org.ymyu.thirtySecondsMC.model.EggDef
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.Status
import org.yaml.snakeyaml.Yaml
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.UUID

/** 直接读取资源目录的校验测试：不依赖 Bukkit，先一步拦住 YAML、条件与剧情引用错误。 */
class DataFilesTest {
    private fun load(relative: String): Map<String, Any?> {
        val reader = Files.newBufferedReader(Path.of("src/main/resources", relative), StandardCharsets.UTF_8)
        reader.use { return (Yaml().load<Any?>(it) as Map<*, *>).entries.associate { e -> e.key.toString() to e.value } }
    }
    private fun map(value: Any?): Map<String, Any?> =
        (value as? Map<*, *>)?.entries?.associate { it.key.toString() to it.value } ?: emptyMap()
    private fun list(value: Any?): List<Any?> = value as? List<Any?> ?: emptyList()
    private fun strings(value: Any?): List<String> = list(value).map { it.toString() }
    private fun texts(section: Map<String, Any?>, locale: String = "zh_cn"): Boolean =
        section[locale]?.toString()?.isNotBlank() == true
    private fun nonBlank(value: Any?): Boolean = value?.toString()?.isNotBlank() == true

    @Test
    fun `content thresholds and Chinese primary texts are met`() {
        val items = map(load("game/items.yml")["items"])
        val events = map(load("game/events.yml")["events"])
        val endings = map(load("game/endings.yml")["endings"])
        val eggs = map(load("game/easter_eggs.yml")["easter_eggs"])
        val stories = load("stories/zh_cn.yml")
        val lang = load("lang/zh_cn.yml")
        assertTrue(items.size >= 20, "物资不足 20 种")
        assertTrue(events.size >= 30, "事件不足 30 条")
        assertTrue(endings.size >= 6, "结局不足 6 个")
        assertTrue(eggs.size >= 4, "彩蛋不足 4 个")
        assertTrue(lang.isNotEmpty())
        assertFalse(Files.exists(Path.of("src/main/resources/lang/en.yml")), "默认发行包不应带英文提示文件")
        for ((id, raw) in items) {
            val item = map(raw)
            assertTrue(texts(map(item["name"])), "物品 $id 缺中文名")
            assertTrue(texts(map(item["description"])), "物品 $id 缺中文描述")
            assertTrue(item["material"].toString().isNotBlank())
        }
        for ((id, raw) in endings) {
            val ending = map(raw)
            assertTrue(texts(map(ending["title"])), "结局 $id 缺中文标题")
            assertTrue(texts(map(ending["text"])), "结局 $id 缺中文正文")
        }
        for ((id, raw) in eggs) {
            val egg = map(raw)
            assertTrue(texts(map(egg["name"])), "彩蛋 $id 缺中文名")
            assertTrue(texts(map(egg["hint"])), "彩蛋 $id 缺中文提示")
            assertTrue(texts(map(egg["source"])), "彩蛋 $id 缺出处")
            assertNotNull(map(stories["egg"])[id], "彩蛋 $id 缺解锁段落")
        }
    }

    @Test
    fun `ration journal paragraphs exist only for what was actually given`() {
        val system = map(load("stories/zh_cn.yml")["system"])
        val both = system["ration_summary_both"]?.toString() ?: ""
        val foodOnly = system["ration_summary_food_only"]?.toString() ?: ""
        val waterOnly = system["ration_summary_water_only"]?.toString() ?: ""
        val medkit = system["ration_medkit"]?.toString() ?: ""
        assertTrue(both.contains("{food}") && both.contains("{water}"), "双项配给段缺少食物或饮水占位符")
        assertTrue(foodOnly.contains("{food}") && !foodOnly.contains("{water}") && !foodOnly.contains("分了水") && !foodOnly.contains("瓶"))
        assertTrue(waterOnly.contains("{water}") && !waterOnly.contains("{food}") && !waterOnly.contains("分了汤") && !waterOnly.contains("罐"))
        assertTrue(medkit.contains("{name}"), "急救包段落缺少角色名占位符")
        assertFalse(system.containsKey("ration_summary"), "未分配时不应存在通用的零配给默认段落")
    }

    @Test
    fun `every event option outcome and effect reference resolves`() {
        val items = map(load("game/items.yml")["items"]).mapValues { ItemDef(it.key) }
        val events = map(load("game/events.yml")["events"])
        val stories = map(load("stories/zh_cn.yml")["events"])
        val endingIds = map(load("game/endings.yml")["endings"]).keys
        var outcomeCount = 0
        for ((id, raw) in events) {
            val event = map(raw)
            assertNotNull(stories[id], "事件 $id 缺少剧情")
            val story = map(stories[id])
            assertTrue(nonBlank(story["title"]), "事件 $id 缺中文标题")
            assertTrue(strings(story["narrations"]).isNotEmpty(), "事件 $id 缺旁白")
            assertTrue(strings(story["narrations"]).all { it.isNotBlank() })
            ConditionParser.compile(event["require"]?.toString() ?: "true")
            val options = list(event["options"])
            assertTrue(options.size in 1..4, "事件 $id 选项数不合法")
            val storyOptions = map(story["options"])
            for (rawOption in options) {
                val option = map(rawOption)
                val optionId = option["id"].toString()
                assertNotNull(storyOptions[optionId], "事件 $id 选项 $optionId 缺剧情")
                val optionStory = map(storyOptions[optionId])
                assertTrue(nonBlank(optionStory["text"]), "事件 $id 选项 $optionId 缺中文文本")
                ConditionParser.compile(option["require"]?.toString() ?: "true")
                val outcomes = list(option["outcomes"])
                if (option["action"]?.toString() != "expedition") assertTrue(outcomes.isNotEmpty(), "事件 $id 选项 $optionId 缺结果")
                val outcomeStory = map(optionStory["outcomes"])
                for (rawOutcome in outcomes) {
                    val outcome = map(rawOutcome)
                    val ref = outcome["ref"].toString()
                    assertTrue(nonBlank(outcomeStory[ref]), "事件 $id/$optionId 结果 $ref 缺中文文本")
                    val ending = outcome["ending"]?.toString().orEmpty()
                    if (ending.isNotEmpty()) assertTrue(ending in endingIds, "事件 $id 引用了未知结局 $ending")
                    for (effect in strings(outcome["effects"])) {
                        val error = EffectEngine.validate(effect, items)
                        assertEquals(null, error, "事件 $id/$optionId/$ref 效果错误：$error")
                    }
                    outcomeCount++
                }
            }
        }
        assertTrue(outcomeCount >= 60, "结果分支数量偏少：$outcomeCount")
    }

    @Test
    fun `all endings and eggs compile and reachable scenarios match`() {
        val endings = map(load("game/endings.yml")["endings"]).map { (id, raw) ->
            val m = map(raw); val def = EndingDef(id); val c = ConditionParser.compile(m["condition"].toString()); def.compiled = { ctx -> c.test(ctx) }; def
        }
        val eggs = map(load("game/easter_eggs.yml")["easter_eggs"]).map { (id, raw) ->
            val m = map(raw); val def = EggDef(id); val c = ConditionParser.compile(m["condition"].toString()); def.compiled = { ctx -> c.test(ctx) }; def
        }
        fun matched(session: GameSession, endingId: String? = null): Set<String> {
            val ctx = SessionContext(session, endingId)
            return endings.filter { it.matches(ctx) }.map { it.id }.toSet()
        }

        val base = GameSession(UUID.randomUUID())
        base.addItem("radio", 1); base.addItem("map", 1); base.setFlag("army_ready", 1); base.setFlag("army_arrived", 1); base.setFlag("perfect_rescue", 1)
        base.state = org.ymyu.thirtySecondsMC.model.GameState.RESULT
        base.endingId = "army_rescue"
        assertTrue("army_rescue" in matched(base))
        assertTrue(eggs.first { it.id == "perfect_rescue" }.matches(SessionContext(base, "army_rescue")))

        val mutants = GameSession(UUID.randomUUID()); mutants.day = 8
        mutants.character(Role.SON).add(Status.MUTANT)
        assertTrue("timmy_mutant" in matched(mutants))

        val family = GameSession(UUID.randomUUID()); family.day = 20
        assertTrue("family_survives" in matched(family))
        assertTrue("not_all_made_it" in matched(family))

        val lone = GameSession(UUID.randomUUID()); lone.day = 12
        lone.character(Role.DAD).kill(); lone.character(Role.MOM).kill(); lone.character(Role.DAUGHTER).kill()
        assertTrue("lone_survivor" in matched(lone))

        val crazy = GameSession(UUID.randomUUID()); crazy.day = 7
        Role.values().forEach { crazy.character(it).add(Status.CRAZY) }
        assertTrue("all_crazy" in matched(crazy))
        assertTrue(eggs.first { it.id == "all_madness" }.matches(SessionContext(crazy)))

        val dead = GameSession(UUID.randomUUID()); dead.day = 4
        Role.values().forEach { dead.character(it).kill() }
        assertEquals(setOf("all_dead"), matched(dead))

        val eggsSession = GameSession(UUID.randomUUID())
        eggsSession.setFlag("disco_roach", 1); eggsSession.setFlag("morse_decoded", 1); eggsSession.setFlag("tv_signal", 1)
        eggsSession.setFlag("cats_dancing", 1); eggsSession.setFlag("behind_map_opened", 1)
        eggsSession.addItem("gold_cat_statue", 1); eggsSession.addItem("teddy_bear", 1); eggsSession.addItem("photo_album", 1)
        val ctx = SessionContext(eggsSession)
        val unlocked = eggs.filter { it.matches(ctx) }.map { it.id }.toSet()
        assertTrue(unlocked.containsAll(setOf("disco_roach", "morse_code", "tv_channel", "dancing_cats", "hidden_behind_map", "golden_cat", "family_memory")))
    }
}
