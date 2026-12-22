package com.wwaypoints.client.screen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import com.wwaypoints.WaypointsClient

// Shared state and helpers of the OneClient Waypoints window. Edits here are coordinated.

internal val manager get() = WaypointsClient.waypointManager

/** Selection survives page switches inside one OneClient window session. */
internal val selectedId = mutableStateOf<String?>(null)

internal fun selectWaypoint(id: String) {
    selectedId.value = id
    Snapshot.sendApplyNotifications()
}
