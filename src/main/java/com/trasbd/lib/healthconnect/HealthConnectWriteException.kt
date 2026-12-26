// CHANGED: moved here from RingBridge (com.trasbd.ringbridge.healthconnect) so other apps can use it.
package com.trasbd.lib.healthconnect

class HealthConnectWriteException(
    message: String,
    cause: Throwable? = null
) : RuntimeException(message, cause)