package org.ymyu.thirtySecondsMC.model

import org.ymyu.thirtySecondsMC.game.ConditionContext
import java.util.EnumMap
import java.util.EnumSet
import java.util.Locale
import java.util.Random
import java.util.UUID

enum class Role(val id: String) {
    DAD("dad"), MOM("mom"), DAUGHTER("daughter"), SON("son");

    companion object {
        fun byId(id: String?): Role? {
            if (id == null) return null
            val normalized = id.trim().lowercase(Locale.ROOT)
            return values().firstOrNull { it.id == normalized }
        }
    }
}

enum class Status {
    SICK, HUNGRY, THIRSTY, HURT, CRAZY, MUTANT, DEAD, MISSING;

    companion object {
        fun byId(id: String?): Status? {
            if (id == null) return null
            return runCatching { valueOf(id.trim().uppercase(Locale.ROOT)) }.getOrNull()
        }
    }
}

/** 生存属性始终限制在 0..100；饥饿/口渴状态由对应数值推导，不单独存储。 */
class CharacterState(hunger: Int = 100, thirst: Int = 100, health: Int = 100, sanity: Int = 100) {
    var hunger: Int = clamp(hunger)
        set(value) { field = clamp(value) }
    var thirst: Int = clamp(thirst)
        set(value) { field = clamp(value) }
    var health: Int = clamp(health)
        set(value) {
            field = clamp(value)
            if (field <= 0) {
                statuses.add(Status.DEAD)
                statuses.remove(Status.MISSING)
            }
        }
    var sanity: Int = clamp(sanity)
        set(value) { field = clamp(value) }
    /** 连续没有分配到食物/饮水的天数；吃饭喝水会清零。 */
    var daysSinceFood: Int = 0
        set(value) { field = value.coerceAtLeast(0) }
    var daysSinceWater: Int = 0
        set(value) { field = value.coerceAtLeast(0) }
    val statuses: EnumSet<Status> = EnumSet.noneOf(Status::class.java)

    fun has(status: Status): Boolean = statuses.contains(status)
    fun isAlive(): Boolean = !has(Status.DEAD)
    fun isPresent(): Boolean = isAlive() && !has(Status.MISSING)
    fun isHungry(): Boolean = hunger < 25
    fun isThirsty(): Boolean = thirst < 25
    fun isSick(): Boolean = has(Status.SICK)
    fun isHurt(): Boolean = has(Status.HURT)
    fun isCrazy(): Boolean = has(Status.CRAZY)
    fun isMutant(): Boolean = has(Status.MUTANT)

    fun add(status: Status?) {
        when (status) {
            null -> return
            Status.HUNGRY -> { hunger = minOf(hunger, 10); return }
            Status.THIRSTY -> { thirst = minOf(thirst, 10); return }
            Status.DEAD -> {
                statuses.add(Status.DEAD)
                statuses.remove(Status.MISSING)
                health = 0
            }
            Status.MISSING -> {
                statuses.add(Status.MISSING)
                statuses.remove(Status.DEAD)
            }
            else -> statuses.add(status)
        }
    }

    fun remove(status: Status?) {
        when (status) {
            null -> return
            Status.HUNGRY -> { hunger = maxOf(hunger, 40); return }
            Status.THIRSTY -> { thirst = maxOf(thirst, 40); return }
            else -> statuses.remove(status)
        }
    }

    fun hasStatus(id: String?): Boolean = when (id?.lowercase(Locale.ROOT)) {
        "sick" -> isSick()
        "hurt" -> isHurt()
        "crazy", "mad" -> isCrazy()
        "mutant", "mutated" -> isMutant()
        "dead" -> has(Status.DEAD)
        "missing", "gone" -> has(Status.MISSING)
        "hungry" -> isHungry()
        "thirsty" -> isThirsty()
        "alive" -> isAlive()
        "present" -> isPresent()
        else -> Status.byId(id)?.let { has(it) } ?: false
    }

    fun kill() {
        health = 0
        add(Status.DEAD)
    }

    fun copyState(): CharacterState {
        val copy = CharacterState(hunger, thirst, health, sanity)
        copy.statuses.addAll(statuses)
        return copy
    }

    companion object {
        fun clamp(value: Int): Int = value.coerceIn(0, 100)
    }
}

class StoryVolume(var number: Int = 1, var title: String = "", val paragraphs: MutableList<String> = mutableListOf()) {
    companion object {
        /** 每天从新的一卷开始；手记默认打开最后一卷，因此事件书页总从当天第一页显示。 */
        fun startDayVolume(volumes: MutableList<StoryVolume>, text: String?): StoryVolume {
            if (volumes.isEmpty() || volumes.last().paragraphs.isNotEmpty()) {
                volumes.add(StoryVolume(volumes.size + 1, ""))
            }
            val current = volumes.last()
            if (!text.isNullOrBlank()) current.paragraphs.add(text)
            return current
        }
    }
}

class ItemDef(val id: String) {
    val name: MutableMap<String, String> = linkedMapOf()
    val description: MutableMap<String, String> = linkedMapOf()
    var material: String = "PAPER"
    var rarity: String = "common"
    var easter: Boolean = false
    var supplyWeight: Double = 0.0
    var category: String = "misc"
    var expeditionBonus: Double = 0.0
    var use: String = ""

    fun localizedName(locale: String): String = localized(name, locale, id)
    fun localizedDescription(locale: String): String = localized(description, locale, "")

    companion object {
        fun localized(values: Map<String, String>?, locale: String, fallback: String): String {
            if (values.isNullOrEmpty()) return fallback
            return values[locale] ?: values["en"] ?: values.values.firstOrNull() ?: fallback
        }
    }
}

class EventDef(val id: String) {
    var type: String = "generic"
    var weight: Double = 1.0
    var minDay: Int = 1
    var maxDay: Int = 100000
    /** 事件再次出现所需间隔天数；0 表示一局只出现一次。 */
    var recurrence: Int = 0
    var require: String = "true"
    var requireTest: ((ConditionContext) -> Boolean)? = null
    val options: MutableList<OptionDef> = mutableListOf()

    fun allowed(ctx: ConditionContext): Boolean = requireTest?.invoke(ctx) ?: true
    fun option(id: String): OptionDef? = options.firstOrNull { it.id == id }

    class OptionDef(val id: String) {
        var icon: String = "PAPER"
        var require: String = "true"
        var requireTest: ((ConditionContext) -> Boolean)? = null
        var action: String = ""
        var decision: String = ""
        val outcomes: MutableList<OutcomeDef> = mutableListOf()
        private val outcomesByRef: MutableMap<String, OutcomeDef> = linkedMapOf()

        fun allowed(ctx: ConditionContext): Boolean = requireTest?.invoke(ctx) ?: true
        fun outcome(ref: String): OutcomeDef? = outcomesByRef[ref]
        fun addOutcome(outcome: OutcomeDef) {
            outcomes.add(outcome)
            outcomesByRef[outcome.ref] = outcome
        }
    }

    class OutcomeDef(val ref: String, val weight: Double) {
        val effects: MutableList<String> = mutableListOf()
        var ending: String = ""
    }
}

class EndingDef(val id: String) {
    val title: MutableMap<String, String> = linkedMapOf()
    val text: MutableMap<String, String> = linkedMapOf()
    var priority: Int = 50
    var condition: String = "false"
    var compiled: ((ConditionContext) -> Boolean)? = null
    var rarity: String = "common"
    var icon: String = "PAPER"
    var endingPage: Boolean = true
    fun matches(ctx: ConditionContext): Boolean = compiled?.invoke(ctx) ?: false
}

class EggDef(val id: String) {
    val name: MutableMap<String, String> = linkedMapOf()
    val hint: MutableMap<String, String> = linkedMapOf()
    val source: MutableMap<String, String> = linkedMapOf()
    var condition: String = "false"
    var compiled: ((ConditionContext) -> Boolean)? = null
    var rarity: String = "rare"
    var icon: String = "NETHER_STAR"
    val rewards: MutableList<String> = mutableListOf()
    fun matches(ctx: ConditionContext): Boolean = compiled?.invoke(ctx) ?: false
}

enum class GameState { IDLE, SUPPLY, SHELTER, ENDING, RESULT }
enum class Stage { RATIONS, EVENTS, EVENT_CHOICE, EXPEDITION_PLAN, EVENING, FINISHED }

class ScavengeState {
    val points: MutableMap<Int, String> = linkedMapOf()
    val bag: MutableList<String> = mutableListOf()
    /** 已送回避难所的物资数量；当前背包在倒计时结束时再结算一次。 */
    var depositedCount: Int = 0
    var ticksLeft: Int = 0
    var finishing: Boolean = false
}

class ExpeditionPlan {
    var member: Role? = null
    val supplies: MutableSet<String> = linkedSetOf()
}

/** 配给计算：原版每名角色每餐消耗 1/4 罐（份），开罐后的零头保留到之后几天继续使用。 */
object RationMath {
    data class Usage(val cansUsed: Int, val carryAfter: Int)

    fun availableServings(cans: Int, carry: Int): Int = maxOf(0, cans) * 4 + carry.coerceIn(0, 3)

    fun plan(carry: Int, cans: Int, servings: Int): Usage {
        val safeCarry = carry.coerceIn(0, 3)
        require(servings >= 0) { "配给份数不能为负" }
        require(servings <= availableServings(cans, safeCarry)) { "库存份数不足" }
        if (servings <= safeCarry) return Usage(0, safeCarry - servings)
        val needed = servings - safeCarry
        val used = (needed + 3) / 4
        return Usage(used, used * 4 - needed)
    }
}

/** 每名玩家独立的可变游戏状态；只持久化插件自有字段（见 SessionCodec）。 */
class GameSession(val playerId: UUID) {
    var random: Random = Random()
    var state: GameState = GameState.IDLE
    var stage: Stage = Stage.RATIONS
    var day: Int = 1
        set(value) { field = maxOf(1, value) }
    val inventory: MutableMap<String, Int> = linkedMapOf()
    val characters: EnumMap<Role, CharacterState> = EnumMap(Role::class.java)
    val flags: MutableMap<String, Int> = linkedMapOf()
    val lastUsedDay: MutableMap<String, Int> = hashMapOf()
    val volumes: MutableList<StoryVolume> = mutableListOf()
    var eventsToday: Int = 0
        set(value) { field = maxOf(0, value) }
    var eventsDone: Int = 0
        set(value) { field = maxOf(0, value) }
    var pendingEventId: String? = null
    var successfulExpeditions: Int = 0
    var expeditionCount: Int = 0
    var defendedBunker: Int = 0
    var itemsBroughtBack: Int = 0
    var daysSurvived: Int = 0
    var yesDecisions: Int = 0
    var noDecisions: Int = 0
    var endingId: String? = null
    var endingTitle: String? = null
    var endingText: String? = null
    /** 已开罐/已开瓶但没吃完的份数（0..3），跨天保留。 */
    var foodCarry: Int = 0
        set(value) { field = value.coerceIn(0, 3) }
    var waterCarry: Int = 0
        set(value) { field = value.coerceIn(0, 3) }
    var scavenge: ScavengeState? = null
    var expeditionPlan: ExpeditionPlan? = null
    val rationFood: MutableSet<Role> = EnumSet.noneOf(Role::class.java)
    val rationWater: MutableSet<Role> = EnumSet.noneOf(Role::class.java)
    var medkitTarget: Role? = null

    init {
        Role.values().forEach { characters[it] = CharacterState() }
    }

    fun character(role: Role): CharacterState = characters.getValue(role)
    fun itemCount(id: String): Int = inventory[id] ?: 0
    fun addItem(id: String, amount: Int) {
        if (amount == 0) return
        val next = itemCount(id) + amount
        if (next <= 0) inventory.remove(id) else inventory[id] = next
    }
    fun takeItem(id: String, amount: Int): Int {
        val take = minOf(maxOf(0, amount), itemCount(id))
        if (take > 0) addItem(id, -take)
        return take
    }
    fun flag(key: String): Boolean = (flags[key] ?: 0) != 0
    fun flagValue(key: String): Int = flags[key] ?: 0
    fun setFlag(key: String, value: Int) { if (value == 0) flags.remove(key) else flags[key] = value }
    fun incFlag(key: String, delta: Int) { setFlag(key, flagValue(key) + delta) }
    fun aliveCount(): Int = Role.values().count { character(it).isPresent() }
    fun allAlive(): Boolean = Role.values().all { character(it).isPresent() }
    fun allCrazy(): Boolean {
        if (aliveCount() == 0) return false
        return Role.values().filter { character(it).isPresent() }.all { character(it).isCrazy() }
    }
}

class PlayerData(val uuid: UUID) {
    var session: GameSession? = null
    val unlockedEggs: MutableSet<String> = linkedSetOf()
    val seenEndings: MutableSet<String> = linkedSetOf()
    var gamesPlayed: Int = 0
        set(value) { field = maxOf(0, value) }
    var gamesCompleted: Int = 0
        set(value) { field = maxOf(0, value) }
    var bestDays: Int = 0
        set(value) { field = maxOf(0, value) }
    var totalDays: Int = 0
        set(value) { field = maxOf(0, value) }
    fun hasActiveSession(): Boolean = session != null && session?.state != GameState.IDLE
}
