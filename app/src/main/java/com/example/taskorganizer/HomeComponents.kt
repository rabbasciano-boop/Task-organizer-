package com.example.taskorganizer

import androidx.compose.ui.res.stringResource

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.ObsidianColors
import com.example.taskorganizer.ui.theme.ObsidianHeadingFont
import java.io.ByteArrayOutputStream
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeAgendaTaskCard(
    task: OrganizerTask,
    onToggle: () -> Unit,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit,
    onPostpone: (() -> Unit)? = null,
    postponeByOneDay: Boolean = false,
    onToggleSubtask: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val subtaskDescription = if (task.subtasks.isEmpty()) "" else ", " + resources.getString(R.string.subtasks_accessibility, task.subtasks.count { it.done }, task.subtasks.size)
    val toggleActionDescription = stringResource(if (task.completed) R.string.home_card_todo_action else R.string.home_card_complete_action)
    val deleteActionDescription = stringResource(R.string.home_card_delete_action)
    val taskDescription = stringResource(R.string.home_card_description, task.title, formatTimeRange(task) ?: stringResource(R.string.home_card_no_time), categoryLabel(resources, task.category), stringResource(if (task.completed) R.string.home_card_completed else R.string.home_card_todo), subtaskDescription)
    var dragOffset by remember(task.id) { mutableFloatStateOf(0f) }
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    val threshold = with(LocalDensity.current) { 88.dp.toPx() }
    val action = when { dragOffset > 12f -> "complete"; dragOffset < -12f -> "delete"; else -> null }
    val titleColor = taskCardTextColor(task)
    val mutedColor = taskCardMutedColor(task)
    val cardShape = RoundedCornerShape(if (atelierCards) 20.dp else 24.dp)
    Card(
        colors = CardDefaults.cardColors(containerColor = when (action) { "complete" -> Success; "delete" -> Danger; else -> themedTaskContainer(task.cardColor, task.completed) }),
        shape = cardShape,
        border = if (action == null) themedTaskBorder(task.cardColor, task.completed) else null,
        modifier = Modifier.fillMaxWidth().graphicsLayer { translationX = dragOffset }.then(
            if (action != null) Modifier
            else Modifier.themedTaskSurface(task.cardColor, cardShape, task.completed)
        ).semantics {
            customActions = buildList {
                add(CustomAccessibilityAction(toggleActionDescription) { onToggle(); true })
                add(CustomAccessibilityAction(deleteActionDescription) { onDelete(); true })
            }
            contentDescription = taskDescription
            role = Role.Button
        }.pointerInput(task.id, task.completed) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, amount ->
                    val next = dragOffset + amount
                    dragOffset = if (task.completed && next > 0f) 0f else next.coerceIn(-threshold * 1.35f, threshold * 1.35f)
                },
                onDragEnd = { when { dragOffset >= threshold && !task.completed -> onComplete(); dragOffset <= -threshold -> onDelete() }; dragOffset = 0f },
                onDragCancel = { dragOffset = 0f }
            )
        }.clickable(onClick = { expanded = !expanded }).animateContentSize().then(if (action == null) Modifier.atelierFoldedCorner() else Modifier)
    ) {
        if (action != null) {
            Row(Modifier.fillMaxWidth().padding(17.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                if (action == "complete") {
                    Text("✓", color = NightBlue, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                } else {
                    androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_delete), contentDescription = null, tint = if (nordicCards) Color.White else MainText, modifier = Modifier.size(20.dp))
                }
                Text(if (action == "complete") stringResource(R.string.home_components_completata) else stringResource(R.string.home_components_elimina), color = if (action == "complete") NightBlue else if (nordicCards) Color.White else MainText, modifier = Modifier.padding(start = 8.dp), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            }
        } else {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (obsidianTheme) {
                    Box(
                        Modifier.size(42.dp).background(ObsidianColors.background.copy(alpha = .75f), RoundedCornerShape(14.dp))
                            .obsidianSurfaceBorder(RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) { ObsidianCategoryIcon(task.category, task.categoryIcon, 20.dp) }
                } else Text(categoryIcon(task.category, task.categoryIcon), fontSize = 24.sp)
                Column(Modifier.weight(1f)) {
                    Text(task.title, color = if (task.completed) mutedColor else titleColor, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, fontFamily = if (obsidianTheme) ObsidianHeadingFont else null, textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None)
                    val noTimeLabel = stringResource(R.string.home_card_no_time_titlecase)
                    Text(listOfNotNull(formatTimeRange(task), categoryLabel(resources, task.category), subtaskCount(task.subtasks)).joinToString(" • ").ifBlank { noTimeLabel }, color = mutedColor, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
                    if (expanded && task.subtasks.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = mutedColor.copy(alpha = 0.25f))
                        Spacer(Modifier.height(8.dp))
                        task.subtasks.forEach { step ->
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = step.done,
                                    onCheckedChange = { checked -> onToggleSubtask(step.id, checked) },
                                    modifier = Modifier.testTag("home_step_${step.id}"),
                                    colors = CheckboxDefaults.colors(checkedColor = if (atelierCards) titleColor else Gold, uncheckedColor = mutedColor, checkmarkColor = if (atelierCards) taskCardBackground(task.cardColor) else NightBlue)
                                )
                                Text(step.title, color = if (step.done) mutedColor else titleColor, modifier = Modifier.weight(1f), textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None)
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier.size(48.dp)
                        .toggleable(value = task.completed, role = Role.Checkbox, onValueChange = { onToggle() })
                        .semantics { contentDescription = toggleActionDescription },
                    contentAlignment = Alignment.Center
                ) {
                    if (obsidianTheme) {
                        ObsidianCompletionMark(task.completed)
                    } else {
                        val nordic = OrganizerPalette.currentTheme == OrganizerTheme.AURORA_NORDIC
                        val circleShape = RoundedCornerShape(50)
                        Box(Modifier.size(28.dp).then(when {
                            task.completed && OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA -> Modifier.background(goldFoilBrush(), circleShape).border(1.5.dp, Color(0xFF8F6A22), circleShape)
                            atelierCards -> Modifier.background(if (task.completed) atelierCardText(task.cardColor) else Color.Transparent, circleShape).border(2.dp, atelierCardText(task.cardColor), circleShape)
                            OrganizerPalette.sunsetGlow -> Modifier.background(if (task.completed) Color.White else Color.Transparent, circleShape).border(2.dp, Color.White, circleShape)
                            else -> Modifier.background(if (task.completed) Success else CardBlueLight.copy(alpha = .82f), circleShape)
                        }).then(when {
                            nordic && !task.completed -> Modifier.border(2.dp, Color(0xFF08766D), circleShape)
                            OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA && !task.completed -> Modifier.border(0.8.dp, Color(0xFF8F6A22), circleShape)
                            else -> Modifier
                        }), contentAlignment = Alignment.Center) {
                            Text(if (task.completed) "✓" else "", modifier = Modifier.clearAndSetSemantics { }, color = if (atelierCards) taskCardBackground(task.cardColor) else if (OrganizerPalette.sunsetGlow) Color(0xFF2B1620) else NightBlue, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }
        if (expanded && action == null) {
            FlowRow(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
            ) {
                if (onPostpone != null) {
                    TextButton(
                        onClick = onPostpone,
                        modifier = Modifier.testTag("home_task_postpone"),
                        colors = ButtonDefaults.textButtonColors(
                            containerColor = titleColor.copy(alpha = 0.12f),
                            contentColor = titleColor
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_nav_calendar), contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(if (postponeByOneDay) R.string.task_postpone_one_day else R.string.task_postpone_tomorrow))
                    }
                }
                TextButton(onClick = onEdit, modifier = Modifier.testTag("home_step_edit")) {
                    Text(stringResource(R.string.task_cards_modifica), color = if (atelierCards || nordicCards) titleColor else Gold)
                }
            }
        }
    }
}

@Composable
internal fun AccountAvatar(photoUrl: String?, initial: String) {
    var profileImage by remember(photoUrl) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(photoUrl) { profileImage = photoUrl?.let { address -> withContext(Dispatchers.IO) { loadProfileImage(address) } } }
    Card(colors = CardDefaults.cardColors(containerColor = Success.copy(alpha = 0.14f)), shape = RoundedCornerShape(50.dp), modifier = Modifier.size(42.dp).clearAndSetSemantics { }) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            profileImage?.let { image -> Image(image.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
                ?: Text(initial, color = Success, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun loadProfileImage(address: String): Bitmap? {
    val url = runCatching { URL(address) }.getOrNull() ?: return null
    if (url.protocol.lowercase(Locale.ROOT) != "https") return null
    val connection = runCatching { url.openConnection() as? HttpsURLConnection }.getOrNull() ?: return null
    return try {
        connection.connectTimeout = 4_000; connection.readTimeout = 4_000; connection.instanceFollowRedirects = false; connection.requestMethod = "GET"; connection.connect()
        if (connection.responseCode != HttpsURLConnection.HTTP_OK || connection.contentLength > MAX_PROFILE_IMAGE_BYTES) null else {
            val bytes = connection.inputStream.use { input ->
                val output = ByteArrayOutputStream(); val buffer = ByteArray(8 * 1024); var total = 0
                while (true) { val read = input.read(buffer); if (read < 0) break; total += read; if (total > MAX_PROFILE_IMAGE_BYTES) return@use null; output.write(buffer, 0, read) }
                output.toByteArray()
            } ?: return null
            decodeProfileImage(bytes)
        }
    } catch (_: Exception) { null } finally { connection.disconnect() }
}

private fun decodeProfileImage(bytes: ByteArray): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512) sample *= 2
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
}

private const val MAX_PROFILE_IMAGE_BYTES = 2 * 1024 * 1024
