package info.cemu.cemu.common.romm

import info.cemu.cemu.nativeinterface.NativeEmulation
import info.cemu.cemu.nativeinterface.NativeGameTitles
import io.github.theprismsystem.romm.RomMCatalog
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.sync.RomMGameSession
import io.github.theprismsystem.romm.sync.RomMSaveSync
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** RomM around a game. */
object RomMGame {
    private const val CONNECT_TIMEOUT_MS = 15_000L
    private const val UPLOAD_TIMEOUT_MS = 10_000L

    sealed interface Start {
        /** The game can start from [path]. */
        data class Ready(val path: String) : Start
        data object Unreachable : Start
        data object NotInRomM : Start
    }

    /** Returns when the game's saves are in place and, if it is in RomM, it can be read. */
    suspend fun prepare(path: String): Start = withContext(Dispatchers.IO) {
        if (!RomMPaths.isRomMPath(path)) {
            if (RomMLibrary.isSignedIn()) {
                RomMLibrary.learnTitle(path)
                RomMGameSession.prepare(path)
            }
            return@withContext Start.Ready(path)
        }
        val file = RomMLibrary.findFile(path)
            ?: return@withContext if (RomMManager.isConnected()) Start.NotInRomM else Start.Unreachable
        if (withTimeoutOrNull(CONNECT_TIMEOUT_MS) { RomMManager.ensureConnected() } != true) return@withContext Start.Unreachable
        RomMLibrary.learnTitle(file.path)
        RomMGameSession.prepare(file.path)
        for (addOn in RomMManager.filesOfRom(file.romId)) {
            if (addOn.category in RomMCatalog.ADD_ON_CATEGORIES && RomMGameRules.isSupportedFileName(addOn.filename)) {
                NativeGameTitles.addTitleFromPath(addOn.path)
            }
        }
        if (RomMManager.isConnected()) Start.Ready(file.path) else Start.Unreachable
    }

    /** Call when the player quits, as the process ends with the game. Returns once its save is in RomM. */
    suspend fun finish() = withContext(Dispatchers.IO) {
        if (!RomMGameSession.isPlaying) return@withContext
        NativeEmulation.pauseTitle()
        RomMGameSession.stopped()
        RomMSaveSync.awaitUpload(UPLOAD_TIMEOUT_MS)
    }
}
