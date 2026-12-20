package info.cemu.cemu.common.romm

import android.util.Log
import io.github.theprismsystem.romm.RomMFile
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.io.File

/** What Cemu read from a game in RomM when it was first started. */
@Serializable
internal data class RomMTitle(val titleId: Long, val version: Short, val region: Int, val sizeBytes: Long)

/** Keeps what was read from RomM's games, by file ID. */
internal class RomMTitleStore(private val directory: () -> File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val serializer = MapSerializer(Long.serializer(), RomMTitle.serializer())
    private val known: MutableMap<Long, RomMTitle> by lazy {
        runCatching { json.decodeFromString(serializer, stored().readText()) }.getOrDefault(emptyMap()).toMutableMap()
    }

    private fun stored() = File(directory(), "titles.json")

    /** The titles of those [files] that were read and haven't changed since. */
    @Synchronized
    fun of(files: List<RomMFile>): Map<Long, RomMTitle> = files.mapNotNull { file ->
        known[file.fileId]?.takeIf { it.sizeBytes == file.sizeBytes }?.let { file.fileId to it }
    }.toMap()

    @Synchronized
    fun add(file: RomMFile, title: RomMTitle) {
        known[file.fileId] = title
        val partial = File(directory(), "titles.json.part")
        runCatching {
            partial.writeText(json.encodeToString(serializer, known))
            check(partial.renameTo(stored())) { "can't replace it" }
        }.onFailure { Log.w("RomM", "Saving the titles of RomM's games failed: ${it.message}") }
    }
}
