package info.cemu.cemu.common.romm

import info.cemu.cemu.nativeinterface.NativeActiveSettings
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.sync.SaveAdapter
import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveTarget
import java.io.File

/** Cemu's saves for the RomM kit. A game is known by its title ID, so not before it was first started. */
internal object CemuSaveAdapter : SaveAdapter {
    private const val HEX = 16

    override val emulator = "cemu"

    override fun target(path: String): SaveTarget? {
        val game = RomMLibrary.knownGame(path) ?: return null
        val key = RomMGameRules.titleKey(game.titleId)
        val romId = RomMManager.romIdFor(path, key) ?: return null
        val nameInRomM = RomMManager.fileForPath(path)?.filename ?: RomMManager.linkFor(path, key)?.fileName.orEmpty()
        return SaveTarget(key, romId, game.name, RomMGameNames.baseName(nameInRomM).ifEmpty { key })
    }

    override fun saveRoot(target: SaveTarget) = File(NativeActiveSettings.getMLCPath(), "usr/save")

    override fun saveMembers(target: SaveTarget): List<SaveMember> =
        CemuSaveRules.members(saveRoot(target), titleId(target))

    override fun accepts(target: SaveTarget, entryName: String) = CemuSaveRules.accepts(titleId(target), entryName)

    private fun titleId(target: SaveTarget) = target.key.toLong(HEX)
}
