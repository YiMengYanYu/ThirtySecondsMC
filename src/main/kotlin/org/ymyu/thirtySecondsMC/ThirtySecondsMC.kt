package org.ymyu.thirtySecondsMC

import org.bukkit.plugin.java.JavaPlugin
import org.ymyu.thirtySecondsMC.commands.GameCommand
import org.ymyu.thirtySecondsMC.compat.VersionCompat
import org.ymyu.thirtySecondsMC.config.ConfigManager
import org.ymyu.thirtySecondsMC.data.GameDataManager
import org.ymyu.thirtySecondsMC.data.JournalService
import org.ymyu.thirtySecondsMC.data.LangManager
import org.ymyu.thirtySecondsMC.data.PlayerDataManager
import org.ymyu.thirtySecondsMC.data.StoryManager
import org.ymyu.thirtySecondsMC.game.EggManager
import org.ymyu.thirtySecondsMC.game.EndingManager
import org.ymyu.thirtySecondsMC.game.GameManager
import org.ymyu.thirtySecondsMC.game.ShelterService
import org.ymyu.thirtySecondsMC.game.SupplyService
import org.ymyu.thirtySecondsMC.listeners.PlayerListener
import org.ymyu.thirtySecondsMC.listeners.UIListener
import org.ymyu.thirtySecondsMC.ui.BookService
import org.ymyu.thirtySecondsMC.ui.UIService

class ThirtySecondsMC : JavaPlugin() {
    lateinit var configManager: ConfigManager
    lateinit var lang: LangManager
    lateinit var stories: StoryManager
    lateinit var gameData: GameDataManager
    lateinit var playerData: PlayerDataManager
    lateinit var ui: UIService
    lateinit var journal: JournalService
    lateinit var books: BookService
    lateinit var eggs: EggManager
    lateinit var endings: EndingManager
    lateinit var supply: SupplyService
    lateinit var shelter: ShelterService
    lateinit var gameManager: GameManager

    override fun onEnable() {
        saveDefaultConfig()
        configManager = ConfigManager(this)
        lang = LangManager(this)
        stories = StoryManager(this)
        gameData = GameDataManager(this)
        playerData = PlayerDataManager(this)
        ui = UIService(this)
        journal = JournalService(this)
        books = BookService(this)
        eggs = EggManager(this)
        endings = EndingManager(this)
        supply = SupplyService(this)
        shelter = ShelterService(this)
        gameManager = GameManager(this)
        gameManager.enable()
        server.pluginManager.registerEvents(UIListener(this), this)
        server.pluginManager.registerEvents(PlayerListener(this), this)
        getCommand("30s")?.let { command ->
            val executor = GameCommand(this)
            command.setExecutor(executor)
            command.tabCompleter = executor
        }
        logger.info("ThirtySecondsMC 已启用，Minecraft ${VersionCompat.describe()}；" +
            "已加载 ${gameData.items.size} 种物资、${gameData.events.size} 个事件、${gameData.endings.size} 个结局、${gameData.eggs.size} 个彩蛋")
    }

    override fun onDisable() {
        if (::gameManager.isInitialized) gameManager.shutdown()
        if (::ui.isInitialized) ui.closeAll()
        if (::playerData.isInitialized) playerData.saveAll()
    }

    /** 重载全部可编辑 YAML；数据不合法时抛出 GameDataManager.DataException。 */
    fun reloadAll() {
        configManager.reload()
        lang.reload()
        stories.reload()
        gameData.reload()
    }
}
