package info.cemu.cemu.common.romm

import io.github.theprismsystem.romm.RomMFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class RomMTitleStoreTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val file = RomMFile(1, 10, "Meme Run (US).wua", 1024, "wiiu")
    private val title = RomMTitle(0x0005000010143A00, version = 16, region = 2, sizeBytes = 1024)

    private fun store() = RomMTitleStore { folder.root }

    @Test
    fun keepsTitlesForTheNextStart() {
        assertTrue(store().of(listOf(file)).isEmpty())
        store().add(file, title)
        assertEquals(mapOf(1L to title), store().of(listOf(file, file.copy(fileId = 2))))
    }

    @Test
    fun forgetsTheTitleOfAFileThatChanged() {
        store().add(file, title)
        assertTrue(store().of(listOf(file.copy(sizeBytes = 2048))).isEmpty())
    }

    @Test
    fun survivesABrokenFile() {
        File(folder.root, "titles.json").writeText("{")
        assertTrue(store().of(listOf(file)).isEmpty())
        store().add(file, title)
        assertEquals(mapOf(1L to title), store().of(listOf(file)))
    }
}
