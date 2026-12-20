package info.cemu.cemu.common.romm

import info.cemu.cemu.common.romm.RomMGameRules.LocalGame
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomMGameRulesTest {
    private fun file(id: Long, name: String) = RomMFile(id, id * 10, name, 1024, "wiiu")

    private fun title(id: Long) = RomMTitle(id, version = 0, region = 2, sizeBytes = 1024)

    private val memeRun = file(1, "Meme Run (US).wua")
    private val starGhost = file(2, "Star Ghost (US).wua")

    @Test
    fun knowsTheFilesCemuOpens() {
        for (name in listOf("a.wua", "a.WUA", "a.wud", "a.wux", "a.iso", "a.wuhb")) {
            assertTrue(name, RomMGameRules.isSupportedFileName(name))
        }
        for (name in listOf("a.rpx", "a.app", "a.zip", "wua", "a.wua.txt")) {
            assertFalse(name, RomMGameRules.isSupportedFileName(name))
        }
    }

    @Test
    fun readsTheFileNameFromAPath() {
        val names = mapOf(
            "content://com.android.externalstorage.documents/tree/1A2B-3C4D%3Awiiu/document/" +
                "1A2B-3C4D%3Awiiu%2FMeme%20Run%20(US).wua" to "Meme Run (US).wua",
            "content://provider/tree/primary%3A/document/primary%3AA%2BB.wua" to "A+B.wua",
            "/storage/emulated/0/100% Game.wua" to "100% Game.wua",
            "/data/mlc01/usr/title/00050000/10143500" to "10143500",
        )
        for ((path, name) in names) assertEquals(name, RomMGameRules.fileName(path))
    }

    @Test
    fun hidesGamesThatAreOnTheDevice() {
        val catalog = listOf(memeRun, starGhost)
        assertEquals(catalog, RomMGameRules.remoteGames(emptyList(), catalog, emptyMap()))
        assertEquals(
            listOf(starGhost),
            RomMGameRules.remoteGames(listOf(LocalGame(5, "meme run (us).wux")), catalog, emptyMap()),
        )
        assertEquals(
            listOf(memeRun),
            RomMGameRules.remoteGames(listOf(LocalGame(7, "ghost.wua")), catalog, mapOf(2L to title(7))),
        )
    }

    @Test
    fun linksGamesOnTheDeviceToTheirRom() {
        val onDevice = listOf(
            LocalGame(0x0005000010111111, "Meme Run (US).wua"),
            LocalGame(0x0005000010222222, "ghost.wua"),
            LocalGame(0x0005000010333333, "Unknown.wua"),
        )
        assertEquals(
            mapOf(
                "0005000010111111" to RomMGameLink(10, 1, "Meme Run (US).wua"),
                "0005000010222222" to RomMGameLink(20, 2, "Star Ghost (US).wua"),
            ),
            RomMGameRules.links(onDevice, listOf(memeRun, starGhost), mapOf(2L to title(0x0005000010222222))),
        )
    }
}
