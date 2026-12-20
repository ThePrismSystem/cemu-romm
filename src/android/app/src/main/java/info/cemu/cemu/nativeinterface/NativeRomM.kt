package info.cemu.cemu.nativeinterface

import androidx.annotation.Keep

object NativeRomM {
    @Keep
    data class Title(val titleId: Long, val version: Short, val region: Int)

    /** Reads the title at a path; null if it isn't one that Cemu can start. Blocking. */
    @JvmStatic
    external fun readTitle(path: String): Title?

    @Keep
    data class TitleStats(
        val isFavorite: Boolean,
        val lastPlayedYear: Short,
        val lastPlayedMonth: Short,
        val lastPlayedDay: Short,
        val minutesPlayed: Int,
    )

    @JvmStatic
    external fun getTitleStats(titleId: Long): TitleStats
}
