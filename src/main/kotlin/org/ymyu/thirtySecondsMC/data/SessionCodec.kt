package org.ymyu.thirtySecondsMC.data

import org.ymyu.thirtySecondsMC.model.CharacterState
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.Stage
import org.ymyu.thirtySecondsMC.model.Status
import org.ymyu.thirtySecondsMC.model.StoryVolume
import java.util.Locale
import java.util.UUID

/** 在 GameSession 与 YAML 友好的 Map 之间转换；只写入插件自有字段。 */
object SessionCodec {
    fun encode(s: GameSession): Map<String, Any?> {
        val root = linkedMapOf<String, Any?>()
        root["state"] = s.state.name
        root["stage"] = s.stage.name
        root["day"] = s.day
        root["events_today"] = s.eventsToday
        root["events_done"] = s.eventsDone
        s.pendingEventId?.let { root["pending_event"] = it }
        root["inventory"] = LinkedHashMap(s.inventory)
        root["flags"] = LinkedHashMap(s.flags)
        root["last_used_day"] = LinkedHashMap(s.lastUsedDay)
        val chars = linkedMapOf<String, Any?>()
        for (role in Role.values()) {
            val c = s.character(role)
            val cm = linkedMapOf<String, Any?>(
                "hunger" to c.hunger, "thirst" to c.thirst, "health" to c.health, "sanity" to c.sanity,
                "days_since_food" to c.daysSinceFood, "days_since_water" to c.daysSinceWater,
                "statuses" to c.statuses.map { it.name }
            )
            chars[role.id] = cm
        }
        root["characters"] = chars
        root["volumes"] = s.volumes.map { v ->
            linkedMapOf<String, Any?>("number" to v.number, "title" to v.title, "paragraphs" to ArrayList(v.paragraphs))
        }
        root["expedition_count"] = s.expeditionCount
        root["successful_expeditions"] = s.successfulExpeditions
        root["defended_bunker"] = s.defendedBunker
        root["items_brought_back"] = s.itemsBroughtBack
        root["days_survived"] = s.daysSurvived
        root["yes_decisions"] = s.yesDecisions
        root["no_decisions"] = s.noDecisions
        root["food_carry"] = s.foodCarry
        root["water_carry"] = s.waterCarry
        s.endingId?.let { root["ending_id"] = it }
        s.endingTitle?.let { root["ending_title"] = it }
        s.endingText?.let { root["ending_text"] = it }
        return root
    }

    fun decode(playerId: UUID, root: Map<String, Any?>?): GameSession {
        val s = GameSession(playerId)
        if (root == null) return s
        s.state = enumValue(root["state"], GameState.IDLE)
        s.stage = enumValue(root["stage"], Stage.RATIONS)
        s.day = intValue(root["day"], 1)
        s.eventsToday = intValue(root["events_today"], 0)
        s.eventsDone = intValue(root["events_done"], 0)
        root["pending_event"]?.let { s.pendingEventId = it.toString() }
        (root["inventory"] as? Map<*, *>)?.forEach { (k, v) -> val n = intValue(v, 0); if (n > 0) s.inventory[k.toString()] = n }
        (root["flags"] as? Map<*, *>)?.forEach { (k, v) -> val n = intValue(v, 0); if (n != 0) s.flags[k.toString()] = n }
        (root["last_used_day"] as? Map<*, *>)?.forEach { (k, v) -> s.lastUsedDay[k.toString()] = intValue(v, 0) }
        (root["characters"] as? Map<*, *>)?.let { chars ->
            for (role in Role.values()) {
                val cm = chars[role.id] as? Map<*, *> ?: continue
                val c = s.character(role)
                c.hunger = intValue(cm["hunger"], 100)
                c.thirst = intValue(cm["thirst"], 100)
                c.health = intValue(cm["health"], 100)
                c.sanity = intValue(cm["sanity"], 100)
                c.daysSinceFood = intValue(cm["days_since_food"], 0)
                c.daysSinceWater = intValue(cm["days_since_water"], 0)
                (cm["statuses"] as? List<*>)?.forEach { item ->
                    Status.byId(item.toString())?.takeIf { it != Status.HUNGRY && it != Status.THIRSTY }?.let { c.add(it) }
                }
            }
        }
        s.volumes.clear()
        (root["volumes"] as? List<*>)?.forEach { rawVol ->
            val vm = rawVol as? Map<*, *> ?: return@forEach
            val volume = StoryVolume(intValue(vm["number"], s.volumes.size + 1), vm["title"]?.toString() ?: "")
            (vm["paragraphs"] as? List<*>)?.forEach { volume.paragraphs.add(it.toString()) }
            s.volumes.add(volume)
        }
        s.expeditionCount = intValue(root["expedition_count"], 0)
        s.successfulExpeditions = intValue(root["successful_expeditions"], 0)
        s.defendedBunker = intValue(root["defended_bunker"], 0)
        s.itemsBroughtBack = intValue(root["items_brought_back"], 0)
        s.daysSurvived = intValue(root["days_survived"], 0)
        s.yesDecisions = intValue(root["yes_decisions"], 0)
        s.noDecisions = intValue(root["no_decisions"], 0)
        s.foodCarry = intValue(root["food_carry"], 0)
        s.waterCarry = intValue(root["water_carry"], 0)
        s.endingId = root["ending_id"]?.toString()
        s.endingTitle = root["ending_title"]?.toString()
        s.endingText = root["ending_text"]?.toString()
        return s
    }

    private fun intValue(value: Any?, fallback: Int): Int = when (value) {
        is Number -> value.toInt()
        is String -> value.toIntOrNull() ?: fallback
        else -> fallback
    }

    private inline fun <reified E : Enum<E>> enumValue(value: Any?, fallback: E): E =
        value?.let { runCatching { enumValueOf<E>(it.toString().uppercase(Locale.ROOT)) }.getOrNull() } ?: fallback
}
