package com.nxd4s.app.ui.scan

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nxd4s.app.R
import com.nxd4s.app.scan.ScanOutput
import com.nxd4s.app.scan.Stage
import com.nxd4s.app.ui.home.DisclaimerCard
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultScreen(output: ScanOutput, onBack: () -> Unit, onViewSteps: () -> Unit, onDone: () -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(title = { Text(stringResource(R.string.result_title)) }, navigationIcon = { BackButton(onBack) })
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            StageImage(output, Stage.OVERLAY)
            Text(stringResource(Stage.OVERLAY.description), style = MaterialTheme.typography.bodyMedium)
            OutlinedCard(Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(stringResource(R.string.result_coverage_label)) },
                    trailingContent = {
                        Text(
                            stringResource(R.string.result_coverage_value, output.lesionFraction * 100),
                            style = MaterialTheme.typography.titleMedium,
                        )
                    },
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.result_pixels_label)) },
                    trailingContent = { Text(stringResource(R.string.result_pixels_value, output.lesionPixels)) },
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.result_rdiff_raw_label)) },
                    supportingContent = { Text(stringResource(R.string.result_rdiff_help)) },
                    trailingContent = { Text(String.format(Locale.US, "%.6f", output.rDiffRaw)) },
                )
                HorizontalDivider()
                ListItem(
                    headlineContent = { Text(stringResource(R.string.result_rdiff_label)) },
                    trailingContent = { Text(String.format(Locale.US, "%.6f", output.rDiff)) },
                )
            }
            Text(
                stringResource(R.string.result_limits),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            DisclaimerCard()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = onViewSteps, modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.action_view_steps))
                }
                Button(onClick = onDone, modifier = Modifier.weight(1f)) { Text(stringResource(R.string.action_done)) }
            }
        }
    }
}
