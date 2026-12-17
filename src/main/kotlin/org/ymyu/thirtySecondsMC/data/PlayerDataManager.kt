package org.ymyu.thirtySecondsMC.data

import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.file.YamlConfiguration
import org.bukkit.entity.Player
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.GameState
import org.ymyu.thirtySecondsMC.model.PlayerData
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 读写 plugins/ThirtySecondsMC/data/<uuid>.yml，并缓存玩家档案。 */
class PlayerDataManager(private val plugin: ThirtySecondsMC) {
    private val dataDir = File(plugin.dataFolder, "data").also { if (!it.exists()) it.mkdirs() }
    private val cache = ConcurrentHashMap<UUID, PlayerData>()

    fun get(uuid: UUID): PlayerData = cache.computeIfAbsent(uuid) { load(it) }
    fun get(player: Player): PlayerData = get(player.uniqueId)
    fun fileOf(uuid: UUID): File = File(dataDir, "$uuid.yml")
    fun hasSave(uuid: UUID): Boolean = cache[uuid]?.session != null || fileOf(uuid).isFile

    private fun load(uuid: UUID): PlayerData {
        val data = PlayerData(uuid)
        val file = fileOf(uuid)
        if (!file.isFile) return data
        val yaml = YamlConfiguration.loadConfiguration(file)
        data.unlockedEggs.addAll(yaml.getStringList("unlocked_eggs"))
        data.seenEndings.addAll(yaml.getStringList("seen_endings"))
        data.gamesPlayed = yaml.getInt("stats.games_played", 0)
        data.gamesCompleted = yaml.getInt("stats.games_completed", 0)
        data.bestDays = yaml.getInt("stats.best_days", 0)
        data.totalDays = yaml.getInt("stats.total_days", 0)
        yaml.getConfigurationSection("session")?.let { section ->
            try {
                val session = SessionCodec.decode(uuid, sectionToMap(section))
                if (session.state == GameState.SHELTER || session.state == GameState.RESULT || session.state == GameState.ENDING) {
                    data.session = session
                }
            } catch (ex: RuntimeException) {
                plugin.logger.warning("读取玩家 $uuid 的进度失败：${ex.message}")
            }
        }
        return data
    }

    fun save(data: PlayerData?) {
        if (data == null) return
        val yaml = YamlConfiguration()
        yaml.set("uuid", data.uuid.toString())
        yaml.set("unlocked_eggs", ArrayList(data.unlockedEggs))
        yaml.set("seen_endings", ArrayList(data.seenEndings))
        yaml.set("stats.games_played", data.gamesPlayed)
        yaml.set("stats.games_completed", data.gamesCompleted)
        yaml.set("stats.best_days", data.bestDays)
        yaml.set("stats.total_days", data.totalDays)
        val session = data.session
        if (session != null && (session.state == GameState.SHELTER || session.state == GameState.RESULT || session.state == GameState.ENDING)) {
            yaml.set("session", SessionCodec.encode(session))
        }
        try { if (!dataDir.exists()) dataDir.mkdirs(); yaml.save(fileOf(data.uuid)) }
        catch (ex: Exception) { plugin.logger.warning("保存玩家 ${data.uuid} 的档案失败：${ex.message}") }
    }

    fun save(uuid: UUID) { cache[uuid]?.let { save(it) } }
    fun saveAll() { cache.values.forEach { save(it) } }
    fun unload(uuid: UUID) { cache.remove(uuid)?.let { save(it) } }

    /** 从缓存和磁盘删除玩家档案；若原本存在档案则返回 true。 */
    fun reset(uuid: UUID): Boolean {
        val removed = cache.remove(uuid)
        val file = fileOf(uuid)
        val existed = removed != null || file.isFile
        if (file.isFile && !file.delete()) plugin.logger.warning("无法删除存档文件 $file")
        return existed
    }

    private fun sectionToMap(section: ConfigurationSection): Map<String, Any?> {
        val out = linkedMapOf<String, Any?>()
        for (key in section.getKeys(false)) {
            val value = section.get(key)
            out[key] = if (value is ConfigurationSection) sectionToMap(value) else value
        }
        return out
    }
}
