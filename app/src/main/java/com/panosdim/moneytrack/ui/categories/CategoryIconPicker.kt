package com.panosdim.moneytrack.ui.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.emoji2.emojipicker.EmojiPickerView
import com.panosdim.moneytrack.R

@Composable
fun CategoryIconPicker(icon: String, onIconSelected: (String) -> Unit) {
    var showPicker by remember { mutableStateOf(false) }
    val buttonDescription = stringResource(R.string.choose_category_icon)
    OutlinedButton(
        onClick = { showPicker = true },
        modifier = Modifier.size(56.dp).semantics { contentDescription = buttonDescription },
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
    ) {
        Text(
            text = icon.ifBlank { "+" },
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1
        )
    }
    if (showPicker) {
        val context = LocalContext.current
        var query by remember { mutableStateOf("") }
        var catalog by remember { mutableStateOf<List<NamedEmoji>>(emptyList()) }
        LaunchedEffect(context) { catalog = loadEmojiCatalog(context) }
        val results = remember(catalog, query) { searchEmoji(catalog, query) }
        AlertDialog(
            onDismissRequest = { showPicker = false },
            title = { Text(stringResource(R.string.choose_category_icon)) },
            text = {
                Column {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(stringResource(R.string.search_emoji)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (query.isBlank()) {
                        AndroidView(
                            factory = { pickerContext -> EmojiPickerView(pickerContext) },
                            update = { view ->
                                view.setOnEmojiPickedListener { selection ->
                                    onIconSelected(selection.emoji)
                                    showPicker = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth().height(340.dp)
                        )
                    } else if (results.isEmpty()) {
                        Text(stringResource(R.string.no_emoji_results), modifier = Modifier.padding(16.dp))
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(44.dp),
                            modifier = Modifier.fillMaxWidth().height(340.dp)
                        ) {
                            items(results, key = { it.emoji }) { result ->
                                Text(
                                    text = result.emoji,
                                    modifier = Modifier.clickable {
                                        onIconSelected(result.emoji)
                                        showPicker = false
                                    }.padding(6.dp),
                                    fontSize = 30.sp,
                                    lineHeight = 36.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPicker = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
