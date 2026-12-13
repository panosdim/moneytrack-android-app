package com.panosdim.moneytrack.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.FilterAltOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.paddingExtraLarge
import kotlinx.coroutines.launch

@Composable
fun HeaderBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSort: () -> Unit,
    isFilterSet: Boolean,
    showBackToTop: Boolean,
    listState: LazyListState,
    onFilter: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val searchBarState = rememberSearchBarState()
    val textFieldState = rememberTextFieldState(query)
    val currentQuery by rememberUpdatedState(query)
    val currentOnQueryChange by rememberUpdatedState(onQueryChange)
    // The filter is owned by the caller; synchronize both directions without echoing edits.
    LaunchedEffect(query) {
        if (textFieldState.text.toString() != query) textFieldState.setTextAndPlaceCursorAtEnd(query)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { text ->
            if (text != currentQuery) currentOnQueryChange(text)
        }
    }

    val shape = RoundedCornerShape(16.dp)
    SearchBar(
        state = searchBarState,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = paddingExtraLarge)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        shape = shape,
        colors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = textFieldState,
                searchBarState = searchBarState,
                placeholder = {
                    Text(
                        text = stringResource(id = R.string.comment_search),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    if (query.isNotEmpty()) {
                        Icon(
                            Icons.Default.Clear,
                            contentDescription = stringResource(R.string.clear),
                            modifier = Modifier.clickable {
                                onQueryChange("")
                            })
                    } else {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null
                        )
                    }
                },
                trailingIcon = {
                    Row {
                        if (showBackToTop) {
                            IconButton(onClick = { scope.launch { listState.animateScrollToItem(0) } }) {
                                Icon(
                                    Icons.Default.ArrowUpward,
                                    contentDescription = stringResource(R.string.back_to_top)
                                )
                            }
                        }
                        IconButton(onClick = { onSort() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = stringResource(R.string.sort)
                            )
                        }
                        IconButton(
                            onClick = { onFilter() },
                        ) {
                            Icon(
                                imageVector = if (isFilterSet) {
                                    Icons.Default.FilterAlt
                                } else {
                                    Icons.Default.FilterAltOff
                                },
                                contentDescription = stringResource(R.string.filter)
                            )
                        }
                    }
                },
                onSearch = {}
            )
        }
    )
}