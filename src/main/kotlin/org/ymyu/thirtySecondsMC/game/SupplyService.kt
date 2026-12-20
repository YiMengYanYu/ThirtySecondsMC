package org.ymyu.thirtySecondsMC.game

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.PlayerData
import org.ymyu.thirtySecondsMC.model.ScavengeState
import org.ymyu.thirtySecondsMC.ui.UIType
import org.ymyu.thirtySecondsMC.util.ItemBuilder
import java.util.Random

/** 30 秒开局搜刮：按权重生成物质点、定时换格、背包容量限制与物资结算。 */
class SupplyService(private val plugin: ThirtySecondsMC) {
    private val candidateSlots = 44 // 0..43 刷物资；第 44 格固定为“送回避难所”；最下一行展示当前背包
    private val depositSlot = 44

    fun start(player: Player, session: GameSession) {
        val state = ScavengeState()
        state.ticksLeft = plugin.configManager.scavengeTimeSeconds * 20
        generatePoints(session, state)
        session.scavenge = state
        session.state = GameState.SUPPLY
        openSupply(player, session)
    }

    private fun generatePoints(session: GameSession, state: ScavengeState) {
        state.points.clear()
        val slots = (0 until candidateSlots).toMutableList()
        java.util.Collections.shuffle(slots, session.random)
        if (plugin.configManager.fixedPool) {
            // 原版初始房屋就是这样一批固定物资：拿完就没了，不会凭空无限刷新
            val pool = mutableListOf<String>()
            for ((id, count) in plugin.configManager.fixedPoolItems) {
                if (plugin.gameData.getItem(id) == null) continue
                repeat(count.coerceAtMost(candidateSlots)) { if (pool.size < candidateSlots) pool.add(id) }
            }
            pool.shuffle(session.random)
            for (i in pool.indices) state.points[slots[i]] = pool[i]
        } else {
            val count = plugin.configManager.supplySpots
            for (i in 0 until minOf(count, slots.size)) {
                val item = rollSupplyItem(session.random) ?: continue
                state.points[slots[i]] = item
            }
        }
    }

    private fun rollSupplyItem(random: Random): String? {
        val weighted = plugin.gameData.items.values.filter { it.supplyWeight > 0 }
        if (weighted.isEmpty()) return plugin.gameData.items.keys.firstOrNull()
        val total = weighted.sumOf { it.supplyWeight }
        if (total <= 0) return weighted.first().id
        var roll = random.nextDouble() * total
        for (def in weighted) { roll -= def.supplyWeight; if (roll < 0) return def.id }
        return weighted.last().id
    }

    fun openSupply(player: Player, session: GameSession) {
        val state = session.scavenge ?: return
        val title = title(state)
        if (plugin.ui.isOpen(player, UIType.SUPPLY)) {
            plugin.ui.topInventory(player, UIType.SUPPLY)?.let { inv ->
                paint(session, state, inv); plugin.ui.updateTitle(player, UIType.SUPPLY, title)
            }
            return
        }
        plugin.ui.open(player, UIType.SUPPLY, title, 6) { inv -> paint(session, state, inv) }
    }

    private fun title(state: ScavengeState): String {
        val seconds = (state.ticksLeft + 19) / 20
        return plugin.lang.tr("supply.title", "time", seconds, "bag", state.bag.size,
            "max", plugin.configManager.bagSize, "stored", state.depositedCount)
    }

    private fun paint(session: GameSession, state: ScavengeState, inv: Inventory) {
        for (slot in 0 until inv.size) inv.setItem(slot, ItemBuilder.pane("GRAY_STAINED_GLASS_PANE"))
        for ((slot, id) in state.points) {
            val def = plugin.gameData.getItem(id)
            if (def != null && slot in 0 until candidateSlots) inv.setItem(slot, pointItem(def))
        }
        inv.setItem(depositSlot, ItemBuilder.make(Material.CHEST, plugin.lang.tr("supply.deposit_button"), listOf(
            plugin.lang.tr("supply.deposit_lore", "bag", state.bag.size),
            plugin.lang.tr("supply.deposit_stored_lore", "stored", state.depositedCount)
        )))
        val bagSize = plugin.configManager.bagSize
        for (i in 0 until bagSize) {
            val slot = 45 + i
            if (i < state.bag.size) plugin.gameData.getItem(state.bag[i])?.let { inv.setItem(slot, bagItem(it)) }
            else inv.setItem(slot, ItemBuilder.make(Material.GRAY_STAINED_GLASS_PANE,
                plugin.lang.tr("supply.bag_empty_slot"), listOf(plugin.lang.tr("supply.bag_empty_lore"))))
        }
        for (i in 45 + bagSize until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
    }

    private fun pointItem(def: ItemDef): ItemStack {
        val locale = plugin.lang.locale
        val lore = mutableListOf(
            plugin.lang.tr("supply.point_click"),
            plugin.lang.tr("supply.point_rarity", "rarity", plugin.lang.tr("rarity.${def.rarity}"))
        )
        val desc = def.localizedDescription(locale)
        if (desc.isNotEmpty()) lore.add(plugin.lang.color("&7$desc"))
        return ItemBuilder.make(def.material, plugin.lang.tr("supply.point_name", "name", def.localizedName(locale)), lore)
    }

    private fun bagItem(def: ItemDef): ItemStack {
        val locale = plugin.lang.locale
        return ItemBuilder.make(def.material, plugin.lang.tr("supply.bag_item_name", "name", def.localizedName(locale)),
            listOf(plugin.lang.tr("supply.bag_item_rarity", "rarity", plugin.lang.tr("rarity.${def.rarity}"))))
    }

    /** 每个服务器 tick 调用一次；倒计时按 tick 计，保证时长精确。 */
    fun tick() {
        for (player in Bukkit.getOnlinePlayers()) {
            val profile = plugin.playerData.get(player)
            val session = profile.session ?: continue
            if (session.state != GameState.SUPPLY) continue
            val state = session.scavenge ?: continue
            if (state.finishing) continue
            state.ticksLeft = maxOf(0, state.ticksLeft - 1)
            if (state.ticksLeft <= 0) { finishScavenge(player, profile, session, false); continue }
            val moved = state.ticksLeft % plugin.configManager.refreshTicks == 0
            if (moved) relocate(session, state)
            if (moved || state.ticksLeft % 20 == 0) {
                val inv = plugin.ui.topInventory(player, UIType.SUPPLY)
                if (inv != null) {
                    if (moved) paint(session, state, inv)
                    plugin.ui.updateTitle(player, UIType.SUPPLY, title(state))
                }
            }
        }
    }

    private fun relocate(session: GameSession, state: ScavengeState) {
        if (state.points.isEmpty()) return
        val items = state.points.values.toList()
        val slots = (0 until candidateSlots).toMutableList()
        java.util.Collections.shuffle(slots, session.random)
        state.points.clear()
        for (i in items.indices) state.points[slots[i]] = items[i]
    }

    /** 点击事件取消后调用；slot 为顶部虚拟容器中的 rawSlot。 */
    fun handleClick(player: Player, session: GameSession, slot: Int, top: Inventory) {
        val state = session.scavenge ?: return
        if (state.finishing) return
        if (slot == depositSlot) { depositBag(player, session, state, top); return }
        if (slot !in 0 until candidateSlots) return
        val itemId = state.points[slot] ?: return
        val bagSize = plugin.configManager.bagSize
        if (state.bag.size >= bagSize) { plugin.lang.msg(player, "supply.bag_full", "max", bagSize); return }
        state.points.remove(slot)
        state.bag.add(itemId)
        val def = plugin.gameData.getItem(itemId)
        top.setItem(slot, ItemBuilder.pane("GRAY_STAINED_GLASS_PANE"))
        if (def != null) {
            top.setItem(45 + state.bag.size - 1, bagItem(def))
            plugin.lang.msg(player, "supply.picked", "name", def.localizedName(plugin.lang.locale),
                "bag", state.bag.size, "max", bagSize)
        }
        // 原版房子里物资远多于 10 件：默认拿走后立刻在其他空位补充一个新物资点，计时结束前可一直分批搬。
        val spawned = if (!plugin.configManager.fixedPool && plugin.configManager.refillPoints) respawnPoint(session, state) else null
        if (spawned != null) {
            val (newSlot, newId) = spawned
            plugin.gameData.getItem(newId)?.let { top.setItem(newSlot, pointItem(it)) }
        }
        // 若关闭补充且所有物质点已被拿完，立刻结算并进入避难所，不再空等倒计时。
        if (state.points.isEmpty()) {
            finishScavenge(player, plugin.playerData.get(player), session, false, true)
            return
        }
        plugin.ui.updateTitle(player, UIType.SUPPLY, title(state))
    }

    private fun respawnPoint(session: GameSession, state: ScavengeState): Pair<Int, String>? {
        val free = (0 until candidateSlots).filter { it !in state.points.keys }
        if (free.isEmpty()) return null
        val newSlot = free[session.random.nextInt(free.size)]
        val newId = rollSupplyItem(session.random) ?: return null
        state.points[newSlot] = newId
        return newSlot to newId
    }

    /** 把当前背包里的物资存进避难所并清空背包，之后可以继续拾取下一批。 */
    private fun depositBag(player: Player, session: GameSession, state: ScavengeState, top: Inventory) {
        if (state.bag.isEmpty()) {
            plugin.lang.msg(player, "supply.deposit_empty")
            return
        }
        val count = state.bag.size
        for (id in state.bag) session.addItem(id, 1)
        state.depositedCount += count
        state.bag.clear()
        paint(session, state, top)
        plugin.ui.updateTitle(player, UIType.SUPPLY, title(state))
        plugin.lang.msg(player, "supply.deposited", "count", count, "total", state.depositedCount)
    }

    /** 玩家主动关闭箱子时结算当前背包，并提前进入避难所。 */
    fun handleClose(player: Player, session: GameSession) {
        val state = session.scavenge
        if (session.state == GameState.SUPPLY && state != null && !state.finishing) {
            finishScavenge(player, plugin.playerData.get(player), session, true)
        }
    }

    fun finishScavenge(player: Player?, profile: PlayerData, session: GameSession, early: Boolean, exhausted: Boolean = false) {
        val state = session.scavenge ?: return
        if (state.finishing || session.state != GameState.SUPPLY) return
        state.finishing = true
        for (id in state.bag) session.addItem(id, 1)
        val total = state.depositedCount + state.bag.size
        session.scavenge = null
        plugin.shelter.prepareShelter(session, total, early)
        if (player != null && player.isOnline) {
            plugin.ui.closeIfType(player, UIType.SUPPLY)
            plugin.lang.msg(player, when {
                exhausted -> "supply.exhausted"
                early -> "supply.early_finish"
                else -> "supply.time_up"
            })
            if (total == 0) plugin.lang.plain(player, "supply.nothing") else plugin.lang.plain(player, "supply.summary", "count", total)
        }
        plugin.playerData.save(profile)
        if (player != null && player.isOnline) {
            Bukkit.getScheduler().runTaskLater(plugin, Runnable {
                val online = Bukkit.getPlayer(profile.uuid)
                if (online != null && online.isOnline && profile.session === session && session.state == GameState.SHELTER) {
                    // 先把带回来的物资展示在避难所储藏室，玩家确认后进入晨间配给
                    plugin.shelter.openStorage(online, session)
                }
            }, 1L)
        }
    }
}
