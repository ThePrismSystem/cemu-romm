package info.cemu.cemu.common.romm

import android.content.Context
import androidx.appcompat.app.AppCompatActivity
import info.cemu.cemu.R
import info.cemu.cemu.nativeinterface.NativeActiveSettings
import io.github.theprismsystem.romm.RomMHost
import io.github.theprismsystem.romm.StreamingStatsSetting
import io.github.theprismsystem.romm.ui.StreamingStatsPreference
import java.io.File

/** What the RomM kit needs from Cemu. */
internal class CemuRomMHost(context: Context) : RomMHost {
    private companion object {
        const val WII_U = "wiiu"
    }

    override val tabsBySlug = mapOf(WII_U to WII_U)

    override val platformsJson = """["$WII_U"]"""

    /** Archives are read in compressed blocks of up to 64 KiB, from a few places at once. */
    override val engineTuningJson = """{"cache":{"block_size_mib":1.0,"foreground_slots":4,""" +
        """"background_workers":4,"read_ahead":{"maximum_blocks":128},""" +
        """"progressive":{"minimum_open_seconds":5.0,"minimum_read_calls":64}}}"""

    override val supportsSaveStates = false

    override val streamingStats: StreamingStatsSetting = StreamingStatsPreference(context)

    override fun userDirectory() = File(NativeActiveSettings.getUserDataPath())

    override fun requestLibraryRescan() = RomMLibrary.onLibraryChanged()

    override fun onCoversChanged() = RomMLibrary.onCoversChanged()

    override fun isSupportedFileName(name: String) = RomMGameRules.isSupportedFileName(name)

    override fun applyTheme(activity: AppCompatActivity) = activity.setTheme(R.style.Theme_Cemu_RomM)
}
