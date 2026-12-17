package org.ymyu.thirtySecondsMC.listeners

import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.event.player.PlayerAnimationEvent
import org.bukkit.event.player.PlayerEditBookEvent
import org.bukkit.event.player.PlayerDropItemEvent
import org.bukkit.event.player.PlayerInteractEvent
import org.bukkit.event.player.PlayerItemHeldEvent
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.event.player.PlayerSwapHandItemsEvent
import org.bukkit.event.player.PlayerToggleSneakEvent
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.ui.ChestHolder
import org.ymyu.thirtySecondsMC.ui.UIType

/** 所有容器交互只处理插件自有的虚拟箱子，并且一律取消原版物品移动。 */
class UIListener(private val plugin: ThirtySecondsMC) : Listener {
    @EventHandler
    fun onInventoryClick(event: InventoryClickEvent) {
        val view = event.view
        val top = view.topInventory
        val holder = plugin.ui.holder(top) as? ChestHolder ?: return
        event.isCancelled = true
        val player = event.whoClicked as? Player ?: return
        val ctx = plugin.ui.context(player) ?: return
        if (ctx.holder !== holder) return
        val raw = event.rawSlot
        if (raw !in 0 until top.size) return
        plugin.gameManager.let { gm ->
            when (ctx.type) {
                UIType.SUPPLY -> gm.handleSupplyClick(player, raw, top)
                UIType.RATION -> gm.handleRationClick(player, raw, top)
                UIType.STORAGE -> gm.handleStorageClick(player, raw, top)
                UIType.EVENT -> gm.handleEventClick(player, raw, top)
                UIType.EXPEDITION -> gm.handleExpeditionClick(player, raw, top)
                UIType.STATS -> gm.handleStatsClick(player, raw)
                UIType.RESULT -> gm.handleResultClick(player, raw)
            }
        }
    }

    @EventHandler
    fun onInventoryDrag(event: InventoryDragEvent) {
        if (plugin.ui.holder(event.view.topInventory) is ChestHolder) event.isCancelled = true
    }

    @EventHandler
    fun onInventoryClose(event: InventoryCloseEvent) {
        val holder = plugin.ui.holder(event.inventory) as? ChestHolder ?: return
        val player = event.player as? Player ?: return
        val ctx = plugin.ui.context(player) ?: return
        if (ctx.holder !== holder) return
        plugin.ui.handleClose(player, event.inventory)
        if (holder.type == UIType.SUPPLY) plugin.gameManager.handleSupplyClose(player)
        if (holder.type == UIType.STORAGE) plugin.gameManager.handleStorageClose(player)
    }
}

class PlayerListener(private val plugin: ThirtySecondsMC) : Listener {
    @EventHandler
    fun onJoin(event: PlayerJoinEvent) { plugin.gameManager.handleJoin(event.player) }

    @EventHandler
    fun onQuit(event: PlayerQuitEvent) { plugin.gameManager.handleQuit(event.player) }

    @EventHandler
    fun onEditBook(event: PlayerEditBookEvent) {
        if (plugin.books.isOwnedBook(event.player.inventory.itemInMainHand) ||
            plugin.books.isOwnedBook(event.player.inventory.itemInOffHand)) event.isCancelled = true
    }

    // 合上手记后客户端不会发送“关闭书本”封包；玩家恢复操作后的第一个动作（移动/视角、交互、挥臂、潜行、切换物品、丢弃、开背包）
    // 就视为已经合上书，自动把界面切回事件选项箱子，不需要玩家再输入任何指令。
    @EventHandler
    fun onMove(event: PlayerMoveEvent) {
        val from = event.from
        val to = event.to
        if (from != null && to != null &&
            (from.x != to.x || from.y != to.y || from.z != to.z || from.yaw != to.yaw || from.pitch != to.pitch)) {
            plugin.shelter.onPlayerActivity(event.player)
        }
    }
    @EventHandler fun onInteract(event: PlayerInteractEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onAnimation(event: PlayerAnimationEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onSwap(event: PlayerSwapHandItemsEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onSneak(event: PlayerToggleSneakEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onItemHeld(event: PlayerItemHeldEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onDrop(event: PlayerDropItemEvent) { plugin.shelter.onPlayerActivity(event.player) }
    @EventHandler fun onInventoryOpen(event: InventoryOpenEvent) {
        (event.player as? Player)?.let { plugin.shelter.onPlayerActivity(it) }
    }
}
