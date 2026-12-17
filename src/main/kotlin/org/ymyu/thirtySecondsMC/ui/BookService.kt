package org.ymyu.thirtySecondsMC.ui

import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.BookMeta
import org.bukkit.persistence.PersistentDataType
import org.ymyu.thirtySecondsMC.ThirtySecondsMC
import org.ymyu.thirtySecondsMC.model.GameSession
import org.ymyu.thirtySecondsMC.model.ItemDef
import org.ymyu.thirtySecondsMC.model.PlayerData

/** 生成成书物品，并负责幸存者手记与彩蛋图鉴的渲染。 */
class BookService(private val plugin: ThirtySecondsMC) {
    val bookKey = NamespacedKey(plugin, "owned_book")

    fun isOwnedBook(item: ItemStack?): Boolean {
        val meta = item?.itemMeta ?: return false
        return meta.persistentDataContainer.has(bookKey, PersistentDataType.BYTE)
    }

    fun buildBook(title: String, author: String, text: String): ItemStack {
        val pages = BookPaginator.paginate(text, plugin.configManager.bookLineWidth,
            plugin.configManager.bookLinesPerPage, plugin.configManager.bookMaxCharsPerPage)
        return buildBookFromPages(title, author, pages)
    }

    fun buildBookFromPages(title: String, author: String, pages: List<String>): ItemStack {
        val item = ItemStack(Material.WRITTEN_BOOK, 1)
        val meta = item.itemMeta as? BookMeta
        if (meta != null) {
            meta.title = truncate(title, 32)
            meta.author = truncate(author, 32)
            meta.generation = BookMeta.Generation.ORIGINAL
            val safePages = ArrayList<String>()
            for (i in 0 until minOf(pages.size, 100)) safePages.add(pages[i])
            if (safePages.isEmpty()) safePages.add("")
            meta.pages = safePages
            meta.persistentDataContainer.set(bookKey, PersistentDataType.BYTE, 1.toByte())
            item.itemMeta = meta
        }
        return item
    }

    fun buildJournal(session: GameSession, volumeIndex: Int = -1): ItemStack? {
        if (session.volumes.isEmpty()) return null
        val index = if (volumeIndex < 0) session.volumes.size - 1 else minOf(volumeIndex, session.volumes.size - 1)
        val volume = session.volumes[index]
        val base = plugin.lang.tr("book.title")
        val title = plugin.lang.tr("book.title_with_volume", "base", stripColor(base), "volume", volume.number)
        val author = plugin.lang.tr("book.author")
        return buildBook(title, author, volume.paragraphs.joinToString("\n\n"))
    }

    fun openJournal(player: Player, session: GameSession, volumeIndex: Int = -1) {
        val book = buildJournal(session, volumeIndex)
        if (book == null) { plugin.lang.msg(player, "book.empty"); return }
        player.openBook(book)
    }

    fun buildCodex(profile: PlayerData): ItemStack {
        val locale = plugin.lang.locale
        val sb = StringBuilder()
        sb.append(plugin.lang.tr("codex.intro", "unlocked", profile.unlockedEggs.size, "total", plugin.gameData.eggs.size)).append("\n\n")
        for (egg in plugin.gameData.eggs.values) {
            val unlocked = profile.unlockedEggs.contains(egg.id)
            val name = ItemDef.localized(egg.name, locale, egg.id)
            val hint = ItemDef.localized(egg.hint, locale, "")
            val source = ItemDef.localized(egg.source, locale, "")
            if (unlocked) {
                sb.append(plugin.lang.tr("codex.entry_unlocked", "name", name, "hint", hint, "source", source, "rarity", egg.rarity))
            } else {
                sb.append(plugin.lang.tr("codex.entry_locked", "hint", hint, "rarity", egg.rarity))
            }
            sb.append("\n\n")
        }
        return buildBook(plugin.lang.tr("codex.title"), plugin.lang.tr("book.author"), sb.toString())
    }

    fun openCodex(player: Player, profile: PlayerData) { player.openBook(buildCodex(profile)) }

    private fun truncate(input: String?, max: Int): String {
        val safe = input ?: ""
        return if (safe.length <= max) safe else safe.substring(0, max)
    }

    companion object {
        fun stripColor(input: String?): String = input?.replace(Regex("\u00A7[0-9a-fA-Fk-oK-OrR]"), "") ?: ""
    }
}
