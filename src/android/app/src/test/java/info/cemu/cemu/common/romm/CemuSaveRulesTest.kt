package info.cemu.cemu.common.romm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class CemuSaveRulesTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val title = 0x0005000010143A00L
    private val save = "00050000/10143a00/user"

    private fun write(name: String) = File(folder.root, name).apply {
        parentFile!!.mkdirs()
        writeText(name)
    }

    @Test
    fun aSaveIsWhatTheGameWroteForAllAccounts() {
        val main = write("$save/80000001/slot0/game.sav")
        write("$save/common/settings.dat")
        write("00050000/10143a00/meta/meta.xml")
        write("00050000/10143b00/user/80000001/game.sav")

        val members = CemuSaveRules.members(folder.root, title)
        assertEquals(listOf("$save/80000001/slot0/game.sav", "$save/common/settings.dat"), members.map { it.name })
        assertEquals(main, members.first().file)
    }

    @Test
    fun aGameWithoutASaveHasNoMembers() {
        assertTrue(CemuSaveRules.members(folder.root, title).isEmpty())
    }

    @Test
    fun onlyFilesOfTheGamesOwnSaveAreAccepted() {
        assertTrue(CemuSaveRules.accepts(title, "$save/80000001/slot0/game.sav"))
        assertFalse(CemuSaveRules.accepts(title, "$save/"))
        assertFalse(CemuSaveRules.accepts(title, "$save/../meta/meta.xml"))
        assertFalse(CemuSaveRules.accepts(title, "00050000/10143a00/meta/meta.xml"))
        assertFalse(CemuSaveRules.accepts(title, "00050000/10143b00/user/80000001/game.sav"))
        assertFalse(CemuSaveRules.accepts(title, "/$save/80000001/game.sav"))
    }
}
