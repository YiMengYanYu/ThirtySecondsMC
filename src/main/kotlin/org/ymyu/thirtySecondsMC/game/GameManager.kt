package org.ymyu.thirtySecondsMC.game

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.command.CommandSender
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.PlayerData
import org.ymyu.thirtySecondsMC.model.Role
import org.ymyu.thirtySecondsMC.model.Stage
import org.ymyu.thirtySecondsMC.ui.UIType
import org.ymyu.thirtySecondsMC.util.ItemBuilder
import java.util.UUID

/** 协调指令入口、周期任务调度、玩家档案保存与箱子界面点击分发。 */
class GameManager(private val plugin: ThirtySecondsMC) {
    private var supplyTask = -1
    private var autosaveTask = -1

    fun enable() { scheduleTasks() }

    fun scheduleTasks() {
        cancelTasks()
        supplyTask = Bukkit.getScheduler().runTaskTimer(plugin, Runnable { plugin.supply.tick() }, 1L, 1L).taskId
        val period = plugin.configManager.autosaveSeconds * 20L
        autosaveTask = Bukkit.getScheduler().runTaskTimer(plugin, Runnable { plugin.playerData.saveAll() }, period, period).taskId
    }

    fun rescheduleTasks() { scheduleTasks() }

    private fun cancelTasks() {
        if (supplyTask != -1) Bukkit.getScheduler().cancelTask(supplyTask)
        if (autosaveTask != -1) Bukkit.getScheduler().cancelTask(autosaveTask)
        supplyTask = -1; autosaveTask = -1
    }

    fun shutdown() {
        cancelTasks()
        for (player in Bukkit.getOnlinePlayers()) {
            val profile = plugin.playerData.get(player)
            val session = profile.session
            if (session != null && session.state == GameState.SUPPLY && session.scavenge != null) {
                plugin.supply.finishScavenge(null, profile, session, true)
            }
        }
        plugin.playerData.saveAll()
    }

    // ------------------------------------------------------------------ 指令入口与开局/退出

    fun start(player: Player, full: Boolean) {
        val profile = plugin.playerData.get(player)
        val old = profile.session
        if (old != null) {
            when (old.state) {
                GameState.RESULT, GameState.ENDING -> plugin.endings.finalizeResult(player, old, profile, false)
                GameState.SUPPLY, GameState.SHELTER -> { plugin.lang.msg(player, "game.already_playing"); return }
                GameState.IDLE -> profile.session = null
            }
        }
        if (full) {
            if (!plugin.configManager.fullGearEnabled) { plugin.lang.msg(player, "fullgear.disabled"); return }
            if (plugin.configManager.fullGearRequirePermission && !player.hasPermission("thirtyseconds.fullgear")) {
                plugin.lang.msg(player, "no_permission"); return
            }
        }
        val session = GameSession(player.uniqueId)
        profile.session = session
        profile.gamesPlayed += 1
        if (full) {
            for ((id, count) in plugin.configManager.fullGearItems) {
                if (plugin.gameData.getItem(id) == null) {
                    plugin.logger.warning("full_gear.items 引用了未知物品「$id」，已跳过")
                    continue
                }
                session.addItem(id, count)
            }
            plugin.shelter.prepareFullGear(session)
            plugin.playerData.save(profile)
            plugin.lang.msg(player, "fullgear.started")
            plugin.shelter.openRations(player, session)
        } else {
            plugin.supply.start(player, session)
            plugin.playerData.save(profile)
            plugin.lang.msg(player, "game.started", "seconds", plugin.configManager.scavengeTimeSeconds)
        }
    }

    fun resume(player: Player) {
        val profile = plugin.playerData.get(player)
        val session = profile.session
        if (session == null) { plugin.lang.msg(player, "game.no_save"); return }
        when (session.state) {
            GameState.SUPPLY -> if (session.scavenge != null) plugin.supply.openSupply(player, session) else plugin.lang.msg(player, "game.no_save")
            GameState.SHELTER -> plugin.shelter.reopenCurrent(player, session)
            GameState.ENDING, GameState.RESULT -> {
                session.state = GameState.RESULT
                plugin.endings.openResult(player, session)
            }
            GameState.IDLE -> { profile.session = null; plugin.lang.msg(player, "game.no_save") }
        }
    }

    fun abandon(player: Player) {
        val profile = plugin.playerData.get(player)
        val session = profile.session
        if (session == null || session.state == GameState.IDLE) { plugin.lang.msg(player, "game.no_game"); return }
        plugin.shelter.clearBookReturn(player.uniqueId)
        session.state = GameState.IDLE
        session.scavenge = null
        session.expeditionPlan = null
        plugin.ui.close(player)
        profile.session = null
        plugin.playerData.save(profile)
        plugin.lang.msg(player, "game.abandoned")
    }

    fun openBook(player: Player, volumeIndex: Int = -1) {
        val session = plugin.playerData.get(player).session
        if (session == null || session.volumes.isEmpty()) { plugin.lang.msg(player, "book.empty"); return }
        val index = if (volumeIndex <= 0) session.volumes.size - 1 else (volumeIndex - 1).coerceAtMost(session.volumes.size - 1)
        plugin.books.openJournal(player, session, index)
    }

    fun openCodex(player: Player) {
        plugin.books.openCodex(player, plugin.playerData.get(player))
    }

    // ------------------------------------------------------------------ 状态面板

    fun openStats(player: Player) {
        val profile = plugin.playerData.get(player)
        val session = profile.session
        plugin.ui.open(player, UIType.STATS, plugin.lang.tr("stats.title"), 6) { inv -> paintStats(inv, profile, session) }
    }

    private fun paintStats(inv: Inventory, profile: PlayerData, session: GameSession?) {
        for (i in 0 until inv.size) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        if (session == null || session.state == GameState.IDLE) {
            inv.setItem(4, ItemBuilder.make(Material.BOOK, "&6&l${plugin.lang.tr("stats.profile_title")}", listOf(
                plugin.lang.tr("stats.played", "count", profile.gamesPlayed),
                plugin.lang.tr("stats.completed", "count", profile.gamesCompleted),
                plugin.lang.tr("stats.best_days", "days", profile.bestDays),
                plugin.lang.tr("stats.total_days", "days", profile.totalDays),
                plugin.lang.tr("stats.eggs", "unlocked", profile.unlockedEggs.size, "total", plugin.gameData.eggs.size),
                plugin.lang.tr("stats.endings", "unlocked", profile.seenEndings.size, "total", plugin.gameData.endings.size),
                plugin.lang.tr("stats.no_game")
            )))
        } else {
            inv.setItem(4, ItemBuilder.make(Material.CLOCK, "&6&l${plugin.lang.tr("stats.title")}", listOf(
                plugin.lang.tr("stats.day", "day", session.day),
                plugin.lang.tr("stats.state", "state", plugin.lang.tr("state.${session.state.name.lowercase()}")),
                plugin.lang.tr("stats.events", "done", session.eventsDone, "today", session.eventsToday),
                plugin.lang.tr("stats.expeditions", "ok", session.successfulExpeditions, "total", session.expeditionCount),
                plugin.lang.tr("stats.eggs", "unlocked", profile.unlockedEggs.size, "total", plugin.gameData.eggs.size)
            )))
            val charSlots = intArrayOf(10, 12, 14, 16)
            for ((i, role) in Role.values().withIndex()) {
                inv.setItem(charSlots[i], plugin.shelter.characterItem(role, session.character(role)))
            }
            val itemSlots = intArrayOf(19, 20, 21, 22, 23, 24, 25, 28, 29, 30, 31, 32, 33, 34, 37, 38, 39, 40, 41, 42, 43)
            var idx = 0
            for (def in plugin.gameData.items.values) {
                val count = session.itemCount(def.id)
                if (count <= 0) continue
                if (idx >= itemSlots.size) break
                inv.setItem(itemSlots[idx++], ItemBuilder.make(def.material, "&f${def.localizedName(plugin.lang.locale)} &7x$count",
                    listOf(plugin.lang.color("&7${def.localizedDescription(plugin.lang.locale)}"))))
            }
            inv.setItem(31, inv.getItem(31) ?: ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        }
        inv.setItem(49, ItemBuilder.make(Material.BARRIER, plugin.lang.tr("stats.close"), listOf(plugin.lang.tr("stats.close_lore"))))
    }

    // ------------------------------------------------------------------ 管理员与监听辅助

    @Suppress("DEPRECATION")
    fun adminReset(sender: CommandSender, targetName: String) {
        val online = Bukkit.getPlayerExact(targetName)
        val uuid: UUID = online?.uniqueId ?: Bukkit.getOfflinePlayer(targetName).uniqueId
        if (online != null) {
            val profile = plugin.playerData.get(online)
            plugin.shelter.clearBookReturn(online.uniqueId)
            profile.session?.state = GameState.IDLE
            plugin.ui.close(online)
        }
        val existed = plugin.playerData.reset(uuid)
        if (online != null) {
            plugin.playerData.get(uuid)
            plugin.lang.msg(online, "admin.your_data_reset")
        }
        plugin.lang.msg(sender, "admin.reset_done", "player", targetName, "existed", existed)
    }

    fun handleQuit(player: Player) {
        plugin.shelter.clearBookReturn(player.uniqueId)
        val profile = plugin.playerData.get(player)
        val session = profile.session
        if (session != null && session.state == GameState.SUPPLY && session.scavenge != null) {
            plugin.supply.finishScavenge(null, profile, session, true)
        } else {
            plugin.playerData.save(profile)
        }
    }

    fun handleJoin(player: Player) {
        val session = plugin.playerData.get(player).session ?: return
        when (session.state) {
            GameState.SHELTER, GameState.SUPPLY -> plugin.lang.msg(player, "resume.available")
            GameState.RESULT, GameState.ENDING -> plugin.lang.msg(player, "resume.result_available")
            else -> Unit
        }
    }

    // ------------------------------------------------------------------ 箱子界面点击分发

    fun handleSupplyClick(player: Player, slot: Int, top: Inventory) {
        val session = plugin.playerData.get(player).session ?: return
        plugin.supply.handleClick(player, session, slot, top)
    }
    fun handleSupplyClose(player: Player) {
        val session = plugin.playerData.get(player).session ?: return
        plugin.supply.handleClose(player, session)
    }
    fun handleRationClick(player: Player, slot: Int, top: Inventory) {
        val session = plugin.playerData.get(player).session ?: return
        plugin.shelter.handleRationClick(player, session, slot, top)
    }
    fun handleStorageClick(player: Player, slot: Int, top: Inventory) {
        val session = plugin.playerData.get(player).session ?: return
        plugin.shelter.handleStorageClick(player, session, slot, top)
    }
    fun handleStorageClose(player: Player) {
        val session = plugin.playerData.get(player).session ?: return
        plugin.shelter.handleStorageClose(player, session)
    }
    fun handleEventClick(player: Player, slot: Int, top: Inventory) {
        val profile = plugin.playerData.get(player)
        val session = profile.session ?: return
        plugin.shelter.handleEventClick(player, session, profile, slot, top)
    }
    fun handleExpeditionClick(player: Player, slot: Int, top: Inventory) {
        val profile = plugin.playerData.get(player)
        val session = profile.session ?: return
        plugin.shelter.handleExpeditionClick(player, session, profile, slot, top)
    }
    fun handleResultClick(player: Player, slot: Int) {
        val profile = plugin.playerData.get(player)
        val session = profile.session ?: return
        plugin.endings.handleResultClick(player, slot, session, profile)
    }
    fun handleStatsClick(player: Player, slot: Int) { if (slot == 49) plugin.ui.close(player) }
}
