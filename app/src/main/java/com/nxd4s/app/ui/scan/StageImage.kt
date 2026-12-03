package com.nxd4s.app.ui.scan

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import com.nxd4s.app.R
import com.nxd4s.app.scan.ScanOutput
import com.nxd4s.app.scan.Stage

/** A stage image, square, scaled without smoothing so the 256 px result is shown as computed. */
@Composable
fun StageImage(output: ScanOutput, stage: Stage, modifier: Modifier = Modifier) {
    val bitmap = output.images.getValue(stage)
    val image = remember(bitmap) { bitmap.asImageBitmap() }
    Image(
        bitmap = image,
        contentDescription = stringResource(R.string.cd_stage_image, stringResource(stage.title)),
        contentScale = ContentScale.Crop,
        filterQuality = FilterQuality.None,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(MaterialTheme.shapes.medium),
    )
}
