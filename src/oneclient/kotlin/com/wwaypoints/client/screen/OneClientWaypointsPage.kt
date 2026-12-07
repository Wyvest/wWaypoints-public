package com.wwaypoints.client.screen

import androidx.compose.foundation.background
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.CardBorder
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.wwaypoints.WaypointsClient
import com.wwaypoints.client.ColorUtil
import com.wwaypoints.client.Waypoint
import com.wwaypoints.client.WaypointColors
import com.wwaypoints.client.WaypointCreationStyle
import com.wwaypoints.client.WaypointLabelPresetService
import com.wwaypoints.client.label.preset.LabelPresetStore
import com.wwaypoints.client.sharing.PartyNewWaypointPlacement
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.core.BlockPos
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.MasterDetailLayout
import org.polyfrost.design.ui.components.NavItem
import org.polyfrost.design.ui.components.NumberField
import org.polyfrost.design.ui.components.PanelHeader
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import kotlin.math.roundToInt
import kotlin.math.sqrt

@Composable
internal fun OneClientWaypointsMenu(modifier: Modifier = Modifier) {
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            OneClientPages.changed()
        }
    }
    Box(modifier.fillMaxSize()) {
        MasterDetailLayout(
            list = { WaypointList() },
            detail = {
                val selected = live { selectedId.value?.let { manager.getById(it) } }
                if (selected == null) NoSelection() else WaypointEditor(selected)
            },
            listWidth = 300.dp,
        )
    }
}
