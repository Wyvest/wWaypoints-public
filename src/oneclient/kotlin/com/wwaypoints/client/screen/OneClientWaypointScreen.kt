package com.wwaypoints.client.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.polyfrost.oneconfig.api.ui.v1.platform.OneConfigComposeScreen
import org.polyfrost.oneconfig.api.ui.v1.components.Divider
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.IconButton
import org.polyfrost.oneconfig.api.ui.v1.components.SurfaceKind
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.themedSurface
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme

/**
 * The wWaypoints menu as its own window in the active OneClient theme. It keeps the
 * classic menu's role (pick a waypoint on the left, edit it on the right) while every
 * surface, control and icon comes from OneConfig's UI kit.
 */
internal class OneClientWaypointScreen(parent: Screen?) :
    OneConfigComposeScreen(Component.literal("Waypoints"), parent, RenderMode.OnDemand) {
    @Composable
    override fun Content() {
        val theme = OneConfigTheme.current
        val spacing = theme.spacing
        val density = LocalDensity.current
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            // OneClient's own window: a 1391x700 dp layout shrunk to fit 90% of the screen.
            val fit = minOf(
                0.9f * constraints.maxWidth / (WINDOW_WIDTH * density.density),
                0.9f * constraints.maxHeight / (WINDOW_HEIGHT * density.density),
                1f,
            ).coerceAtLeast(0.25f)
            CompositionLocalProvider(LocalDensity provides Density(density.density * fit, density.fontScale)) {
                Column(
                    Modifier.size(WINDOW_WIDTH.dp, WINDOW_HEIGHT.dp)
                        .themedSurface(SurfaceKind.Panel, shape = theme.backgroundShape)
                        .padding(spacing.xl),
                    verticalArrangement = Arrangement.spacedBy(spacing.l),
                ) {
                    Header()
                    Divider()
                    OneClientWaypointsMenu(Modifier.weight(1f))
                }
            }
        }
    }

    @Composable
    private fun Header() {
        val spacing = OneConfigTheme.current.spacing
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon("list", null, Modifier.size(20.dp), tint = OneConfigTheme.accent)
            Column(Modifier.weight(1f).padding(start = spacing.m)) {
                Text("Waypoints", style = OneConfigTheme.typography.titleLarge)
                Muted(live { worldName() })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(spacing.s)) {
                IconButton("settings", "wWaypoints settings", { OneClientPages.open(OneClientPages.GENERAL) })
                IconButton("close", "Close", ::dismiss)
            }
        }
    }

    private companion object {
        const val WINDOW_WIDTH = 1391f
        const val WINDOW_HEIGHT = 700f
    }

    override val pausesGame: Boolean get() = false


    private fun worldName(): String {
        val client = Minecraft.getInstance()
        client.currentServer?.let { return it.name }
        return client.singleplayerServer?.worldData?.levelName ?: "No world loaded"
    }
}
