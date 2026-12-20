package info.cemu.cemu.common.romm

import io.github.theprismsystem.romm.sync.SaveMember
import io.github.theprismsystem.romm.sync.SaveSets
import java.io.File

/**
 * A save travels as files named relative to `usr/save` on the console's storage, so the archive can
 * also be unpacked there by hand.
 */
internal object CemuSaveRules {
    private const val HIGH_SHIFT = 32
    private const val LOW_MASK = 0xFFFFFFFFL

    private fun folder(titleId: Long) = "%08x/%08x/user".format(titleId ushr HIGH_SHIFT, titleId and LOW_MASK)

    fun members(root: File, titleId: Long): List<SaveMember> {
        val name = folder(titleId)
        val folder = File(root, name)
        return folder.walkTopDown().filter { it.isFile }
            .map { SaveMember("$name/${it.relativeTo(folder).invariantSeparatorsPath}", it) }
            .sortedBy { it.name }.toList()
    }

    fun accepts(titleId: Long, name: String): Boolean =
        SaveSets.isSafeRelative(name) && name.startsWith("${folder(titleId)}/") && !name.endsWith('/')
}
