package info.cemu.cemu.common.romm

import android.content.Context
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.fragment.app.FragmentManager
import info.cemu.cemu.common.romm.RomMGameRules.LocalGame
import info.cemu.cemu.nativeinterface.NativeGameTitles.Game
import info.cemu.cemu.nativeinterface.NativeRomM
import io.github.theprismsystem.romm.RomMCovers
import io.github.theprismsystem.romm.RomMFile
import io.github.theprismsystem.romm.RomMGameNames
import io.github.theprismsystem.romm.RomMManager
import io.github.theprismsystem.romm.RomMPaths
import io.github.theprismsystem.romm.sync.RomMSaveSync
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/** Whether the game is in RomM rather than on the device. */
val Game.isInRomM: Boolean get() = RomMPaths.isRomMPath(path)

/** Whether Cemu knows the title ID, which it reads when a game from RomM is first started. */
val Game.isTitleKnown: Boolean get() = titleId > 0

/** Cemu's side of the RomM library. */
object RomMLibrary {
    private const val COVERS_IN_MEMORY = 64

    /** A game whose title ID is known. */
    internal data class KnownGame(val titleId: Long, val name: String)

    private fun events() = MutableSharedFlow<Unit>(extraBufferCapacity = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    private val _changes = events()
    private val _coverChanges = events()

    /** Emits when the list should be put together again. */
    val changes: SharedFlow<Unit> = _changes

    /** Emits when covers that weren't there before may be now. */
    val coverChanges: SharedFlow<Unit> = _coverChanges

    private val titles = RomMTitleStore { RomMManager.rommDirectory() }
    private val onDevice = ConcurrentHashMap<String, KnownGame>() // by path
    private val covers = LruCache<Long, ImageBitmap>(COVERS_IN_MEMORY)

    fun initialize(context: Context) {
        RomMSaveSync.install(CemuSaveAdapter)
        RomMManager.initialize(context, CemuRomMHost(context))
        RomMManager.scope.launch {
            RomMManager.status.map { isSignedIn() }.distinctUntilChanged().collect { onLibraryChanged() }
        }
    }

    internal fun isSignedIn() = RomMManager.isInitialized && RomMManager.prefs.hasCredentials

    fun onLibraryChanged() {
        _changes.tryEmit(Unit)
    }

    internal fun onCoversChanged() {
        covers.evictAll()
        _coverChanges.tryEmit(Unit)
    }

    /** Gets the list from RomM again. */
    fun refresh() {
        if (!isSignedIn()) return
        RomMManager.scope.launch { if (RomMManager.ensureConnected()) RomMManager.refreshLibrary() }
    }

    /** RomM's games for the list, given those [found] on the device. Blocking. */
    fun games(found: Collection<Game>): List<Game> {
        for (game in found) onDevice[game.path] = KnownGame(game.titleId, game.name.orEmpty())
        if (!isSignedIn()) return emptyList()
        RomMManager.gamePaths() // reads the stored list if that hasn't happened yet
        val catalog = RomMManager.catalog
        val known = titles.of(catalog)
        val local = found.map { LocalGame(it.titleId, RomMGameRules.fileName(it.path)) }
        RomMManager.onGamesScanned(catalog.mapTo(HashSet()) { it.path }, RomMGameRules.links(local, catalog, known))
        RomMManager.onScanStarted() // ends at once, because the list doesn't read games
        val names = RomMGameNames.names(catalog)
        return RomMGameRules.remoteGames(local, catalog, known).map { gameOf(it, names.getValue(it.fileId), known[it.fileId]) }
    }

    private fun gameOf(file: RomMFile, name: String, title: RomMTitle?): Game {
        val stats = title?.let { NativeRomM.getTitleStats(it.titleId) }
        return Game(
            titleId = title?.titleId ?: -file.fileId,
            path = file.path,
            name = name,
            version = title?.version ?: 0,
            dlc = 0,
            region = title?.region ?: 0,
            lastPlayedYear = stats?.lastPlayedYear ?: 0,
            lastPlayedMonth = stats?.lastPlayedMonth ?: 0,
            lastPlayedDay = stats?.lastPlayedDay ?: 0,
            minutesPlayed = stats?.minutesPlayed ?: 0,
            isFavorite = stats?.isFavorite ?: false,
            _icon = null,
        )
    }

    /** The file of a `romm://` path, whatever the name in it. Gets RomM's list again if it isn't in it. */
    internal suspend fun findFile(path: String): RomMFile? {
        if (!isSignedIn()) return null
        return RomMManager.fileForPath(path) ?: run {
            if (RomMManager.ensureConnected()) RomMManager.refreshLibrary()
            RomMManager.fileForPath(path)
        }
    }

    internal fun knownGame(path: String): KnownGame? {
        val file = RomMManager.fileForPath(path) ?: return onDevice[path]
        val title = titles.of(listOf(file))[file.fileId] ?: return null
        return KnownGame(title.titleId, file.romName ?: RomMGameNames.baseName(file.filename))
    }

    /** Reads a game's title ID if it isn't known. A streamed game needs a connection for it. Blocking. */
    internal fun learnTitle(path: String) {
        if (knownGame(path) != null) return
        val title = NativeRomM.readTitle(path) ?: return
        val file = RomMManager.fileForPath(path)
        if (file == null) {
            onDevice[path] = KnownGame(title.titleId, RomMGameNames.baseName(RomMGameRules.fileName(path)))
        } else {
            titles.add(file, RomMTitle(title.titleId, title.version, title.region, file.sizeBytes))
        }
    }

    fun coverInMemory(game: Game): ImageBitmap? = RomMPaths.fileId(game.path)?.let(covers::get)

    /** RomM's cover for one of its games; null if it has none. Blocking. */
    fun cover(game: Game): ImageBitmap? {
        coverInMemory(game)?.let { return it }
        val file = RomMManager.fileForPath(game.path) ?: return null
        val image = RomMCovers.coverFile(file.romId)?.let { BitmapFactory.decodeFile(it.path) }?.asImageBitmap() ?: return null
        covers.put(file.fileId, image)
        return image
    }

    /** Whether the game's menu offers the saves in RomM. */
    fun canPickSaves(game: Game) = isSignedIn() && RomMSaveSync.canPick(game.path)

    fun pickSaves(game: Game, fragmentManager: () -> FragmentManager?) =
        RomMSaveSync.openPicker(game.path) { fragmentManager() }
}
