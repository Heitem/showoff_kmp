package com.heitemol.showoff

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.heitemol.showoff.resources.Res
import com.heitemol.showoff.resources.logo_mark
import org.jetbrains.compose.resources.painterResource
import androidx.compose.foundation.Image
import androidx.compose.ui.tooling.preview.Preview

enum class AppSection(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    Shows("Shows", Icons.Filled.Movie, Icons.Outlined.Movie),
    Games("Games", Icons.Filled.SportsEsports, Icons.Outlined.SportsEsports),
    UpNext("Up Next", Icons.Filled.PlayCircle, Icons.Outlined.PlayCircle),
    Cinema("Cinema", Icons.Filled.Theaters, Icons.Outlined.Theaters),
    Stats("Stats", Icons.Filled.BarChart, Icons.Outlined.BarChart),
    Profile("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

private val NAV_GROUPS = listOf(
    "Library" to listOf(AppSection.Shows, AppSection.Games, AppSection.UpNext),
    "Discover" to listOf(AppSection.Cinema),
    "App" to listOf(AppSection.Stats, AppSection.Profile),
)

private val RAIL_WIDTH = 84.dp
private val DRAWER_WIDTH = 232.dp

@OptIn(ExperimentalMaterial3Api::class)
@Preview
@Composable
fun AdaptiveScaffold(
    section: AppSection = AppSection.Shows,
    onSelectSection: (AppSection) -> Unit = {},
    windowSize: WindowSize = WindowSize(1920.dp, 1080.dp),
    showAddAction: Boolean = true,
    addLabel: String = "New",
    onAddClick: () -> Unit = {},
    topBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit = {},
) {
    if (windowSize.isCompact) {
        Scaffold(
            containerColor = DarkBackground,
            topBar = topBar,
            bottomBar = {
                NavigationBar(
                    containerColor = SidebarBg,
                    contentColor = TextPrimary,
                ) {
                    AppSection.entries.forEach { s ->
                        val selected = s == section
                        NavigationBarItem(
                            selected = selected,
                            onClick = { onSelectSection(s) },
                            icon = {
                                Icon(
                                    if (selected) s.selectedIcon else s.unselectedIcon,
                                    contentDescription = s.label,
                                )
                            },
                            label = {
                                Text(
                                    text = s.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = PrimaryPurpleLight,
                                selectedTextColor = PrimaryPurpleLight,
                                unselectedIconColor = TextSecondary,
                                unselectedTextColor = TextSecondary,
                                indicatorColor = SelectionFill,
                            ),
                        )
                    }
                }
            },
            floatingActionButton = {
                if (showAddAction) {
                    FloatingActionButton(
                        onClick = onAddClick,
                        containerColor = PrimaryPurple,
                        contentColor = Color.White,
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Default.Add, "Add")
                    }
                }
            },
            content = content,
        )
    } else {
        val expanded = windowSize.isExpanded
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(DarkBackground),
        ) {
            SideRail(
                section = section,
                onSelectSection = onSelectSection,
                expanded = expanded,
                showAddAction = showAddAction,
                addLabel = addLabel,
                onAddClick = onAddClick,
            )
            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = DarkBackground,
                topBar = topBar,
                content = content,
            )
        }
    }
}

@Composable
private fun SideRail(
    section: AppSection,
    onSelectSection: (AppSection) -> Unit,
    expanded: Boolean,
    showAddAction: Boolean,
    addLabel: String,
    onAddClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(if (expanded) DRAWER_WIDTH else RAIL_WIDTH)
            .fillMaxHeight()
            .background(SidebarBg)
            .padding(
                top = titleBarInset + 14.dp,
                bottom = 16.dp,
                start = if (expanded) 14.dp else 12.dp,
                end = if (expanded) 14.dp else 12.dp,
            ),
    ) {
        BrandMark(expanded)
        Spacer(Modifier.height(if (expanded) 18.dp else 16.dp))

        if (showAddAction) {
            AddAction(expanded, addLabel, onAddClick)
            Spacer(Modifier.height(18.dp))
        }

        NAV_GROUPS.forEachIndexed { groupIndex, (header, sections) ->
            if (expanded) {
                Text(
                    modifier = Modifier.padding(start = 10.dp, bottom = 6.dp),
                    text = header.uppercase(),
                    color = TextTertiary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            } else if (groupIndex > 0) {
                Spacer(Modifier.height(10.dp))
            }
            sections.forEach { s ->
                NavRow(
                    section = s,
                    selected = s == section,
                    expanded = expanded,
                    onClick = { onSelectSection(s) },
                )
                Spacer(Modifier.height(2.dp))
            }
            if (expanded && groupIndex < NAV_GROUPS.lastIndex) {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun BrandMark(expanded: Boolean) {
    if (expanded) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Image(
                modifier = Modifier.size(28.dp),
                painter = painterResource(Res.drawable.logo_mark),
                contentDescription = "Show Off",
            )
            Text(
                text = "Show Off",
                color = TextPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
            )
        }
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                modifier = Modifier.size(32.dp),
                painter = painterResource(Res.drawable.logo_mark),
                contentDescription = "Show Off",
            )
        }
    }
}

@Composable
private fun AddAction(
    expanded: Boolean,
    addLabel: String,
    onAddClick: () -> Unit,
) {
    if (expanded) {
        Button(
            modifier = Modifier
                .fillMaxWidth()
                .height(40.dp),
            onClick = onAddClick,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
            shape = RoundedCornerShape(10.dp),
        ) {
            Icon(
                modifier = Modifier.size(18.dp),
                imageVector = Icons.Default.Add,
                contentDescription = null,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = addLabel,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp
            )
        }
    } else {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            FilledIconButton(
                modifier = Modifier.size(44.dp),
                onClick = onAddClick,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = PrimaryPurple,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(11.dp),
            ) {
                Icon(Icons.Default.Add, addLabel)
            }
        }
    }
}

@Composable
private fun NavRow(
    section: AppSection,
    selected: Boolean,
    expanded: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val hovered by interaction.collectIsHoveredAsState()
    val bg = when {
        selected -> SelectionFill
        hovered -> HoverFill
        else -> Color.Transparent
    }
    val tint = if (selected) PrimaryPurpleLight else TextSecondary
    val labelColor = if (selected) TextPrimary else TextSecondary

    if (expanded) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .hoverable(interaction)
                .clickable(onClick = onClick)
                .background(bg)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(20.dp),
                imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                contentDescription = section.label,
                tint = tint,
            )
            Spacer(Modifier.width(11.dp))
            Text(
                text = section.label,
                color = labelColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 14.sp,
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .hoverable(interaction)
                .clickable(onClick = onClick)
                .background(bg)
                .padding(vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                modifier = Modifier.size(22.dp),
                imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                contentDescription = section.label,
                tint = tint,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = section.label,
                color = labelColor,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontSize = 10.sp,
            )
        }
    }
}
