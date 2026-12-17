package org.ymyu.thirtySecondsMC.data

import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.StoryVolume
import org.ymyu.thirtySecondsMC.ui.BookPaginator

/** 向幸存者手记追加段落；当前卷写满后自动拆分为下一卷。 */
class JournalService(private val plugin: ThirtySecondsMC) {
    fun append(session: GameSession, paragraph: String?): StoryVolume {
        if (paragraph.isNullOrBlank()) return current(session)
        val text = plugin.lang.color(paragraph).trim()
        val volumes = session.volumes
        if (volumes.isEmpty()) volumes.add(StoryVolume(1, ""))
        var current = volumes.last()
        if (current.paragraphs.isNotEmpty()) {
            val trial = ArrayList(current.paragraphs).apply { add(text) }
            if (pageCount(trial) > plugin.configManager.bookMaxPagesPerVolume) {
                current = StoryVolume(volumes.size + 1, "")
                volumes.add(current)
            }
        }
        current.paragraphs.add(text)
        return current
    }

    /**
     * 每天用新的一卷开始记录。手记默认打开最新一卷，因此事件自动弹出时从当天第一页开始，
     * 不会从第一天的旧剧情重新翻起；此前各天仍保留为旧卷，可用 /30s book <卷号> 重读。
     */
    fun startDayVolume(session: GameSession, paragraph: String?): StoryVolume {
        val text = paragraph?.takeIf { it.isNotBlank() }?.let { plugin.lang.color(it).trim() }
        return StoryVolume.startDayVolume(session.volumes, text)
    }

    fun current(session: GameSession): StoryVolume {
        if (session.volumes.isEmpty()) session.volumes.add(StoryVolume(1, ""))
        return session.volumes.last()
    }

    fun pageCount(paragraphs: List<String>): Int = BookPaginator.paginate(paragraphs.joinToString("\n\n"),
        plugin.configManager.bookLineWidth, plugin.configManager.bookLinesPerPage, plugin.configManager.bookMaxCharsPerPage).size
}
