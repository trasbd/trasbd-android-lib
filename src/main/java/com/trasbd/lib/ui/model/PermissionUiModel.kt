// CHANGED: moved here from RingBridge (com.trasbd.ringbridge.ui.model) so other apps can use it.
package com.trasbd.lib.ui.model

import com.trasbd.lib.permission.PermissionModel

data class PermissionUiModel(
    val permissionState: PermissionModel.PermissionState,
    val onRequestPermission: () -> Unit
)