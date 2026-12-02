package com.example.taskorganizer

import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme

/** Main destinations used by the app's bottom navigation. */
sealed interface OrganizerScreen {
    val labelResource: Int
    val icon: Int

    data object Today : OrganizerScreen { override val labelResource = R.string.nav_home; override val icon = R.drawable.ic_nav_home }
    data object Activities : OrganizerScreen { override val labelResource = R.string.nav_activities; override val icon = R.drawable.ic_nav_activities }
    data object Lists : OrganizerScreen { override val labelResource = R.string.nav_lists; override val icon = R.drawable.ic_nav_lists }
    data object Calendar : OrganizerScreen { override val labelResource = R.string.nav_calendar; override val icon = R.drawable.ic_nav_calendar }
    data object TimeLog : OrganizerScreen { override val labelResource = R.string.nav_time_log; override val icon = R.drawable.ic_nav_time_log }
    data object Options : OrganizerScreen { override val labelResource = R.string.nav_options; override val icon = R.drawable.ic_nav_settings }

    companion object {
        /** Every app destination, including the calendar reached from Home and the drawer. */
        // Keep existing indexes stable for the screen restored by Android after an update.
        val all = listOf(Today, Activities, Lists, Calendar, Options, TimeLog)

        /** Persistent destinations kept in the bottom bar. */
        val bottomNavigation = listOf(Today, Activities, Lists, TimeLog, Options)
    }
}

@Composable
fun OrganizerNavigationBar(
    selected: OrganizerScreen,
    onSelected: (OrganizerScreen) -> Unit,
    barColor: Color,
    mutedColor: Color,
    selectedColor: Color,
    indicatorColor: Color
) {
    NavigationBar(containerColor = barColor, contentColor = mutedColor) {
        OrganizerScreen.bottomNavigation.forEach { screen ->
            val label = stringResource(screen.labelResource)
            val isSelected = selected == screen
            val goldSelected = isSelected && OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA
            NavigationBarItem(
                selected = isSelected,
                onClick = { onSelected(screen) },
                icon = {
                    if (goldSelected) {
                        Box(Modifier.size(width = 64.dp, height = 32.dp).background(goldFoilBrush(alpha = .32f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                            Icon(painter = painterResource(screen.icon), contentDescription = null)
                        }
                    } else {
                        Icon(painter = painterResource(screen.icon), contentDescription = if (isSelected) null else label)
                    }
                },
                alwaysShowLabel = false,
                label = {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, density.fontScale.coerceAtMost(1f))) {
                        Text(text = label, fontSize = 10.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    }
                },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = selectedColor,
                    selectedTextColor = selectedColor,
                    indicatorColor = if (goldSelected) Color.Transparent else indicatorColor,
                    unselectedIconColor = mutedColor,
                    unselectedTextColor = mutedColor
                )
            )
        }
    }
}
