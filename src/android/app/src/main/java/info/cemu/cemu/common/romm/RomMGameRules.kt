package info.cemu.cemu.common.romm

import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameLink
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMPaths
import java.net.URLDecoder

/** How the games in RomM join the list. */
internal object RomMGameRules {
    private val EXTENSIONS = setOf("wua", "wud", "wux", "iso", "wuhb")

    /** A game on the device. [fileName] is the name of its folder if it isn't a single file. */
    data class LocalGame(val titleId: Long, val fileName: String)

    fun isSupportedFileName(name: String) = RomMPaths.hasExtension(name, EXTENSIONS)

    /** The key of a game's saves. */
    fun titleKey(titleId: Long) = "%016x".format(titleId)

    /** The name of the file at a path, or at the address that Android's document system gives it. */
    fun fileName(path: String): String {
        if (!path.startsWith("content://")) return path.substringAfterLast('/')
        // URLDecoder is for forms, where a plus is a space
        val document = URLDecoder.decode(path.substringAfterLast('/').replace("+", "%2B"), "UTF-8")
        return document.substringAfterLast('/').substringAfterLast(':')
    }

    /**
     * The games that aren't among those on the device. Cemu tells games apart by their title ID, so
     * it would start the one on the device in place of another with the same.
     */
    fun remoteGames(onDevice: List<LocalGame>, catalog: List<RomMFile>, titles: Map<Long, RomMTitle>): List<RomMFile> {
        val titleIds = onDevice.mapTo(HashSet()) { it.titleId }
        return RomMGameNames.remoteGames(onDevice.map { it.fileName }, catalog)
            .filter { file -> titles[file.fileId]?.let { it.titleId in titleIds } != true }
    }

    /** The games on the device that RomM has as well, by the keys of their saves. */
    fun links(onDevice: List<LocalGame>, catalog: List<RomMFile>, titles: Map<Long, RomMTitle>): Map<String, RomMGameLink> {
        val byName = RomMGameNames.links(onDevice.map { it.fileName }, catalog)
        val byTitleId = catalog.sortedByDescending { it.fileId }
            .mapNotNull { file -> titles[file.fileId]?.let { it.titleId to RomMGameLink(file.romId, file.fileId, file.filename) } }
            .toMap()
        return onDevice.mapNotNull { game ->
            (byName[RomMGameNames.baseName(game.fileName)] ?: byTitleId[game.titleId])?.let { titleKey(game.titleId) to it }
        }.toMap()
    }
}
