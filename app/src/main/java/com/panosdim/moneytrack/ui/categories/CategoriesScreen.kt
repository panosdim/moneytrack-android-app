package com.panosdim.moneytrack.ui.categories

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Category
import com.panosdim.moneytrack.models.LoginRequest
import com.panosdim.moneytrack.models.LoginResponse
import com.panosdim.moneytrack.models.Response
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.prefs
import com.panosdim.moneytrack.rest.client
import com.panosdim.moneytrack.ui.FetchErrorSnackbar
import com.panosdim.moneytrack.ui.ProvideScreenSnackbar
import com.panosdim.moneytrack.utils.DisposableEffectWithLifecycle
import com.panosdim.moneytrack.utils.categoryDisplayIcon
import com.panosdim.moneytrack.utils.categoryDisplayName
import com.panosdim.moneytrack.utils.isJWTExpired
import com.panosdim.moneytrack.viewmodels.CategoriesViewModel
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesScreen() {
    val strCategoriesRetrieveError = stringResource(R.string.categories_retrieve_error)
    val strRetry = stringResource(R.string.retry)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val categoriesViewModel: CategoriesViewModel = viewModel()
    val listState = rememberLazyListState()
    var expandedFab by remember { mutableStateOf(true) }
    LaunchedEffect(listState) {
        var previousIndex = listState.firstVisibleItemIndex
        var previousOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { [index, offset] ->
                if (index == 0 && offset == 0) expandedFab = true
                else if (index != previousIndex || offset != previousOffset) {
                    expandedFab = index < previousIndex || (index == previousIndex && offset < previousOffset)
                }
                previousIndex = index
                previousOffset = offset
            }
    }
    var category: Category? by remember { mutableStateOf(null) }
    val addCategorySheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val editCategorySheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var showAddCategory by remember { mutableStateOf(false) }
    var isLoadingCategories by remember { mutableStateOf(false) }
    var isJWTExpired by remember { mutableStateOf(false) }
    val isLoading by remember { derivedStateOf { isLoadingCategories || isJWTExpired } }
    var searchText by rememberSaveable { mutableStateOf("") }
    val searchBarState = rememberSearchBarState()
    val searchFieldState = rememberTextFieldState(searchText)
    LaunchedEffect(searchText) {
        if (searchFieldState.text.toString() != searchText) searchFieldState.setTextAndPlaceCursorAtEnd(searchText)
    }
    LaunchedEffect(searchFieldState) {
        snapshotFlow { searchFieldState.text.toString() }.collect { text ->
            if (text != searchText) searchText = text
        }
    }
    var categories by remember { mutableStateOf(emptyList<Category>()) }
    var isRefreshing by remember { mutableStateOf(false) }
    val latestCategories by rememberUpdatedState(categories)
    val latestSearchText by rememberUpdatedState(searchText)

    DisposableEffectWithLifecycle(onResume = {
        if (isJWTExpired()) {
            isJWTExpired = true
            scope.launch {
                kotlin.runCatching {
                    client.post("login") {
                        contentType(ContentType.Application.Json)
                        setBody(LoginRequest())
                    }.body<LoginResponse>()
                }.onSuccess {
                    prefs.token = it.token
                    isJWTExpired = false
                }
            }
        }
    })

    val categoriesResponse = categoriesViewModel.categories.collectAsStateWithLifecycle(initialValue = Response.Loading)
    fun retryFetch() {
        scope.launch {
            try { categoriesViewModel.fetchAllCategories().collect { categories = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { snackbarHostState.showSnackbar(strCategoriesRetrieveError) }
        }
    }
    FetchErrorSnackbar(categoriesResponse.value, snackbarHostState, ::retryFetch)
    if (!isJWTExpired) {
        when (categoriesResponse.value) {
            is Response.Success -> {
                isLoadingCategories = false
                categories = (categoriesResponse.value as Response.Success<List<Category>>).data
            }
            is Response.Error -> {
                isLoadingCategories = false
            }
            is Response.Loading -> isLoadingCategories = true
        }
    }

    fun refresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            try {
                categoriesViewModel.fetchAllCategories().collect { categories = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                isRefreshing = false
                val result = snackbarHostState.showSnackbar(strCategoriesRetrieveError, strRetry)
                if (result == androidx.compose.material3.SnackbarResult.ActionPerformed) refresh()
            } finally {
                isRefreshing = false
            }
        }
    }

    Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAddCategory = true },
                    expanded = expandedFab,
                    icon = { Icon(Icons.Filled.Add, stringResource(R.string.add_category)) },
                    text = { Text(stringResource(R.string.add_category)) }
                )
            }
        ) { contentPadding ->
            if (isLoading) {
                Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else Column(Modifier.fillMaxSize().padding(contentPadding)) {
                val searchShape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
                SearchBar(
                    state = searchBarState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = com.panosdim.moneytrack.paddingExtraLarge)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, searchShape),
                    shape = searchShape,
                    colors = SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    inputField = {
                        SearchBarDefaults.InputField(
                            textFieldState = searchFieldState,
                            searchBarState = searchBarState,
                            placeholder = { Text(stringResource(R.string.category_search)) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchText.isNotEmpty()) {
                                    Icon(Icons.Default.Clear, contentDescription = stringResource(R.string.clear),
                                        modifier = Modifier.clickable { searchText = "" })
                                }
                            },
                            onSearch = {}
                        )
                    }
                )
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = ::refresh,
                    modifier = Modifier.weight(1f)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = paddingLarge, end = paddingLarge, bottom = paddingLarge),
                        state = listState
                    ) {
                        val data = latestCategories.sortedByDescending { it.count }.let { sorted ->
                            if (latestSearchText.isEmpty()) sorted else sorted.filter {
                                categoryDisplayName(it.category).contains(latestSearchText, ignoreCase = true)
                            }
                        }
                        if (data.isNotEmpty()) {
                            items(data, key = { "category-${it.id}" }, contentType = { "category" }) { item ->
                                Column(Modifier.animateItem()) {
                                    ListItem(
                                        leadingContent = { Text(categoryDisplayIcon(item.category), style = MaterialTheme.typography.headlineLarge) },
                                        trailingContent = {
                                            Text(item.count.toString(), style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        },
                                        modifier = Modifier.clickable {
                                            category = item
                                            scope.launch { editCategorySheetState.show() }
                                        }
                                    ) {
                                        Text(categoryDisplayName(item.category), style = MaterialTheme.typography.titleMedium)
                                    }
                                    if (item.id != data.last().id) HorizontalDivider()
                                }
                            }
                        } else {
                            item(key = "empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = paddingLarge),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(paddingLarge)
                                ) {
                                    Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(stringResource(if (latestCategories.isEmpty()) R.string.no_categories_yet else R.string.no_categories_results))
                                }
                            }
                        }
                    }
                }
            }
        }
        ProvideScreenSnackbar(snackbarHostState) {
            if (showAddCategory) {
                AddCategorySheet(
                    categories,
                    bottomSheetState = addCategorySheetState,
                    onDismiss = { showAddCategory = false },
                )
            }
            category?.let { EditCategorySheet(it, categories, bottomSheetState = editCategorySheetState) }
        }
}
