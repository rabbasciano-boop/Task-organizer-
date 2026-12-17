package com.example.taskorganizer

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

@Composable
internal fun ActivitySearchField(query: String, onQueryChange: (String) -> Unit) {
    OutlinedTextField(
        value = query,
        onValueChange = { onQueryChange(it.take(100)) },
        modifier = Modifier.fillMaxWidth(),
        leadingIcon = { Icon(painterResource(R.drawable.act_search), null, Modifier.size(19.dp), tint = SoftText) },
        placeholder = { Text(stringResource(R.string.activity_search_label), color = SoftText) },
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = if (atelierCards) compactEditorFieldColors().copy(focusedContainerColor = Color(0xFFF9FBFF), unfocusedContainerColor = Color(0xFFF9FBFF)) else compactEditorFieldColors(),
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(painterResource(R.drawable.ic_search_clear), contentDescription = stringResource(R.string.activity_search_clear), tint = MainText)
                }
            }
        }
    )
}
