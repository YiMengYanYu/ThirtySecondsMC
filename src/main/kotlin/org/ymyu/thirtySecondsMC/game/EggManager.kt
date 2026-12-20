package org.ymyu.thirtySecondsMC.game

import org.bukkit.entity.Player
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.EggDef
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.PlayerData

/** 判定隐藏彩蛋条件、发放一次性奖励，并记录到彩蛋图鉴。 */
class EggManager(private val plugin: ThirtySecondsMC) {
    fun check(player: Player?, session: GameSession, profile: PlayerData): List<EggDef> {
        val unlocked = mutableListOf<EggDef>()
        val ctx = SessionContext(session, session.endingId)
        val locale = plugin.lang.locale
        for (egg in plugin.gameData.eggs.values) {
            if (profile.unlockedEggs.contains(egg.id)) continue
            val matched = try { egg.matches(ctx) } catch (ex: RuntimeException) {
                plugin.logger.warning("彩蛋 ${egg.id} 的条件判定出错：${ex.message}"); false
            }
            if (!matched) continue
            profile.unlockedEggs.add(egg.id)
            val name = ItemDef.localized(egg.name, locale, egg.id)
            val hint = ItemDef.localized(egg.hint, locale, "")
            try { EffectEngine.apply(session, egg.rewards) } catch (ex: RuntimeException) {
                plugin.logger.warning("彩蛋 ${egg.id} 的奖励发放失败：${ex.message}")
            }
        // 彩蛋解锁只在聊天栏提示并写入图鉴；不往当天手记里塞“【彩蛋解锁 · 某某】”这种标题，避免提前剧透
        if (player != null) plugin.lang.plain(player, "egg.unlocked", "name", name, "hint", hint)
            unlocked.add(egg)
        }
        if (unlocked.isNotEmpty()) plugin.playerData.save(profile)
        return unlocked
    }
}
