package com.trasbd.lib.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.unit.dp

/**
 * A device's battery level as an icon, a percentage and a bar. The layout is copied from
 * RingStatusCard in RingBridge, so that every app shows it the same way.
 *
 * At [lowLevel] or below, the icon becomes a warning and the bar turns red. The default is the
 * limit RingBridge uses. It can be changed because some devices stop working at a higher level.
 */
@Composable
fun BatteryRow(level: Int, lowLevel: Int = 20) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                when {
                    level <= lowLevel -> "⚠️"
                    level > 80 -> "🔋"
                    else -> "🪫"
                }
            )
            Text("Battery: $level%", style = MaterialTheme.typography.bodyMedium)
        }

        LinearProgressIndicator(
            progress = { level / 100f }, // The bar expects 0 to 1
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp),
            color = if (level > lowLevel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
    }
}
