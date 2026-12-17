package org.ymyu.thirtySecondsMC.game

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.EndingDef
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.PlayerData
import org.ymyu.thirtySecondsMC.model.Stage
import org.ymyu.thirtySecondsMC.ui.UIType
import org.ymyu.thirtySecondsMC.util.ItemBuilder

/** 判定结局条件，并驱动 ENDING -> RESULT -> IDLE 流程。 */
class EndingManager(private val plugin: ThirtySecondsMC) {
    fun findEnding(session: GameSession): EndingDef? {
        val ctx = SessionContext(session, null)
        for (ending in plugin.gameData.endings) {
            try { if (ending.matches(ctx)) return ending } catch (ex: RuntimeException) {
                plugin.logger.warning("结局 ${ending.id} 的条件判定出错：${ex.message}")
            }
        }
        return null
    }

    /** 本局已结束或已在等待结算时返回 true。 */
    fun checkAndTrigger(player: Player?, session: GameSession, profile: PlayerData): Boolean {
        if (session.state == GameState.RESULT || session.state == GameState.ENDING) {
            if (player != null && player.isOnline) openResult(player, session)
            return true
        }
        val ending = findEnding(session) ?: return false
        trigger(player, session, profile, ending)
        return true
    }

    fun trigger(player: Player?, session: GameSession, profile: PlayerData, ending: EndingDef) {
        if (session.state == GameState.RESULT || session.state == GameState.ENDING) return
        val locale = plugin.lang.locale
        val title = ItemDef.localized(ending.title, locale, ending.id)
        val text = ItemDef.localized(ending.text, locale, "")
        val survived = maxOf(1, session.day - plugin.configManager.startDay + 1)
        session.daysSurvived = maxOf(session.daysSurvived, survived)
        session.state = GameState.ENDING
        session.endingId = ending.id
        session.endingTitle = title
        session.endingText = text
        session.pendingEventId = null
        session.expeditionPlan = null
        session.stage = Stage.FINISHED
        profile.seenEndings.add(ending.id)
        profile.gamesCompleted += 1
        profile.totalDays += maxOf(0, session.daysSurvived)
        profile.bestDays = maxOf(profile.bestDays, session.daysSurvived)
        plugin.journal.startDayVolume(session, plugin.stories.formatted(locale, "system.ending_header", "title", title))
        plugin.journal.append(session, plugin.lang.color(text))
        plugin.playerData.save(profile)
        plugin.eggs.check(player, session, profile)
        session.state = GameState.RESULT
        plugin.playerData.save(profile)
        if (player != null && player.isOnline) {
            plugin.ui.close(player)
            plugin.lang.plain(player, "ending.reached", "title", title)
            plugin.lang.plain(player, "ending.result_hint")
            plugin.books.buildJournal(session)?.let { player.openBook(it) }
            Bukkit.getScheduler().runTaskLater(plugin, Runnable {
                if (player.isOnline) {
                    val current = plugin.playerData.get(player.uniqueId)
                    if (current.session === session && session.state == GameState.RESULT && !plugin.ui.isOpen(player, UIType.RESULT)) {
                        openResult(player, session)
                    }
                }
            }, 100L)
        }
    }

    fun openResult(player: Player, session: GameSession) {
        var title = plugin.lang.color(session.endingTitle ?: plugin.lang.tr("result.title"))
        if (title.length > 28) title = title.substring(0, 28)
        val icon = session.endingId?.let { plugin.gameData.getEnding(it)?.icon } ?: "PAPER"
        val finalTitle = title
        plugin.ui.open(player, UIType.RESULT, finalTitle, 3) { inv -> paintResult(inv, session, icon) }
    }

    private fun paintResult(inv: Inventory, session: GameSession, icon: String) {
        for (i in 0 until 27) inv.setItem(i, ItemBuilder.pane("BLACK_STAINED_GLASS_PANE"))
        val title = session.endingTitle ?: ""
        inv.setItem(4, ItemBuilder.make(icon, "&6&l$title", listOf(
            plugin.lang.tr("result.days", "days", session.daysSurvived),
            plugin.lang.tr("result.eggs_total", "count", plugin.playerData.get(session.playerId).unlockedEggs.size)
        )))
        inv.setItem(11, ItemBuilder.make(Material.BOOK, plugin.lang.tr("result.read_book"),
            listOf(plugin.lang.tr("result.read_book_lore"))))
        inv.setItem(13, ItemBuilder.make(Material.PAPER, plugin.lang.tr("result.summary_title"), listOf(
            plugin.lang.tr("result.summary_days", "days", session.daysSurvived),
            plugin.lang.tr("result.summary_alive", "count", session.aliveCount()),
            plugin.lang.tr("result.summary_expeditions", "ok", session.successfulExpeditions, "total", session.expeditionCount),
            plugin.lang.tr("result.summary_defended", "count", session.defendedBunker)
        )))
        inv.setItem(15, ItemBuilder.make(Material.EMERALD, plugin.lang.tr("result.finish"), listOf(plugin.lang.tr("result.finish_lore"))))
    }

    fun handleResultClick(player: Player, slot: Int, session: GameSession, profile: PlayerData) {
        when (slot) {
            11 -> plugin.books.buildJournal(session)?.let { player.openBook(it) }
            15 -> finalizeResult(player, session, profile, true)
        }
    }

    fun finalizeResult(player: Player?, session: GameSession, profile: PlayerData, announce: Boolean) {
        if (profile.session !== session) return
        session.state = GameState.IDLE
        profile.session = null
        plugin.playerData.save(profile)
        if (player != null && player.isOnline) {
            plugin.ui.closeIfType(player, UIType.RESULT)
            if (announce) plugin.lang.msg(player, "ending.finished")
        }
    }
}
