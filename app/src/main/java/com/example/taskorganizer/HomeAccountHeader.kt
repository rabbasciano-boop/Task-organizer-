package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.CartaHeadingFont
import com.example.taskorganizer.ui.theme.ObsidianHeadingFont
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun HomeAccountHeader(
    nickname: String,
    account: SignedInAccount?,
    selectedDate: LocalDate,
    isToday: Boolean,
    formatter: DateTimeFormatter,
    onOpenDrawer: () -> Unit,
    onOpenCalendar: () -> Unit
) {
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0])
    val name = profileGreetingName(nickname, account)
    val formattedDate = formatter.format(selectedDate).replaceFirstChar { it.titlecase(locale) }

    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ProfileAvatarAction(
            account, name, stringResource(R.string.home_open_navigation_menu),
            modifier = Modifier.testTag("home_drawer_avatar"), showMenuBadge = true, onClick = onOpenDrawer
        )
        Column(Modifier.weight(1f)) {
            Text(
                if (isToday) stringResource(R.string.home_date_today, formattedDate) else formattedDate,
                color = if (obsidianTheme) SoftText else Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold
            )
            Text(
                greetingFor(name, resources), modifier = Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()),
                color = MainText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, fontFamily = when {
                    obsidianTheme -> ObsidianHeadingFont
                    OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA -> CartaHeadingFont
                    else -> null
                }
            )
        }
        HomeHeaderAction(R.drawable.ic_nav_calendar, stringResource(R.string.editor_open_calendar), onOpenCalendar)
    }
}

@Composable
internal fun HomeDrawerProfile(
    nickname: String,
    account: SignedInAccount?,
    accountWorking: Boolean,
    onChooseGoogleAccount: (() -> Unit)?,
    onClose: () -> Unit
) {
    val name = profileGreetingName(nickname, account).ifBlank { stringResource(R.string.home_greeting_default_user) }
    val label = stringResource(if (account == null) R.string.accounts_accedi_con_google else R.string.home_change_google_account)
    val nordic = OrganizerPalette.currentTheme == OrganizerTheme.AURORA_NORDIC
    val midnight = OrganizerPalette.currentTheme == OrganizerTheme.AURORA_MIDNIGHT
    val status = when {
        nordic -> Color(0xFF075638)
        midnight -> Color(0xFF79F5BF)
        else -> Success
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        ProfileAvatarAction(
            account, name, label, modifier = Modifier.testTag("drawer_google_avatar"),
            enabled = !accountWorking, onClick = onChooseGoogleAccount
        )
        Column(Modifier.weight(1f)) {
            Text(name, color = MainText, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (account != null) Box(Modifier.size(8.dp).background(status, CircleShape))
                Text(
                    stringResource(if (account == null) R.string.today_modalita_ospite else R.string.today_account_collegato),
                    color = if (account == null) SoftText else status, fontSize = 13.sp
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(painterResource(R.drawable.ic_drawer_close), stringResource(R.string.today_chiudi), tint = SoftText)
        }
    }
    if (onChooseGoogleAccount != null) {
        Surface(
            onClick = onChooseGoogleAccount, enabled = !accountWorking,
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            shape = RoundedCornerShape(16.dp),
            color = when {
                nordic -> Color(0xFFDCE6FF)
                midnight -> Color(0xFF393467)
                else -> CardBlueLight
            },
            contentColor = when {
                nordic -> Color(0xFF253E83)
                midnight -> Color(0xFFEDE9FF)
                else -> MainText
            }
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(13.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_switch_profile), null, Modifier.size(21.dp))
                Text(if (accountWorking) stringResource(R.string.home_google_sign_in_working) else label,
                    fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun ProfileAvatarAction(
    account: SignedInAccount?,
    name: String,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    showMenuBadge: Boolean = false,
    onClick: (() -> Unit)?
) {
    val fallbackName = name.ifBlank { stringResource(R.string.home_greeting_default_user) }
    val initial = account?.email?.firstOrNull()?.uppercase() ?: fallbackName.first().uppercase()
    val actionShape = if (showMenuBadge) RoundedCornerShape(8.dp) else CircleShape
    val action = if (onClick == null) Modifier else Modifier.clip(actionShape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
    Box(modifier.size(48.dp).then(action), contentAlignment = Alignment.Center) {
        AccountAvatar(account?.photoUrl, initial)
        if (showMenuBadge) Box(
            Modifier.align(Alignment.BottomEnd).size(18.dp).background(Gold, CircleShape).border(1.dp, CardBlue, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(painterResource(R.drawable.ic_nav_menu), null, Modifier.size(12.dp), tint = NightBlue)
        }
    }
}

@Composable
private fun HomeHeaderAction(icon: Int, label: String, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        Modifier.size(44.dp).then(if (OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(shape) else Modifier)
            .clip(shape).background(CardBlue.copy(alpha = .92f)).border(1.dp, Gold.copy(alpha = .24f), shape)
            .clickable(onClick = onClick, role = Role.Button).semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), null, modifier = Modifier.size(20.dp), tint = Gold)
    }
}
