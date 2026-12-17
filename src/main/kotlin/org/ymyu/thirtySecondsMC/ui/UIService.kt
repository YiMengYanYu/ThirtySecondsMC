package org.ymyu.thirtySecondsMC.ui

import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.InventoryHolder
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

enum class UIType { SUPPLY, RATION, STORAGE, EVENT, EXPEDITION, STATS, RESULT }

/** 箱子持有者标记：监听器只处理带此标记的插件虚拟箱子。 */
class ChestHolder(val playerId: UUID, val type: UIType) : InventoryHolder {
    lateinit var backingInventory: Inventory
    override fun getInventory(): Inventory = backingInventory
}

/** 管理全部虚拟箱子上下文（玩家 UUID + 界面类型），并负责倒计时标题刷新。 */
class UIService(private val plugin: ThirtySecondsMC) {
    private val open = ConcurrentHashMap<UUID, OpenUI>()
    data class OpenUI(val playerId: UUID, val type: UIType, val holder: ChestHolder)

    fun open(player: Player, type: UIType, title: String, rows: Int, painter: (Inventory) -> Unit): Inventory {
        val holder = ChestHolder(player.uniqueId, type)
        val inventory = Bukkit.createInventory(holder, rows * 9, title)
        holder.backingInventory = inventory
        painter(inventory)
        player.openInventory(inventory)
        open[player.uniqueId] = OpenUI(player.uniqueId, type, holder)
        return inventory
    }

    fun context(playerId: UUID): OpenUI? = open[playerId]
    fun context(player: Player): OpenUI? = open[player.uniqueId]
    fun holder(inventory: Inventory?): ChestHolder? = inventory?.holder as? ChestHolder

    /** 由 InventoryCloseEvent 调用；仅当关闭的正是当前虚拟箱子时才移除上下文。 */
    fun handleClose(player: Player, closed: Inventory) {
        val ctx = open[player.uniqueId]
        if (ctx != null && ctx.holder === holder(closed)) open.remove(player.uniqueId)
    }

    fun isOpen(player: Player, type: UIType): Boolean {
        val ctx = open[player.uniqueId] ?: return false
        if (ctx.type != type) return false
        return player.openInventory.topInventory.holder === ctx.holder
    }

    fun topInventory(player: Player, type: UIType): Inventory? {
        val ctx = open[player.uniqueId] ?: return null
        return if (ctx.type == type) ctx.holder.backingInventory else null
    }

    fun updateTitle(player: Player, type: UIType, title: String) {
        val ctx = open[player.uniqueId] ?: return
        if (ctx.type != type) return
        val view = player.openInventory
        if (view.topInventory.holder !== ctx.holder) return
        try { view.title = title } catch (ex: Throwable) {
            plugin.logger.fine("当前服务端不支持 InventoryView#setTitle 刷新标题：${ex.javaClass.simpleName}")
        }
    }

    /** 插件主动关箱：先移除上下文，使关闭监听不把它误判为玩家操作。 */
    fun close(player: Player?) {
        if (player == null) return
        val ctx = open.remove(player.uniqueId) ?: return
        if (player.openInventory.topInventory.holder === ctx.holder) player.closeInventory()
    }

    fun closeIfType(player: Player, type: UIType) { if (open[player.uniqueId]?.type == type) close(player) }

    fun closeAll() {
        for (uuid in ArrayList(open.keys)) {
            val player = Bukkit.getPlayer(uuid)
            if (player != null) close(player) else open.remove(uuid)
        }
        open.clear()
    }
}
