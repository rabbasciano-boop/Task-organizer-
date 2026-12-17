package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Image

@Composable
internal fun ActivityProgress(progress: Float, modifier: Modifier = Modifier, color: Color = Gold) {
    Box(modifier.background(color.copy(alpha = .2f), RoundedCornerShape(50))) {
        if (progress > 0) Box(Modifier.fillMaxHeight().fillMaxWidth(progress.coerceIn(0f, 1f)).background(color, RoundedCornerShape(50)))
    }
}
@Composable
internal fun ActivitySummary(total: Int, done: Int, status: ActivityStatus, onStatus: (ActivityStatus) -> Unit) {
    val progress = if (total == 0) 0f else done.toFloat() / total
    val background = if (nordicCards) Color(0xFFDDF4ED) else CardBlue
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = background)) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                listOf(ActivityStatus.ALL to total, ActivityStatus.DONE to done, ActivityStatus.TODO to total - done).forEach { (item, count) ->
                    Column(Modifier.weight(1f).padding(end = 4.dp)
                        .background(if (item == status) Gold.copy(alpha = .14f) else Color.Transparent, RoundedCornerShape(14.dp))
                        .then(Modifier.padding(6.dp)), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", color = MainText, fontWeight = FontWeight.Bold, fontSize = 21.sp)
                        TextButton(onClick = { onStatus(item) }, contentPadding = PaddingValues(0.dp)) {
                            Text(stringResource(item.title), color = MainText, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
                if (androidx.compose.ui.platform.LocalDensity.current.fontScale < 1.3f) Image(painterResource(R.drawable.act_clipboard), null, Modifier.width(62.dp).aspectRatio(96f / 87f))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                ActivityProgress(progress, Modifier.weight(1f).height(7.dp))
                Spacer(Modifier.width(10.dp))
                Text("${(progress * 100).toInt()}%", color = MainText, fontWeight = FontWeight.Bold)
            }
        }
    }
}

