package com.trasbd.lib.ui.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.trasbd.lib.permission.PermissionModel.PermissionState
import com.trasbd.lib.ui.model.PermissionUiModel

/**
 * A row with one [PermissionCard] for each permission that still has to be granted. A granted
 * permission has no card, and nothing is drawn once all of them are granted.
 *
 * Each entry is a card title and its permission, written as "title" to permission. "vararg" means
 * that any number of entries can be passed, separated by commas.
 *
 * UNKNOWN is hidden too. It is the state before the first check has finished, so showing it would
 * make the cards flash on every start. An app therefore has to call update() when it opens.
 */
@Composable
fun PermissionCards(
    vararg permissions: Pair<String, PermissionUiModel>,
    modifier: Modifier = Modifier
) {
    val missing = permissions.filter { (_, permission) ->
        permission.permissionState != PermissionState.GRANTED &&
                permission.permissionState != PermissionState.UNKNOWN
    }
    // Without this, an empty Row would still get the spacing of the Column around it
    if (missing.isEmpty()) return

    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Equal weights share the width, so a single remaining card fills the row
        missing.forEach { (title, permission) ->
            PermissionCard(title, permission, Modifier.weight(1f))
        }
    }
}
