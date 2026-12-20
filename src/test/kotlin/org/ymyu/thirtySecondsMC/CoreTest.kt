package org.ymyu.thirtySecondsMC

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.ymyu.thirtySecondsMC.data.SessionCodec
import org.ymyu.thirtySecondsMC.game.ConditionParser
import org.ymyu.thirtySecondsMC.game.EffectEngine
import org.ymyu.thirtySecondsMC.game.SessionContext
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.RationMath
import org.ymyu.thirtySecondsMC.model.Stage
import org.ymyu.thirtySecondsMC.model.Status
import org.ymyu.thirtySecondsMC.model.StoryVolume
import org.ymyu.thirtySecondsMC.ui.BookPaginator
import java.util.UUID

class ConditionParserTest {
    private fun evaluate(expression: String, session: GameSession, ending: String? = null): Boolean =
        ConditionParser.compile(expression).test(SessionContext(session, ending))

    @Test
    fun `arithmetic boolean and Chinese aliases work`() {
        val s = GameSession(UUID.randomUUID())
        s.day = 5
        s.addItem("radio", 1)
        s.setFlag("army_progress", 2)
        assertTrue(evaluate("day >= 5 and all_alive", s))
        assertTrue(evaluate("day ≥ 5 且 all_alive", s))
        assertTrue(evaluate("day < 5 或 has(\"radio\")", s))
        assertTrue(evaluate("has(\"radio\") and not flag(\"missing_flag\")", s))
        assertTrue(evaluate("flag_value(\"army_progress\") == 2", s))
        assertTrue(evaluate("day + 1 * 2 == 7 and 10 / 2 == 5", s))
        assertFalse(evaluate("has(\"radio\", 2)", s))
        assertTrue(evaluate("ending == \"army_rescue\"", s, "army_rescue"))
        assertTrue(evaluate("ending_is(\"army_rescue\")", s, "army_rescue"))
    }

    @Test
    fun `role status and alive functions work`() {
        val s = GameSession(UUID.randomUUID())
        s.character(Role.SON).add(Status.MUTANT)
        s.character(Role.DAD).kill()
        assertTrue(evaluate("status(\"son\", \"mutant\") and alive(\"son\")", s))
        assertFalse(evaluate("alive(\"dad\") or present(\"dad\")", s))
        assertTrue(evaluate("dead(\"dad\") and alive_count == 3", s))
        assertFalse(evaluate("all_alive", s))
        assertTrue(evaluate("any_alive", s))
    }

    @Test
    fun `invalid expressions are rejected at compile time`() {
        assertThrows<IllegalArgumentException> { ConditionParser.compile("day >= ") }
        assertThrows<IllegalArgumentException> { ConditionParser.compile("has(\"radio\"") }
        assertThrows<IllegalArgumentException> { ConditionParser.compile("day @ 3") }
        assertThrows<IllegalArgumentException> { ConditionParser.compile("1 and (2 + )") }
    }
}

class EffectEngineTest {
    @Test
    fun `item stats status flags and special effects apply`() {
        val s = GameSession(UUID.randomUUID())
        s.character(Role.DAD).hunger = 90
        s.character(Role.MOM).add(Status.HURT)
        EffectEngine.apply(s, listOf(
            "give:soup:2", "take:soup:1", "hunger:all:30", "health:mom:-200",
            "status:mom:add:sick", "status:all:add:crazy", "flag:set:army_signal",
            "flag:inc:army_progress:2", "flag:dec:army_progress", "defend:1"
        ))
        assertEquals(1, s.itemCount("soup"))
        assertEquals(100, s.character(Role.DAD).hunger)
        assertEquals(0, s.character(Role.MOM).health)
        assertTrue(s.character(Role.MOM).has(Status.DEAD))
        assertTrue(s.character(Role.MOM).has(Status.SICK))
        assertTrue(s.character(Role.DAD).isCrazy())
        assertTrue(s.flag("army_signal"))
        assertEquals(1, s.flagValue("army_progress"))
        assertEquals(1, s.defendedBunker)
        EffectEngine.apply(s, listOf("cure:all", "status:all:remove:crazy", "mutate:son", "missing:mom", "kill:dad"))
        assertFalse(s.character(Role.MOM).has(Status.SICK))
        assertFalse(s.character(Role.DAD).isCrazy())
        assertTrue(s.character(Role.SON).isMutant())
        assertTrue(s.character(Role.MOM).has(Status.MISSING))
        assertFalse(s.character(Role.DAD).isAlive())
    }

    @Test
    fun `derived hunger and thirst effects change the underlying stats`() {
        val s = GameSession(UUID.randomUUID())
        s.character(Role.SON).hunger = 80
        s.character(Role.SON).thirst = 75
        EffectEngine.apply(s, listOf("status:son:add:hungry", "status:son:add:thirsty"))
        assertTrue(s.character(Role.SON).isHungry())
        assertTrue(s.character(Role.SON).isThirsty())
        assertEquals(10, s.character(Role.SON).hunger)
        EffectEngine.apply(s, listOf("status:son:remove:hungry", "status:son:remove:thirsty"))
        assertFalse(s.character(Role.SON).isHungry())
        assertEquals(40, s.character(Role.SON).hunger)
    }

    @Test
    fun `effect validator catches bad data`() {
        val items = mapOf("soup" to org.ymyu.thirtySecondsMC.model.ItemDef("soup"))
        assertEquals(null, EffectEngine.validate("give:soup:2", items))
        assertNotNull(EffectEngine.validate("give:unknown:2", items))
        assertNotNull(EffectEngine.validate("give:soup:0", items))
        assertNotNull(EffectEngine.validate("health:everyone:10", items))
        assertNotNull(EffectEngine.validate("status:dad:explode:sick", items))
        assertNotNull(EffectEngine.validate("wat", items))
    }
}

class BookPaginatorTest {
    @Test
    fun `wrapped lines respect display width for Chinese and ASCII`() {
        val chinese = "末日之后，我们躲进了地下室。收音机里只剩下沙沙的电流声，但没有人愿意把它关掉。".repeat(30)
        val pages = BookPaginator.paginate(chinese, 36, 13, 250)
        assertTrue(pages.size > 3)
        for (page in pages) {
            assertTrue(page.length <= 250)
            val lines = page.split("\n")
            assertTrue(lines.size <= 13)
            for (line in lines) assertTrue(BookPaginator.displayWidth(line) <= 36, "行过宽: $line")
        }
        val english = "The quick brown fox jumps over the lazy dog. ".repeat(60)
        for (page in BookPaginator.paginate(english, 36, 13, 250)) {
            for (line in page.split("\n")) assertTrue(BookPaginator.displayWidth(line) <= 36)
        }
    }

    @Test
    fun `paragraphs blank lines formatting codes and overlong tokens survive`() {
        val text = "第一段 &a绿色文字&r 结束。\n\n第二段\n" + "A".repeat(700)
        val pages = BookPaginator.paginate(text, 36, 13, 250)
        assertTrue(pages.size >= 3)
        assertTrue(pages.joinToString("\n").contains("&a绿色文字&r"))
        assertTrue(pages.all { it.length <= 250 })
        val empty = BookPaginator.paginate("", 36, 13, 250)
        assertEquals(listOf(""), empty)
    }
}

class BookVolumeTest {
    @Test
    fun `each day opens as a fresh latest volume starting at that day header`() {
        val volumes = mutableListOf<StoryVolume>()
        volumes.add(StoryVolume(1, "").apply { paragraphs.add("开场白") })
        val day1 = StoryVolume.startDayVolume(volumes, "—— 第 1 天 ——")
        volumes.last().paragraphs.add("第一天事件")
        volumes.last().paragraphs.add("第一天结果")
        assertEquals(2, day1.number)
        assertEquals("—— 第 1 天 ——", volumes.last().paragraphs.first())

        val day2 = StoryVolume.startDayVolume(volumes, "—— 第 2 天 ——")
        volumes.last().paragraphs.add("第二天事件")
        assertEquals(3, day2.number)
        assertEquals(3, volumes.size)
        assertEquals(listOf("—— 第 2 天 ——", "第二天事件"), volumes.last().paragraphs)
        assertEquals(listOf("—— 第 1 天 ——", "第一天事件", "第一天结果"), volumes[1].paragraphs)
        // 最新一卷第一段永远是当天标题，事件书打开时从当前天第一页开始
        assertEquals("—— 第 2 天 ——", volumes.last().paragraphs.first())
    }

    @Test
    fun `starting the first day on an empty journal creates one volume with its header`() {
        val volumes = mutableListOf<StoryVolume>()
        StoryVolume.startDayVolume(volumes, "—— 第 1 天 ——")
        assertEquals(1, volumes.size)
        assertEquals(listOf("—— 第 1 天 ——"), volumes.last().paragraphs)
    }
}

class SessionCodecTest {
    @Test
    fun `round trip preserves all plugin fields`() {
        val id = UUID.randomUUID()
        val s = GameSession(id)
        s.state = GameState.SHELTER
        s.stage = Stage.EVENT_CHOICE
        s.day = 9
        s.eventsToday = 3
        s.eventsDone = 2
        s.pendingEventId = "radio_broadcast"
        s.addItem("soup", 4); s.addItem("radio", 1)
        s.setFlag("army_progress", 2); s.incFlag("army_progress", 1)
        s.lastUsedDay["knock_knock"] = 7
        s.character(Role.MOM).hunger = 33
        s.character(Role.MOM).thirst = 44
        s.character(Role.MOM).daysSinceFood = 3
        s.character(Role.MOM).daysSinceWater = 2
        s.character(Role.MOM).health = 55
        s.character(Role.MOM).sanity = 66
        s.character(Role.MOM).add(Status.SICK)
        s.character(Role.SON).add(Status.MUTANT)
        s.character(Role.DAD).kill()
        s.volumes.add(StoryVolume(1, "").apply { paragraphs.add("第一天"); paragraphs.add("第二天") })
        s.volumes.add(StoryVolume(2, "").apply { paragraphs.add("新的一卷") })
        s.expeditionCount = 4; s.successfulExpeditions = 2; s.defendedBunker = 1
        s.itemsBroughtBack = 6; s.daysSurvived = 8; s.yesDecisions = 5; s.noDecisions = 3
        s.foodCarry = 2; s.waterCarry = 1
        s.endingId = "army_rescue"; s.endingTitle = "军队救援"; s.endingText = "我们做到了"
        val restored = SessionCodec.decode(id, SessionCodec.encode(s))
        assertEquals(id, restored.playerId)
        assertEquals(GameState.SHELTER, restored.state)
        assertEquals(Stage.EVENT_CHOICE, restored.stage)
        assertEquals(9, restored.day)
        assertEquals("radio_broadcast", restored.pendingEventId)
        assertEquals(4, restored.itemCount("soup"))
        assertEquals(3, restored.flagValue("army_progress"))
        assertEquals(7, restored.lastUsedDay["knock_knock"])
        assertEquals(33, restored.character(Role.MOM).hunger)
        assertEquals(3, restored.character(Role.MOM).daysSinceFood)
        assertEquals(2, restored.character(Role.MOM).daysSinceWater)
        assertTrue(restored.character(Role.MOM).has(Status.SICK))
        assertTrue(restored.character(Role.SON).has(Status.MUTANT))
        assertFalse(restored.character(Role.DAD).isAlive())
        assertEquals(2, restored.volumes.size)
        assertEquals("新的一卷", restored.volumes[1].paragraphs[0])
        assertEquals("army_rescue", restored.endingId)
        assertEquals(2, restored.successfulExpeditions)
        assertEquals(2, restored.foodCarry)
        assertEquals(1, restored.waterCarry)
    }
}

class RationMathTest {
    @Test
    fun `four people share one can and one bottle per day`() {
        val food = RationMath.plan(0, 5, 4)
        assertEquals(1, food.cansUsed)
        assertEquals(0, food.carryAfter)
        assertEquals(20, RationMath.availableServings(5, 0))
    }

    @Test
    fun `opened can remainder carries across days without opening new cans`() {
        // 第 1 天 1 人喝 1/4：开 1 罐，余 3 份
        val day1 = RationMath.plan(0, 5, 1)
        assertEquals(1, day1.cansUsed)
        assertEquals(3, day1.carryAfter)
        // 第 2 天 3 人正好吃完余量，不用开新罐
        val day2 = RationMath.plan(day1.carryAfter, 4, 3)
        assertEquals(0, day2.cansUsed)
        assertEquals(0, day2.carryAfter)
        // 第 3 天 2 人：开 1 罐，余 2 份
        val day3 = RationMath.plan(day2.carryAfter, 4, 2)
        assertEquals(1, day3.cansUsed)
        assertEquals(2, day3.carryAfter)
        // 第 4 天 4 人：先用 2 份余量，再开 1 罐用 2 份，余 2 份
        val day4 = RationMath.plan(day3.carryAfter, 3, 4)
        assertEquals(1, day4.cansUsed)
        assertEquals(2, day4.carryAfter)
    }

    @Test
    fun `no allocation consumes nothing and unavailable servings are rejected`() {
        val none = RationMath.plan(0, 0, 0)
        assertEquals(0, none.cansUsed)
        assertEquals(0, none.carryAfter)
        assertThrows<IllegalArgumentException> { RationMath.plan(0, 0, 1) }
        assertThrows<IllegalArgumentException> { RationMath.plan(3, 1, 8) }
    }
}
