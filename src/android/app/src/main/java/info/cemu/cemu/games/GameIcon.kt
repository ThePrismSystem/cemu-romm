package info.cemu.cemu.games

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import info.cemu.cemu.R
import info.cemu.cemu.common.romm.RomMLibrary
import info.cemu.cemu.common.romm.isInRomM
import info.cemu.cemu.nativeinterface.NativeGameTitles
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.withContext

private fun Modifier.iconBorder(borderColor: Color) =
    border(
        width = Dp.Hairline,
        color = borderColor,
        shape = RoundedCornerShape(8.dp)
    ).clip(RoundedCornerShape(8.dp))

/** RomM's cover, which is taller than it is wide. */
@Composable
private fun RomMCover(game: NativeGameTitles.Game, modifier: Modifier) {
    val cover by produceState(RomMLibrary.coverInMemory(game), game.path) {
        RomMLibrary.coverChanges.onStart { emit(Unit) }
            .collect { value = withContext(Dispatchers.IO) { RomMLibrary.cover(game) } }
    }

    when (val image = cover) {
        null -> Icon(
            modifier = modifier,
            painter = painterResource(R.drawable.ic_question_mark),
            contentDescription = null
        )

        else -> Image(modifier = modifier, bitmap = image, contentDescription = null)
    }
}

@Composable
fun GameIcon(
    game: NativeGameTitles.Game,
    modifier: Modifier,
) {
    if (game.isInRomM) {
        RomMCover(game, modifier)
        return
    }

    val borderColor = MaterialTheme.colorScheme.onSurface

    if (game.icon != null) {
        Image(
            modifier = modifier.iconBorder(borderColor),
            bitmap = game.icon!!,
            contentDescription = null
        )
    } else {
        Icon(
            modifier = modifier.iconBorder(borderColor),
            painter = painterResource(R.drawable.ic_question_mark),
            contentDescription = null
        )
    }
}