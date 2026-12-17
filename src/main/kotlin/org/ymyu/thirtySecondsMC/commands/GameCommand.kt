package org.ymyu.thirtySecondsMC.commands

import org.bukkit.Bukkit
import org.bukkit.command.Command
import org.bukkit.command.CommandExecutor
import org.bukkit.command.CommandSender
import org.bukkit.command.TabCompleter
import org.bukkit.entity.Player
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.data.GameDataManager
import java.util.Locale

class GameCommand(private val plugin: ThirtySecondsMC) : CommandExecutor, TabCompleter {
    override fun onCommand(sender: CommandSender, command: Command, label: String, args: Array<out String>): Boolean {
        if (args.isEmpty() || args[0].equals("help", true)) { sendHelp(sender); return true }
        val sub = args[0].lowercase(Locale.ROOT)
        when (sub) {
            "start" -> withPlayer(sender) { player ->
                if (!require(sender, "thirtyseconds.use")) return@withPlayer
                plugin.gameManager.start(player, args.size > 1 && args[1].equals("full", true))
            }
            "resume" -> withPlayer(sender) { player -> if (require(sender, "thirtyseconds.use")) plugin.gameManager.resume(player) }
            "abandon" -> withPlayer(sender) { player -> if (require(sender, "thirtyseconds.use")) plugin.gameManager.abandon(player) }
            "book" -> withPlayer(sender) { player ->
                if (require(sender, "thirtyseconds.use")) plugin.gameManager.openBook(player, args.getOrNull(1)?.toIntOrNull() ?: -1)
            }
            "stats" -> withPlayer(sender) { player -> if (require(sender, "thirtyseconds.use")) plugin.gameManager.openStats(player) }
            "list" -> withPlayer(sender) { player -> if (require(sender, "thirtyseconds.use")) plugin.gameManager.openCodex(player) }
            "reload" -> {
                if (!require(sender, "thirtyseconds.admin")) return true
                try {
                    plugin.reloadAll()
                    plugin.gameManager.rescheduleTasks()
                    plugin.lang.msg(sender, "admin.reload_done", "version", plugin.description.version)
                } catch (ex: GameDataManager.DataException) {
                    plugin.logger.warning("重载失败：${ex.message}")
                    plugin.lang.msg(sender, "admin.reload_failed", "reason", ex.message ?: "未知错误")
                } catch (ex: Exception) {
                    plugin.logger.warning("重载失败：${ex.message}")
                    plugin.lang.msg(sender, "admin.reload_failed", "reason", ex.message ?: ex.javaClass.simpleName)
                }
            }
            "admin" -> {
                if (!require(sender, "thirtyseconds.admin")) return true
                if (args.size >= 3 && args[1].equals("reset", true)) plugin.gameManager.adminReset(sender, args[2])
                else plugin.lang.msg(sender, "admin.usage")
            }
            else -> sendHelp(sender)
        }
        return true
    }

    private fun withPlayer(sender: CommandSender, action: (Player) -> Unit) {
        val player = sender as? Player
        if (player == null) { plugin.lang.msg(sender, "players_only"); return }
        action(player)
    }

    private fun require(sender: CommandSender, permission: String): Boolean {
        if (sender.hasPermission(permission)) return true
        plugin.lang.msg(sender, "no_permission"); return false
    }

    private fun sendHelp(sender: CommandSender) {
        val lines = plugin.lang.list("help.lines")
        if (lines.isEmpty()) { plugin.lang.msg(sender, "help.header"); return }
        sender.sendMessage(plugin.lang.tr("help.header", "version", plugin.description.version))
        for (line in lines) sender.sendMessage(plugin.lang.color(line))
    }

    override fun onTabComplete(sender: CommandSender, command: Command, alias: String, args: Array<out String>): List<String> {
        val prefix = args.lastOrNull()?.lowercase(Locale.ROOT) ?: ""
        return when (args.size) {
            1 -> {
                val opts = mutableListOf("help", "start", "resume", "abandon", "book", "stats", "list")
                if (sender.hasPermission("thirtyseconds.admin")) { opts.add("reload"); opts.add("admin") }
                opts.filter { it.startsWith(prefix) }
            }
            2 -> when (args[0].lowercase(Locale.ROOT)) {
                "start" -> listOf("full").filter { it.startsWith(prefix) }
                "admin" -> if (sender.hasPermission("thirtyseconds.admin")) listOf("reset").filter { it.startsWith(prefix) } else emptyList()
                "book" -> {
                    val p = sender as? Player
                    val max = p?.let { plugin.playerData.get(it).session?.volumes?.size ?: 0 } ?: 0
                    (1..max).map { it.toString() }.filter { it.startsWith(prefix) }
                }
                else -> emptyList()
            }
            3 -> if (args[0].equals("admin", true) && args[1].equals("reset", true) && sender.hasPermission("thirtyseconds.admin"))
                Bukkit.getOnlinePlayers().map { it.name }.filter { it.lowercase(Locale.ROOT).startsWith(prefix) } else emptyList()
            else -> emptyList()
        }
    }
}
