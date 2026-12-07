package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.IconButton

/**
 * The wWaypoints menu as its own window in the active OneClient theme, at the classic
 * menu's size. It keeps the classic role (pick a waypoint on the left, edit it on the
 * right) while every surface, control and icon comes from OneConfig's UI kit.
 */
internal class OneClientWaypointScreen(parent: Screen?) : OneClientWindowScreen("Waypoints", parent, "list") {
    @Composable
    override fun subtitle(): String = live { worldName() }

    @Composable
    override fun RowScope.HeaderActions() {
        IconButton("settings", "wWaypoints settings", { OneClientPages.open(OneClientPages.GENERAL) })
    }

    @Composable
    override fun ColumnScope.Body() {
        OneClientWaypointsMenu(Modifier.weight(1f))
    }

    private fun worldName(): String {
        val client = Minecraft.getInstance()
        client.currentServer?.let { return it.name }
        return client.singleplayerServer?.worldData?.levelName ?: "No world loaded"
    }
}
