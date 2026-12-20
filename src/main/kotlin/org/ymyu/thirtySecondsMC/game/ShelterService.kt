package org.ymyu.thirtySecondsMC.game

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.CharacterState
import org.ymyu.thirtySecondsMC.model.EndingDef
import org.ymyu.thirtySecondsMC.model.EventDef
import org.ymyu.thirtySecondsMC.model.ExpeditionPlan
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.PlayerData
import org.ymyu.thirtySecondsMC.model.RationMath
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.Stage
import org.ymyu.thirtySecondsMC.model.Status
import org.ymyu.thirtySecondsMC.ui.BookService
import org.ymyu.thirtySecondsMC.ui.UIType
import org.ymyu.thirtySecondsMC.util.ItemBuilder
import java.util.Random
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * 避难所日循环：晨间配给、带箱子选项的权重事件、远征、晚间结算、
 * 结局判定，以及每个事件前的自动存档。
 */
class ShelterService(private val plugin: ThirtySecondsMC) {
    private val optionSlots = mapOf(
        1 to intArrayOf(13), 2 to intArrayOf(12, 14), 3 to intArrayOf(10, 13, 16), 4 to intArrayOf(10, 12, 14, 16)
    )
    private val expeditionCharSlots = intArrayOf(10, 12, 14, 16)
    private val expeditionSupplySlots = intArrayOf(19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34)
    private data class BookReturn(val session: GameSession, val eventId: String, var openedAt: Long)
    private val pendingBookReturns = ConcurrentHashMap<UUID, BookReturn>()
    private val bookReturnGraceMs = 500L

    // ------------------------------------------------------------------ 新开局与天数推进

    fun prepareShelter(session: GameSession, broughtCount: Int, early: Boolean) {
        session.state = GameState.SHELTER
        session.stage = Stage.RATIONS
        session.day = plugin.configManager.startDay
        session.eventsToday = 0
        session.eventsDone = 0
        session.pendingEventId = null
        session.daysSurvived = 0
        session.medkitTarget = null
        val locale = plugin.lang.locale
        plugin.journal.append(session, plugin.stories.formatted(locale, "system.scavenge_done", "count", broughtCount,
            "early", plugin.lang.tr(if (early) "supply.word_early" else "supply.word_ontime")))
        appendDayHeader(session)
    }

    fun prepareFullGear(session: GameSession) {
        session.state = GameState.SHELTER
        session.stage = Stage.RATIONS
        session.day = plugin.configManager.startDay
        session.eventsToday = 0
        session.eventsDone = 0
        session.pendingEventId = null
        session.daysSurvived = 0
        session.medkitTarget = null
        val locale = plugin.lang.locale
        plugin.journal.append(session, plugin.stories.formatted(locale, "system.fullgear_start"))
        appendDayHeader(session)
    }

    private fun appendDayHeader(session: GameSession) {
        plugin.journal.startDayVolume(session, plugin.stories.formatted(plugin.lang.locale, "system.day_header", "day", session.day))
    }

    private fun rollEventsToday(session: GameSession): Int {
        if (!plugin.configManager.randomEventsPerDay) return plugin.configManager.eventsPerDay
        val min = plugin.configManager.eventsPerDayMin
        val max = plugin.configManager.eventsPerDayMax
        return min + session.random.nextInt(maxOf(1, max - min + 1))
    }

    // ------------------------------------------------------------------ 晨间配给

    fun openRations(player: Player, session: GameSession) {
        if (session.state != GameState.SHELTER) return
        if (session.stage != Stage.RATIONS) { reopenCurrent(player, session); return }
        val title = plugin.lang.tr("ration.title", "day", session.day)
        if (plugin.ui.isOpen(player, UIType.RATION)) {
            plugin.ui.topInventory(player, UIType.RATION)?.let { paintRations(it, session) }
            return
        }
        plugin.ui.open(player, UIType.RATION, title, 6) { inv -> paintRations(inv, session) }
    }

    /** 避难所储藏室：集中展示已经存入的所有物资，并作为搜刮结算后的第一站。 */
    fun openStorage(player: Player, session: GameSession) {
        if (session.state != GameState.SHELTER) return
        val title = plugin.lang.tr("storage.title", "day", session.day)
        if (plugin.ui.isOpen(player, UIType.STORAGE)) {
            plugin.ui.topInventory(player, UIType.STORAGE)?.let { paintStorage(it, session) }
            return
        }
        plugin.ui.open(player, UIType.STORAGE, title, 6) { inv -> paintStorage(inv, session) }
    }

    private fun paintStorage(inv: Inventory, session: GameSession) {
        for (i in 0 until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        val locale = plugin.lang.locale
        var types = 0
        var total = 0
        var slot = 9
        for (def in plugin.gameData.items.values) {
            val count = session.itemCount(def.id)
            if (count <= 0) continue
            types++
            total += count
            if (slot <= 44) {
                inv.setItem(slot, storageItem(def, count, locale))
                slot++
            }
        }
        inv.setItem(4, ItemBuilder.make(Material.CHEST, plugin.lang.tr("storage.header"), listOf(
            plugin.lang.tr("storage.header_count", "types", types, "total", total),
            plugin.lang.tr("storage.header_hint")
        )))
        inv.setItem(49, ItemBuilder.make(Material.EMERALD, plugin.lang.tr("storage.confirm"), listOf(
            plugin.lang.tr("storage.confirm_lore")
        )))
    }

    private fun storageItem(def: ItemDef, count: Int, locale: String): ItemStack {
        val lore = mutableListOf<String>()
        val desc = def.localizedDescription(locale)
        if (desc.isNotEmpty()) lore.add(plugin.lang.color("&7$desc"))
        if (def.use.isNotBlank()) lore.add(plugin.lang.tr("storage.item_use", "use", def.use))
        lore.add(plugin.lang.tr("storage.item_rarity", "rarity", plugin.lang.tr("rarity.${def.rarity}")))
        return ItemBuilder.make(def.material,
            plugin.lang.tr("storage.item_name", "name", def.localizedName(locale), "count", count),
            lore, count.coerceIn(1, 64))
    }

    fun handleStorageClick(player: Player, session: GameSession, slot: Int, top: Inventory) {
        if (session.state != GameState.SHELTER || session.stage != Stage.RATIONS) return
        if (slot == 49) {
            plugin.ui.closeIfType(player, UIType.STORAGE)
            openRations(player, session)
        }
    }

    /** 玩家直接关闭储藏室时，自动回到配给界面，避免卡在无界面状态。 */
    fun handleStorageClose(player: Player, session: GameSession) {
        if (session.state != GameState.SHELTER || session.stage != Stage.RATIONS) return
        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            if (player.isOnline && plugin.playerData.get(player).session === session &&
                session.state == GameState.SHELTER && session.stage == Stage.RATIONS &&
                plugin.ui.context(player) == null) {
                openRations(player, session)
            }
        }, 1L)
    }

    private fun paintRations(inv: Inventory, session: GameSession) {
        for (i in 0 until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        val foodId = plugin.configManager.foodItem
        val waterId = plugin.configManager.waterItem
        val soupStock = session.itemCount(foodId)
        val waterStock = session.itemCount(waterId)
        val foodServings = RationMath.availableServings(soupStock, session.foodCarry)
        val waterServings = RationMath.availableServings(waterStock, session.waterCarry)
        val foodCount = session.rationFood.size
        val waterCount = session.rationWater.size
        val presentRoles = Role.values().filter { session.character(it).isPresent() }
        val medkitRole = session.medkitTarget?.takeIf { role ->
            val c = session.character(role)
            c.isPresent() && (c.isHurt() || c.isSick()) && session.itemCount("firstaid") > 0
        }
        val headerLore = mutableListOf<String>()
        headerLore.add(plugin.lang.tr("ration.food_stock", "count", soupStock))
        if (session.foodCarry > 0) headerLore.add(plugin.lang.tr("ration.food_carry", "carry", session.foodCarry))
        headerLore.add(plugin.lang.tr("ration.water_stock", "count", waterStock))
        if (session.waterCarry > 0) headerLore.add(plugin.lang.tr("ration.water_carry", "carry", session.waterCarry))
        if (foodCount + waterCount + (if (medkitRole != null) 1 else 0) > 0) {
            val parts = mutableListOf<String>()
            if (foodCount > 0) parts.add(plugin.lang.tr("ration.plan_food_part", "count", foodCount))
            if (waterCount > 0) parts.add(plugin.lang.tr("ration.plan_water_part", "count", waterCount))
            if (medkitRole != null) parts.add(plugin.lang.tr("ration.plan_medkit_part", "name", plugin.lang.tr("role.${medkitRole.id}")))
            headerLore.add(plugin.lang.tr("ration.planned_line", "plan", parts.joinToString(" · ")))
        } else {
            headerLore.add(plugin.lang.tr("ration.no_selection"))
            headerLore.add(plugin.lang.tr("ration.help"))
        }
        inv.setItem(4, ItemBuilder.make(Material.CLOCK, plugin.lang.tr("ration.day_title", "day", session.day), headerLore))
        for ((i, role) in Role.values().withIndex()) {
            val base = 9 + i * 9
            val c = session.character(role)
            inv.setItem(base + 1, characterItem(role, c))
            if (!c.isPresent()) {
                val unavailable = ItemBuilder.make(Material.BARRIER, plugin.lang.tr("ration.unavailable"),
                    listOf(plugin.lang.tr("ration.unavailable_lore")))
                inv.setItem(base + 3, unavailable); inv.setItem(base + 5, unavailable)
                continue
            }
            val foodSelected = role in session.rationFood
            val waterSelected = role in session.rationWater
            inv.setItem(base + 3, rationButton(plugin.gameData.getItem(foodId), foodSelected, true,
                plugin.lang.tr("ration.food_name"), plugin.configManager.foodRestore, foodServings))
            inv.setItem(base + 5, rationButton(plugin.gameData.getItem(waterId), waterSelected, false,
                plugin.lang.tr("ration.water_name"), plugin.configManager.waterRestore, waterServings))
            if (c.isHurt() || c.isSick()) {
                if (session.itemCount("firstaid") > 0) {
                    val medkitSelected = session.medkitTarget == role
                    val kit = plugin.gameData.getItem("firstaid")
                    val display = plugin.lang.tr(if (medkitSelected) "ration.medkit_selected" else "ration.medkit_button",
                        "name", plugin.lang.tr("role.${role.id}"))
                    inv.setItem(base + 7, ItemBuilder.make(kit?.material ?: "PAPER",
                        (if (medkitSelected) "&a" else "&e") + display,
                        listOf(plugin.lang.tr("ration.medkit_lore"), plugin.lang.tr(if (medkitSelected) "ration.toggle_off" else "ration.toggle_on")),
                        1, medkitSelected))
                } else {
                    inv.setItem(base + 7, ItemBuilder.make(Material.BARRIER, plugin.lang.tr("ration.medkit_none"),
                        listOf(plugin.lang.tr("ration.medkit_none_lore"))))
                }
            }
        }
        inv.setItem(48, ItemBuilder.make(Material.BARRIER, plugin.lang.tr("ration.clear"), listOf(plugin.lang.tr("ration.clear_lore"))))
        inv.setItem(45, ItemBuilder.make(Material.CHEST, plugin.lang.tr("ration.storage_button"), listOf(plugin.lang.tr("ration.storage_lore"))))
        val allFoodSelected = presentRoles.isNotEmpty() && presentRoles.all { it in session.rationFood }
        val allWaterSelected = presentRoles.isNotEmpty() && presentRoles.all { it in session.rationWater }
        val foodDef = plugin.gameData.getItem(foodId)
        val waterDef = plugin.gameData.getItem(waterId)
        inv.setItem(46, ItemBuilder.make(foodDef?.material ?: "MUSHROOM_STEW", "&e" + plugin.lang.tr("ration.all_food"), listOf(
            plugin.lang.tr("ration.all_food_lore", "count", foodServings),
            plugin.lang.tr(if (allFoodSelected) "ration.toggle_off" else "ration.toggle_on")
        ), 1, allFoodSelected))
        inv.setItem(47, ItemBuilder.make(waterDef?.material ?: "POTION", "&e" + plugin.lang.tr("ration.all_water"), listOf(
            plugin.lang.tr("ration.all_water_lore", "count", waterServings),
            plugin.lang.tr(if (allWaterSelected) "ration.toggle_off" else "ration.toggle_on")
        ), 1, allWaterSelected))
        val confirmLore = mutableListOf<String>()
        if (foodCount + waterCount == 0 && medkitRole == null) {
            // 原版没有“已选 0 份”这种提示：没分配时明确说明会跳过今天的配给即可
            confirmLore.add(plugin.lang.tr("ration.no_selection"))
            confirmLore.add(plugin.lang.tr("ration.no_selection_confirm"))
        } else {
            if (foodCount > 0) {
                val plan = RationMath.plan(session.foodCarry, soupStock, foodCount)
                confirmLore.add(when {
                    plan.cansUsed == 0 -> plugin.lang.tr("ration.confirm_food_carry", "people", foodCount)
                    plan.carryAfter == 0 -> plugin.lang.tr("ration.confirm_food_line_empty", "people", foodCount, "cans", plan.cansUsed)
                    else -> plugin.lang.tr("ration.confirm_food_line", "people", foodCount, "cans", plan.cansUsed, "carry", plan.carryAfter)
                })
            }
            if (waterCount > 0) {
                val plan = RationMath.plan(session.waterCarry, waterStock, waterCount)
                confirmLore.add(when {
                    plan.cansUsed == 0 -> plugin.lang.tr("ration.confirm_water_carry", "people", waterCount)
                    plan.carryAfter == 0 -> plugin.lang.tr("ration.confirm_water_line_empty", "people", waterCount, "cans", plan.cansUsed)
                    else -> plugin.lang.tr("ration.confirm_water_line", "people", waterCount, "cans", plan.cansUsed, "carry", plan.carryAfter)
                })
            }
            if (medkitRole != null) confirmLore.add(plugin.lang.tr("ration.confirm_medkit_line", "name", plugin.lang.tr("role.${medkitRole.id}")))
            confirmLore.add(plugin.lang.tr("ration.confirm_lore"))
        }
        inv.setItem(49, ItemBuilder.make(Material.EMERALD, plugin.lang.tr("ration.confirm"), confirmLore))
    }

    private fun rationButton(def: ItemDef?, selected: Boolean, food: Boolean, fallbackName: String, restore: Int, servings: Int): ItemStack {
        val material = def?.material ?: if (food) "MUSHROOM_STEW" else "POTION"
        val itemName = def?.localizedName(plugin.lang.locale) ?: fallbackName
        val display = plugin.lang.tr(if (selected) "ration.selected_button" else "ration.select_button", "name", itemName)
        val lore = listOf(
            plugin.lang.tr("ration.restore_lore", "value", restore),
            plugin.lang.tr("ration.stock_lore", "count", servings),
            plugin.lang.tr(if (selected) "ration.toggle_off" else "ration.toggle_on")
        )
        return ItemBuilder.make(material, "&e$display", lore, 1, selected)
    }

    fun handleRationClick(player: Player, session: GameSession, slot: Int, top: Inventory) {
        if (session.state != GameState.SHELTER || session.stage != Stage.RATIONS) return
        when (slot) {
            45 -> { openStorage(player, session); return }
            46 -> { toggleAllRation(player, session, true, top); return }
            47 -> { toggleAllRation(player, session, false, top); return }
            48 -> {
                session.rationFood.clear(); session.rationWater.clear(); session.medkitTarget = null
                paintRations(top, session); return
            }
            49 -> { confirmRations(player, session); return }
        }
        val row = slot / 9
        val col = slot % 9
        // 第 0 行是标题信息，四名角色分别位于第 1..4 行
        val roleIndex = row - 1
        if (roleIndex !in Role.values().indices || (col != 3 && col != 5 && col != 7)) return
        val role = Role.values()[roleIndex]
        if (!session.character(role).isPresent()) { plugin.lang.msg(player, "ration.unavailable"); return }
        if (col == 7) {
            val c = session.character(role)
            if (!c.isHurt() && !c.isSick()) return
            if (session.itemCount("firstaid") <= 0) {
                plugin.lang.msg(player, "ration.medkit_none"); return
            }
            session.medkitTarget = if (session.medkitTarget == role) null else role
            paintRations(top, session)
            return
        }
        val food = col == 3
        val plan = if (food) session.rationFood else session.rationWater
        val itemId = if (food) plugin.configManager.foodItem else plugin.configManager.waterItem
        val carry = if (food) session.foodCarry else session.waterCarry
        val servings = RationMath.availableServings(session.itemCount(itemId), carry)
        if (role in plan) plan.remove(role)
        else {
            if (plan.size >= servings) {
                plugin.lang.msg(player, "ration.not_enough", "item", plugin.lang.tr(if (food) "ration.food_name" else "ration.water_name"))
                return
            }
            plan.add(role)
        }
        paintRations(top, session)
    }

    /** 原版“给所有人分配食物/饮水”的快捷操作：已全员选中则全部取消；份数够时一次选中所有在场角色。 */
    private fun toggleAllRation(player: Player, session: GameSession, food: Boolean, top: Inventory) {
        val present = Role.values().filter { session.character(it).isPresent() }
        if (present.isEmpty()) return
        val plan = if (food) session.rationFood else session.rationWater
        if (present.all { it in plan }) {
            plan.removeAll(present.toSet())
            paintRations(top, session)
            return
        }
        val itemId = if (food) plugin.configManager.foodItem else plugin.configManager.waterItem
        val carry = if (food) session.foodCarry else session.waterCarry
        val servings = RationMath.availableServings(session.itemCount(itemId), carry)
        if (present.size > servings) {
            plugin.lang.msg(player, "ration.not_enough", "item", plugin.lang.tr(if (food) "ration.food_name" else "ration.water_name"))
            return
        }
        plan.addAll(present)
        paintRations(top, session)
    }

    private fun confirmRations(player: Player, session: GameSession) {
        val foodId = plugin.configManager.foodItem
        val waterId = plugin.configManager.waterItem
        val foodCount = session.rationFood.size
        val waterCount = session.rationWater.size
        if (foodCount > RationMath.availableServings(session.itemCount(foodId), session.foodCarry) ||
            waterCount > RationMath.availableServings(session.itemCount(waterId), session.waterCarry)) {
            plugin.lang.msg(player, "ration.not_enough", "item", plugin.lang.tr("ration.food_name")); return
        }
        // 原版配给：每名角色每餐 1/4 罐；4 人分 1 罐，开罐后的零头（1..3 份）留到以后几天继续分
        val foodPlan = RationMath.plan(session.foodCarry, session.itemCount(foodId), foodCount)
        val waterPlan = RationMath.plan(session.waterCarry, session.itemCount(waterId), waterCount)
        session.takeItem(foodId, foodPlan.cansUsed); session.takeItem(waterId, waterPlan.cansUsed)
        session.foodCarry = foodPlan.carryAfter; session.waterCarry = waterPlan.carryAfter
        // 记录连续断粮/断水天数：原版只给实际吃到/喝到的人清零，没分到的人第二天继续累计
        for (role in Role.values()) {
            val c = session.character(role)
            if (!c.isPresent()) continue
            if (role in session.rationFood) {
                c.daysSinceFood = 0
                c.hunger += plugin.configManager.foodRestore
                c.sanity += plugin.configManager.sanityFromRation
            } else {
                c.daysSinceFood += 1
            }
            if (role in session.rationWater) {
                c.daysSinceWater = 0
                c.thirst += plugin.configManager.waterRestore
            } else {
                c.daysSinceWater += 1
            }
        }
        // 急救包同时只能指定一人（与原版 MedkitTarget 一致），确认时消耗 1 个并处理其伤病
        val medkitRole = session.medkitTarget?.takeIf { role ->
            val c = session.character(role)
            c.isPresent() && (c.isHurt() || c.isSick()) && session.itemCount("firstaid") > 0
        }
        if (medkitRole != null) {
            session.takeItem("firstaid", 1)
            val c = session.character(medkitRole)
            c.remove(Status.HURT); c.remove(Status.SICK); c.health = 100
        }
        session.rationFood.clear(); session.rationWater.clear(); session.medkitTarget = null
        // 只记录实际发生的配给；一样都没分时不写任何“分了 0 瓶/0 人份”的流水账
        val locale = plugin.lang.locale
        when {
            foodCount > 0 && waterCount > 0 -> plugin.journal.append(session,
                plugin.stories.formatted(locale, "system.ration_summary_both", "food", foodCount, "water", waterCount))
            foodCount > 0 -> plugin.journal.append(session,
                plugin.stories.formatted(locale, "system.ration_summary_food_only", "food", foodCount))
            waterCount > 0 -> plugin.journal.append(session,
                plugin.stories.formatted(locale, "system.ration_summary_water_only", "water", waterCount))
        }
        if (medkitRole != null) {
            plugin.journal.append(session, plugin.stories.formatted(locale, "system.ration_medkit",
                "name", plugin.lang.tr("role.${medkitRole.id}")))
        }
        session.eventsToday = rollEventsToday(session)
        session.eventsDone = 0
        session.pendingEventId = null
        session.stage = Stage.EVENTS
        val profile = plugin.playerData.get(player)
        plugin.eggs.check(player, session, profile)
        plugin.playerData.save(profile)
        plugin.ui.closeIfType(player, UIType.RATION)
        scheduleNextEvent(player.uniqueId, session)
    }

    // ------------------------------------------------------------------ 事件抽取与剧情写入

    private fun scheduleNextEvent(playerId: UUID, session: GameSession) {
        Bukkit.getScheduler().runTaskLater(plugin, Runnable {
            val online = Bukkit.getPlayer(playerId) ?: return@Runnable
            if (online.isOnline) {
                val data = plugin.playerData.get(playerId)
                if (data.session === session && session.state == GameState.SHELTER) continueToNextEvent(online, session)
            }
        }, 1L)
    }

    fun continueToNextEvent(player: Player, session: GameSession) {
        if (session.state != GameState.SHELTER) return
        when (session.stage) {
            Stage.EVENT_CHOICE -> {
                val pending = session.pendingEventId?.let { plugin.gameData.getEvent(it) }
                if (pending != null) { reopenEventChoice(player, session, pending) }
                else { session.stage = Stage.EVENTS; continueToNextEvent(player, session) }
                return
            }
            Stage.EXPEDITION_PLAN -> { openExpeditionUI(player, session); return }
            Stage.EVENING -> { runEvening(player, session); return }
            Stage.RATIONS -> { openRations(player, session); return }
            else -> Unit
        }
        if (session.eventsDone >= session.eventsToday) { session.stage = Stage.EVENING; runEvening(player, session); return }
        val event = chooseEvent(session)
        if (event == null) {
            session.eventsDone = session.eventsToday
            session.stage = Stage.EVENING
            plugin.playerData.save(player.uniqueId)
            runEvening(player, session); return
        }
        val locale = plugin.lang.locale
        // 不把手记事件标题写进正文：原版翻开日记时先看到的是当事人的叙述，标题会提前泄露接下来要面对什么
        plugin.journal.append(session, plugin.stories.randomFormatted(locale, "events.${event.id}.narrations", session.random))
        session.lastUsedDay[event.id] = session.day
        session.eventsDone += 1
        session.pendingEventId = event.id
        session.stage = Stage.EVENT_CHOICE
        val profile = plugin.playerData.get(player)
        plugin.playerData.save(profile)
        presentEventStory(player, session, event)
    }

    /** 事件确定后立刻打开手记；合上书后玩家任意移动/按键都会自动回到选项箱子。 */
    private fun presentEventStory(player: Player, session: GameSession, event: EventDef) {
        clearBookReturn(player.uniqueId)
        plugin.books.openJournal(player, session)
        pendingBookReturns[player.uniqueId] = BookReturn(session, event.id, System.currentTimeMillis())
    }

    fun clearBookReturn(playerId: UUID) {
        pendingBookReturns.remove(playerId)
    }

    /** 由移动、视角、交互、按键、潜行、切换物品、丢弃等监听器调用；事件箱子只能由盒外输入触发。 */
    fun onPlayerActivity(player: Player) {
        val pending = pendingBookReturns[player.uniqueId] ?: return
        val profile = plugin.playerData.get(player)
        val session = pending.session
        val valid = profile.session === session && session.state == GameState.SHELTER &&
            session.stage == Stage.EVENT_CHOICE && session.pendingEventId == pending.eventId &&
            plugin.gameData.getEvent(pending.eventId) != null
        if (!valid) { pendingBookReturns.remove(player.uniqueId, pending); return }
        if (System.currentTimeMillis() - pending.openedAt < bookReturnGraceMs) return
        if (!pendingBookReturns.remove(player.uniqueId, pending)) return
        val event = plugin.gameData.getEvent(pending.eventId) ?: return
        Bukkit.getScheduler().runTask(plugin, Runnable {
            if (!player.isOnline) return@Runnable
            if (plugin.playerData.get(player).session === session && session.state == GameState.SHELTER &&
                session.stage == Stage.EVENT_CHOICE && session.pendingEventId == pending.eventId) {
                openEventChoice(player, session, event)
            }
        })
    }

    /** 续档/重开界面时：如果手记还处于刚打开未返回的状态，就重新打开手记，否则直接打开选项箱子。 */
    private fun reopenEventChoice(player: Player, session: GameSession, event: EventDef) {
        val pending = pendingBookReturns[player.uniqueId]
        if (pending != null && pending.eventId == event.id && pending.session === session &&
            session.state == GameState.SHELTER && session.stage == Stage.EVENT_CHOICE &&
            session.pendingEventId == event.id) {
            pending.openedAt = System.currentTimeMillis()
            plugin.books.openJournal(player, session)
        } else {
            pendingBookReturns.remove(player.uniqueId)
            openEventChoice(player, session, event)
        }
    }

    private fun chooseEvent(session: GameSession): EventDef? {
        val ctx = SessionContext(session, null)
        val candidates = mutableListOf<EventDef>()
        var total = 0.0
        for (event in plugin.gameData.events.values) {
            if (!isEligible(session, event, ctx)) continue
            if (event.options.none { it.allowed(ctx) }) continue
            candidates.add(event); total += event.weight
        }
        if (candidates.isEmpty() || total <= 0) return null
        var roll = session.random.nextDouble() * total
        for (event in candidates) { roll -= event.weight; if (roll < 0) return event }
        return candidates.last()
    }

    private fun isEligible(session: GameSession, event: EventDef, ctx: SessionContext): Boolean {
        if (event.weight <= 0) return false
        val day = session.day
        if (day < event.minDay || day > event.maxDay) return false
        val last = session.lastUsedDay[event.id]
        if (last != null) {
            if (event.recurrence <= 0) return false
            if (day - last < event.recurrence) return false
        }
        return try { event.allowed(ctx) } catch (ex: RuntimeException) {
            plugin.logger.warning("事件 ${event.id} 的条件判定出错：${ex.message}"); false
        }
    }

    // ------------------------------------------------------------------ 事件选项箱子

    fun openEventChoice(player: Player, session: GameSession, event: EventDef) {
        val locale = plugin.lang.locale
        var title = plugin.lang.tr("event.choice_title")
        if (title.length > 30) title = title.substring(0, 30)
        if (plugin.ui.isOpen(player, UIType.EVENT)) {
            plugin.ui.topInventory(player, UIType.EVENT)?.let { paintEvent(it, session, event); return }
        }
        val finalTitle = title
        plugin.ui.open(player, UIType.EVENT, finalTitle, 6) { inv -> paintEvent(inv, session, event) }
    }

    private fun slotsFor(count: Int): IntArray = optionSlots[count.coerceIn(1, 4)] ?: optionSlots.getValue(4)

    private fun paintEvent(inv: Inventory, session: GameSession, event: EventDef) {
        for (i in 0 until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        val locale = plugin.lang.locale
        val eventTitle = plugin.stories.text(locale, "events.${event.id}.title")
        inv.setItem(4, ItemBuilder.make(Material.PAPER, "&6&l$eventTitle", listOf(
            plugin.lang.tr("event.day_lore", "day", session.day),
            plugin.lang.tr("event.book_hint")
        )))
        val ctx = SessionContext(session, null)
        val slots = slotsFor(event.options.size)
        for (i in event.options.indices) {
            val option = event.options[i]
            val base = "events.${event.id}.options.${option.id}"
            val allowed = try { option.allowed(ctx) } catch (_: RuntimeException) { false }
            val text = plugin.stories.text(locale, "$base.text")
            val lore = mutableListOf<String>()
            for (line in plugin.stories.list(locale, "$base.lore")) if (line.isNotBlank()) lore.add(plugin.lang.color(line))
            lore.add(plugin.lang.tr(if (allowed) "event.click_lore" else "event.locked_lore"))
            inv.setItem(slots[i], ItemBuilder.make(if (allowed) option.icon else "BARRIER", (if (allowed) "&e" else "&8") + text, lore))
        }
    }

    fun handleEventClick(player: Player, session: GameSession, profile: PlayerData, slot: Int, top: Inventory) {
        if (session.stage != Stage.EVENT_CHOICE) return
        val event = session.pendingEventId?.let { plugin.gameData.getEvent(it) }
        if (event == null) { finishEvent(player, session, profile); return }
        val option = optionAtSlot(event, slot) ?: return
        val ctx = SessionContext(session, null)
        if (!option.allowed(ctx)) { plugin.lang.msg(player, "event.option_locked"); return }
        if (option.decision.equals("yes", true)) session.yesDecisions += 1
        else if (option.decision.equals("no", true)) session.noDecisions += 1
        if (option.action.equals("expedition", true)) { startExpeditionPlan(player, session, profile); return }
        val outcome = rollOutcome(option, session.random)
        if (outcome == null) { finishEvent(player, session, profile); return }
        val locale = plugin.lang.locale
        val outcomeText = plugin.stories.text(locale, "events.${event.id}.options.${option.id}.outcomes.${outcome.ref}")
        plugin.journal.append(session, outcomeText)
        try { EffectEngine.apply(session, outcome.effects) } catch (ex: RuntimeException) {
            plugin.logger.warning("事件 ${event.id}/${option.id} 的效果执行失败：${ex.message}")
        }
        plugin.eggs.check(player, session, profile)
        plugin.playerData.save(profile)
        if (outcome.ending.isNotEmpty()) {
            plugin.gameData.getEnding(outcome.ending)?.let { plugin.endings.trigger(player, session, profile, it); return }
        }
        if (plugin.endings.checkAndTrigger(player, session, profile)) return
        finishEvent(player, session, profile)
    }

    private fun optionAtSlot(event: EventDef, slot: Int): EventDef.OptionDef? {
        val slots = slotsFor(event.options.size)
        for (i in event.options.indices) if (slots.getOrNull(i) == slot) return event.options[i]
        return null
    }

    private fun rollOutcome(option: EventDef.OptionDef, random: Random): EventDef.OutcomeDef? {
        val total = option.outcomes.sumOf { it.weight }
        if (total <= 0) return null
        var roll = random.nextDouble() * total
        for (outcome in option.outcomes) { roll -= outcome.weight; if (roll < 0) return outcome }
        return option.outcomes.last()
    }

    private fun finishEvent(player: Player?, session: GameSession, profile: PlayerData) {
        if (player != null) clearBookReturn(player.uniqueId)
        session.pendingEventId = null
        session.expeditionPlan = null
        session.stage = Stage.EVENTS
        plugin.playerData.save(profile)
        if (player != null && player.isOnline) {
            plugin.ui.closeIfType(player, UIType.EVENT)
            plugin.ui.closeIfType(player, UIType.EXPEDITION)
            scheduleNextEvent(player.uniqueId, session)
        }
    }

    // ------------------------------------------------------------------ 远征准备与结算

    private fun startExpeditionPlan(player: Player, session: GameSession, profile: PlayerData) {
        if (Role.values().none { eligibleForExpedition(session.character(it)) }) { plugin.lang.msg(player, "expedition.nobody"); return }
        session.expeditionPlan = ExpeditionPlan()
        session.stage = Stage.EXPEDITION_PLAN
        plugin.playerData.save(profile)
        openExpeditionUI(player, session)
    }

    private fun eligibleForExpedition(c: CharacterState): Boolean = c.isPresent() && c.health > 15

    fun openExpeditionUI(player: Player, session: GameSession) {
        if (session.expeditionPlan == null) {
            session.stage = Stage.EVENT_CHOICE
            session.pendingEventId?.let { plugin.gameData.getEvent(it) }?.let { openEventChoice(player, session, it) }
            return
        }
        val title = plugin.lang.tr("expedition.title")
        if (plugin.ui.isOpen(player, UIType.EXPEDITION)) {
            plugin.ui.topInventory(player, UIType.EXPEDITION)?.let { paintExpedition(it, session); return }
        }
        plugin.ui.open(player, UIType.EXPEDITION, title, 6) { inv -> paintExpedition(inv, session) }
    }

    private fun expeditionSupplyItems(session: GameSession): List<String> {
        val out = mutableListOf<String>()
        for (def in plugin.gameData.items.values) {
            if (session.itemCount(def.id) > 0) {
                out.add(def.id)
                if (out.size >= expeditionSupplySlots.size) break
            }
        }
        return out
    }

    private fun paintExpedition(inv: Inventory, session: GameSession) {
        for (i in 0 until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        val plan = session.expeditionPlan ?: return
        val locale = plugin.lang.locale
        inv.setItem(4, ItemBuilder.make(Material.PAPER, plugin.lang.tr("expedition.info_title"), listOf(
            plugin.lang.tr("expedition.info_member"),
            plugin.lang.tr("expedition.info_supplies", "max", plugin.configManager.expeditionMaxSupplies),
            plugin.lang.tr("expedition.info_hint")
        )))
        for ((i, role) in Role.values().withIndex()) {
            val c = session.character(role)
            val eligible = eligibleForExpedition(c)
            val selected = plan.member == role
            val name = (if (selected) plugin.lang.tr("expedition.selected_prefix") else "") + plugin.lang.tr("role.${role.id}")
            val lore = characterLore(c).toMutableList()
            lore.add(plugin.lang.tr(if (!eligible) "expedition.not_eligible" else if (selected) "expedition.member_selected" else "expedition.member_click"))
            val icon = if (eligible) roleIcon(role) else Material.BARRIER
            val nameColor = if (!eligible) "&8" else if (selected) "&a" else roleColor(role)
            inv.setItem(expeditionCharSlots[i], ItemBuilder.make(icon, nameColor + name, lore, 1, eligible && selected))
        }
        val items = expeditionSupplyItems(session)
        for (i in items.indices) {
            val id = items[i]
            val def = plugin.gameData.getItem(id) ?: continue
            val selected = id in plan.supplies
            val lore = mutableListOf<String>()
            if (def.localizedDescription(locale).isNotEmpty()) lore.add(plugin.lang.color("&7${def.localizedDescription(locale)}"))
            lore.add(plugin.lang.tr("expedition.supply_count", "count", session.itemCount(id)))
            if (def.expeditionBonus != 0.0) lore.add(plugin.lang.tr("expedition.bonus_lore", "bonus", Math.round(def.expeditionBonus * 100)))
            lore.add(plugin.lang.tr(if (selected) "expedition.supply_selected" else "expedition.supply_click"))
            inv.setItem(expeditionSupplySlots[i], ItemBuilder.make(def.material, (if (selected) "&a▶ " else "&f") + def.localizedName(locale), lore, 1, selected))
        }
        inv.setItem(45, ItemBuilder.make(Material.BARRIER, plugin.lang.tr("expedition.cancel"), listOf(plugin.lang.tr("expedition.cancel_lore"))))
        inv.setItem(49, ItemBuilder.make(Material.EMERALD, plugin.lang.tr("expedition.confirm"), listOf(
            plugin.lang.tr("expedition.confirm_member", "member", plan.member?.let { plugin.lang.tr("role.${it.id}") } ?: "-"),
            plugin.lang.tr("expedition.confirm_supplies", "count", plan.supplies.size, "max", plugin.configManager.expeditionMaxSupplies),
            plugin.lang.tr("expedition.confirm_lore")
        )))
    }

    fun handleExpeditionClick(player: Player, session: GameSession, profile: PlayerData, slot: Int, top: Inventory) {
        if (session.stage != Stage.EXPEDITION_PLAN) return
        val plan = session.expeditionPlan ?: return
        when (slot) {
            45 -> {
                session.expeditionPlan = null
                session.stage = Stage.EVENT_CHOICE
                plugin.playerData.save(profile)
                val pending = session.pendingEventId?.let { plugin.gameData.getEvent(it) }
                plugin.ui.closeIfType(player, UIType.EXPEDITION)
                if (pending != null) Bukkit.getScheduler().runTaskLater(plugin, Runnable {
                    if (player.isOnline && plugin.playerData.get(player).session === session &&
                        session.state == GameState.SHELTER && session.stage == Stage.EVENT_CHOICE) openEventChoice(player, session, pending)
                }, 1L)
                return
            }
            49 -> {
                if (plan.member == null) { plugin.lang.msg(player, "expedition.pick_member"); return }
                resolveExpedition(player, session, profile); return
            }
        }
        expeditionCharSlots.forEachIndexed { i, charSlot ->
            if (slot == charSlot) {
                val role = Role.values()[i]
                if (!eligibleForExpedition(session.character(role))) { plugin.lang.msg(player, "expedition.not_eligible"); return }
                plan.member = if (plan.member == role) null else role
                paintExpedition(top, session); return
            }
        }
        val items = expeditionSupplyItems(session)
        for (i in items.indices) {
            if (slot != expeditionSupplySlots[i]) continue
            val id = items[i]
            if (id in plan.supplies) plan.supplies.remove(id)
            else {
                if (plan.supplies.size >= plugin.configManager.expeditionMaxSupplies) {
                    plugin.lang.msg(player, "expedition.too_many_supplies", "max", plugin.configManager.expeditionMaxSupplies); return
                }
                plan.supplies.add(id)
            }
            paintExpedition(top, session); return
        }
    }

    fun expeditionChance(session: GameSession, member: Role, supplies: Set<String>): Double {
        val c = session.character(member)
        var chance = plugin.configManager.expeditionBaseChance
        chance += plugin.configManager.expeditionRoleBonus.getOrDefault(member, 0.0)
        chance += (c.health - 50) / 250.0
        chance += (c.sanity - 50) / 500.0
        if (c.has(Status.SICK)) chance -= 0.08
        if (c.has(Status.HURT)) chance -= 0.08
        for (id in supplies) plugin.gameData.getItem(id)?.let { chance += it.expeditionBonus }
        return chance.coerceIn(plugin.configManager.expeditionMinChance, plugin.configManager.expeditionMaxChance)
    }

    private fun resolveExpedition(player: Player, session: GameSession, profile: PlayerData) {
        val plan = session.expeditionPlan ?: return
        val member = plan.member ?: return
        val locale = plugin.lang.locale
        val c = session.character(member)
        val supplies = LinkedHashSet(plan.supplies)
        val chance = expeditionChance(session, member, supplies)
        val success = session.random.nextDouble() < chance
        supplies.forEach { session.takeItem(it, 1) }
        session.expeditionCount += 1
        c.hunger -= plugin.configManager.expeditionTiredHunger
        c.thirst -= plugin.configManager.expeditionTiredThirst
        val memberName = plugin.lang.tr("role.${member.id}")
        if (success) {
            session.successfulExpeditions += 1
            val min = plugin.configManager.expeditionRewardMin
            val max = plugin.configManager.expeditionRewardMax
            val kinds = min + session.random.nextInt(maxOf(1, max - min + 1))
            val gained = linkedMapOf<String, Int>()
            repeat(kinds) {
                val id = rollExpeditionReward(session.random) ?: return@repeat
                session.addItem(id, 1); session.itemsBroughtBack += 1; gained.merge(id, 1, Int::plus)
            }
            c.sanity += 4
            val names = gained.map { (id, count) -> "${plugin.gameData.getItem(id)?.localizedName(locale) ?: id} x$count" }
            val rewardText = if (names.isEmpty()) plugin.lang.tr("expedition.nothing_found") else names.joinToString(", ")
            plugin.journal.append(session, plugin.stories.randomFormatted(locale, "expedition.success_narrations",
                session.random, "name", memberName, "items", rewardText))
            plugin.lang.msg(player, "expedition.success", "name", memberName, "items", rewardText)
        } else {
            val mishap = rollMishap(session.random)
            when (mishap) {
                "dead" -> c.kill()
                "missing" -> c.add(Status.MISSING)
                "sick" -> { c.add(Status.SICK); c.health -= maxOf(1, plugin.configManager.expeditionFailureHealth / 2) }
                else -> { c.add(Status.HURT); c.health -= plugin.configManager.expeditionFailureHealth }
            }
            plugin.journal.append(session, plugin.stories.randomFormatted(locale, "expedition.failure_narrations.$mishap",
                session.random, "name", memberName))
            plugin.lang.msg(player, "expedition.failure", "name", memberName)
        }
        session.expeditionPlan = null
        session.pendingEventId = null
        session.stage = Stage.EVENTS
        plugin.eggs.check(player, session, profile)
        plugin.playerData.save(profile)
        if (plugin.endings.checkAndTrigger(player, session, profile)) return
        plugin.ui.closeIfType(player, UIType.EXPEDITION)
        scheduleNextEvent(player.uniqueId, session)
    }

    private fun rollExpeditionReward(random: Random): String? {
        val rewards = plugin.configManager.expeditionRewards
        if (rewards.isEmpty()) return if (random.nextBoolean()) "soup" else "water"
        val total = rewards.values.sum()
        var roll = random.nextDouble() * total
        for ((id, weight) in rewards) { roll -= weight; if (roll < 0) return id }
        return rewards.keys.first()
    }

    private fun rollMishap(random: Random): String {
        val hurt = plugin.configManager.failureHurtWeight
        val sick = plugin.configManager.failureSickWeight
        val missing = plugin.configManager.failureMissingWeight
        val dead = plugin.configManager.failureDeadWeight
        val total = hurt + sick + missing + dead
        if (total <= 0) return "hurt"
        var roll = random.nextInt(total)
        if (roll < hurt) return "hurt"; roll -= hurt
        if (roll < sick) return "sick"; roll -= sick
        if (roll < missing) return "missing"
        return "dead"
    }

    // ------------------------------------------------------------------ 晚间结算

    fun runEvening(player: Player?, session: GameSession) {
        if (session.state != GameState.SHELTER) return
        session.stage = Stage.EVENING
        val random = session.random
        val locale = plugin.lang.locale
        val cm = plugin.configManager
        val deaths = mutableListOf<Role>()
        for (role in Role.values()) {
            val c = session.character(role)
            if (!c.isPresent()) continue
            // 原版式饱食：吃过饭的人当天已经恢复；断粮第一天靠身体储备，连续两天起开始按天数惩罚
            if (c.daysSinceFood == 1) c.hunger -= cm.hungerLossPerMissedDay
            else if (c.daysSinceFood >= 2) c.hunger -= c.daysSinceFood * cm.hungerLossPerMissedDay
            // 原版式口渴：喝水的人慢慢补回水分；连续不喝水会快速见底，并在超过耐受天数时死亡
            if (c.daysSinceWater == 0) c.thirst += 5 else c.thirst -= 25
            if (c.daysSinceWater > cm.thirstDeathDays) {
                c.kill()
                deaths.add(role)
                continue
            }
            var damage = 0
            if (c.hunger <= 0) damage += cm.starvationDamage
            else if (c.hunger < cm.hungerWeakThreshold) damage += maxOf(2, (cm.hungerWeakThreshold - c.hunger) / 3)
            if (c.hunger < cm.hungerSickThreshold && random.nextInt(100) < cm.hungerSickChance) c.add(Status.SICK)
            if (c.thirst < cm.thirstSickThreshold && random.nextInt(100) < cm.thirstSickChance) c.add(Status.SICK)
            // 健康太差会被拖成疾病；长期带病、带伤每天都会消耗 1..5 / 1..10 点健康
            if (!c.has(Status.SICK) && c.health < cm.sickThreshold && random.nextInt(100) < 50) c.add(Status.SICK)
            if (c.has(Status.SICK)) {
                damage += cm.sickDamageMin + random.nextInt(maxOf(1, cm.sickDamageMax - cm.sickDamageMin + 1))
                if (c.health >= 65 && random.nextInt(100) < cm.sickRecoveryChance) c.remove(Status.SICK)
            }
            if (c.has(Status.HURT)) {
                damage += cm.hurtDamageMin + random.nextInt(maxOf(1, cm.hurtDamageMax - cm.hurtDamageMin + 1))
            }
            if (damage > 0) c.health -= damage
            else if (!c.has(Status.SICK) && !c.has(Status.HURT) && c.hunger >= cm.hungerWeakThreshold && c.thirst >= cm.thirstSickThreshold) {
                c.health += cm.naturalRegenMin + random.nextInt(maxOf(1, cm.naturalRegenMax - cm.naturalRegenMin + 1))
            }
            c.sanity -= cm.sanityDecay
            if (c.isCrazy()) c.sanity -= 2
            if (c.sanity <= cm.crazyThreshold) c.add(Status.CRAZY)
            else if (c.has(Status.CRAZY) && c.sanity >= cm.crazyRecoverThreshold) c.remove(Status.CRAZY)
            if (c.health <= 0) { c.kill(); deaths.add(role) }
        }
        // 原版：只剩最后一名幸存者时，孤独会把他逼疯
        val lastOnes = Role.values().map { session.character(it) }.filter { it.isPresent() }
        if (lastOnes.size == 1) {
            val lone = lastOnes.first()
            lone.sanity = minOf(lone.sanity, maxOf(1, cm.crazyThreshold - 1))
            lone.add(Status.CRAZY)
        }
        session.daysSurvived = maxOf(session.daysSurvived, session.day - cm.startDay + 1)
        for (dead in deaths) plugin.journal.append(session, plugin.stories.formatted(locale, "system.death", "name", plugin.lang.tr("role.${dead.id}")))
        plugin.journal.append(session, plugin.stories.formatted(locale, "system.evening_summary", "day", session.day, "alive", session.aliveCount()))
        val profile = plugin.playerData.get(session.playerId)
        plugin.eggs.check(player, session, profile)
        plugin.playerData.save(profile)
        if (plugin.endings.checkAndTrigger(player, session, profile)) return
        session.day += 1
        session.eventsToday = 0
        session.eventsDone = 0
        session.pendingEventId = null
        session.expeditionPlan = null
        session.stage = Stage.RATIONS
        session.rationFood.clear(); session.rationWater.clear()
        session.medkitTarget = null
        appendDayHeader(session)
        plugin.playerData.save(profile)
        if (player != null && player.isOnline) {
            plugin.ui.close(player)
            Bukkit.getScheduler().runTaskLater(plugin, Runnable {
                val online = Bukkit.getPlayer(profile.uuid)
                if (online != null && online.isOnline && plugin.playerData.get(profile.uuid).session === session &&
                    session.state == GameState.SHELTER && session.stage == Stage.RATIONS) openRations(online, session)
            }, 1L)
        }
    }

    // ------------------------------------------------------------------ 续档时重新打开当前界面

    fun reopenCurrent(player: Player, session: GameSession) {
        if (session.state != GameState.SHELTER) return
        when (session.stage) {
            Stage.RATIONS -> openRations(player, session)
            Stage.EVENT_CHOICE -> {
                val event = session.pendingEventId?.let { plugin.gameData.getEvent(it) }
                if (event == null) { session.pendingEventId = null; session.stage = Stage.EVENTS; continueToNextEvent(player, session) }
                else reopenEventChoice(player, session, event)
            }
            Stage.EXPEDITION_PLAN -> openExpeditionUI(player, session)
            else -> continueToNextEvent(player, session)
        }
    }

    // ------------------------------------------------------------------ 角色物品与属性说明

    fun characterLore(c: CharacterState): List<String> {
        val lore = mutableListOf(
            plugin.lang.tr("char.hunger", "value", c.hunger),
            plugin.lang.tr("char.thirst", "value", c.thirst),
            plugin.lang.tr("char.health", "value", c.health),
            plugin.lang.tr("char.sanity", "value", c.sanity)
        )
        val states = mutableListOf<String>()
        if (c.has(Status.SICK)) states.add(plugin.lang.tr("status.sick"))
        if (c.isHungry()) states.add(plugin.lang.tr("status.hungry"))
        if (c.isThirsty()) states.add(plugin.lang.tr("status.thirsty"))
        if (c.has(Status.HURT)) states.add(plugin.lang.tr("status.hurt"))
        if (c.has(Status.CRAZY)) states.add(plugin.lang.tr("status.crazy"))
        if (c.has(Status.MUTANT)) states.add(plugin.lang.tr("status.mutant"))
        if (c.has(Status.MISSING)) states.add(plugin.lang.tr("status.missing"))
        if (c.has(Status.DEAD)) states.add(plugin.lang.tr("status.dead"))
        lore.add(plugin.lang.tr("char.statuses", "list", if (states.isEmpty()) plugin.lang.tr("char.status_none") else states.joinToString(", ")))
        return lore
    }

    /** 四名角色使用四种不同外观与名字颜色的图标，不再统一使用史蒂夫人头。 */
    fun roleIcon(role: Role): Material = when (role) {
        Role.DAD -> Material.IRON_PICKAXE
        Role.MOM -> Material.RED_TULIP
        Role.DAUGHTER -> Material.SUNFLOWER
        Role.SON -> Material.SLIME_BALL
    }

    fun roleColor(role: Role): String = when (role) {
        Role.DAD -> "&9"
        Role.MOM -> "&d"
        Role.DAUGHTER -> "&e"
        Role.SON -> "&a"
    }

    fun characterItem(role: Role, c: CharacterState): ItemStack {
        val status = when {
            c.has(Status.DEAD) -> plugin.lang.tr("status.dead")
            c.has(Status.MISSING) -> plugin.lang.tr("status.missing")
            else -> ""
        }
        val name = plugin.lang.tr("role.${role.id}") + if (status.isEmpty()) "" else " &8[$status]"
        return ItemBuilder.make(roleIcon(role), roleColor(role) + name, characterLore(c))
    }
}
