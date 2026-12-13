package com.panosdim.moneytrack.ui.income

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
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Income
import com.panosdim.moneytrack.models.LoginResponse
import com.panosdim.moneytrack.models.Response
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.prefs
import com.panosdim.moneytrack.rest.client
import com.panosdim.moneytrack.ui.FetchErrorSnackbar
import com.panosdim.moneytrack.ui.ProvideScreenSnackbar
import com.panosdim.moneytrack.ui.HeaderBar
import com.panosdim.moneytrack.utils.DisposableEffectWithLifecycle
import com.panosdim.moneytrack.utils.IncomeSortField
import com.panosdim.moneytrack.utils.SortDirection
import com.panosdim.moneytrack.utils.filter
import com.panosdim.moneytrack.utils.formatDate
import com.panosdim.moneytrack.utils.isJWTExpired
import com.panosdim.moneytrack.utils.moneyFormat
import com.panosdim.moneytrack.utils.sort
import com.panosdim.moneytrack.viewmodels.IncomeFilterViewModel
import com.panosdim.moneytrack.viewmodels.IncomeSortViewModel
import com.panosdim.moneytrack.viewmodels.IncomeViewModel
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.contentType
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IncomeScreen() {
    val strIncomeRetrievingError = stringResource(R.string.income_retrieving_error)
    val strRetry = stringResource(R.string.retry)
    val scope = rememberCoroutineScope()
    val incomeSortViewModel: IncomeSortViewModel = viewModel()
    val incomeFilterViewModel: IncomeFilterViewModel = viewModel()
    val incomeViewModel: IncomeViewModel = viewModel()
    val listState = rememberLazyListState()
    val showBackToTop by remember(listState) {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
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
    val incomeSortSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val incomeFilterSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val addIncomeSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val editIncomeSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var showAddIncome by remember { mutableStateOf(false) }

    val incomeSortField = incomeSortViewModel.incomeSortField.collectAsStateWithLifecycle(initialValue = IncomeSortField.DATE)
    val sortDirection = incomeSortViewModel.sortDirection.collectAsStateWithLifecycle(initialValue = SortDirection.DESC)
    val dateFilter = incomeFilterViewModel.filterDate.collectAsStateWithLifecycle(initialValue = null)
    val commentFilter = incomeFilterViewModel.filterComment.collectAsStateWithLifecycle(initialValue = "")
    val isFilterSet by remember { derivedStateOf { dateFilter.value != null } }
    var isLoadingIncome by remember { mutableStateOf(false) }
    var isJWTExpired by remember { mutableStateOf(false) }
    val isLoading by remember { derivedStateOf { isLoadingIncome || isJWTExpired } }
    var incomeList by remember { mutableStateOf(emptyList<Income>()) }
    var income: Income? by remember { mutableStateOf(null) }
    val pendingDeletes = remember { mutableStateListOf<Int>() }
    val snackbarHostState = remember { SnackbarHostState() }
    var isRefreshing by remember { mutableStateOf(false) }

    DisposableEffectWithLifecycle(onResume = {
        if (isJWTExpired()) {
            isJWTExpired = true
            scope.launch {
                kotlin.runCatching {
                    client.post("login") {
                        contentType(io.ktor.http.ContentType.Application.Json)
                        setBody(com.panosdim.moneytrack.models.LoginRequest())
                    }.body<LoginResponse>()
                }.onSuccess {
                    prefs.token = it.token
                    isJWTExpired = false
                }
            }
        }
    })

    val incomeResponse = incomeViewModel.income.collectAsStateWithLifecycle(initialValue = Response.Loading)
    fun retryFetch() {
        scope.launch {
            try { incomeViewModel.fetchAllIncome().collect { incomeList = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { snackbarHostState.showSnackbar(strIncomeRetrievingError) }
        }
    }
    FetchErrorSnackbar(incomeResponse.value, snackbarHostState, ::retryFetch)
    if (!isJWTExpired) {
        when (incomeResponse.value) {
            is Response.Success -> {
                isLoadingIncome = false
                incomeList = (incomeResponse.value as Response.Success<List<Income>>).data
            }
            is Response.Error -> {
                isLoadingIncome = false
            }
            is Response.Loading -> isLoadingIncome = true
        }
    }

    val deleteMessage = stringResource(R.string.income_pending_delete)
    val undoLabel = stringResource(R.string.undo)
    val latestIncome by rememberUpdatedState(incomeList)
    val latestDateFilter by rememberUpdatedState(dateFilter.value)
    val latestCommentFilter by rememberUpdatedState(commentFilter.value)
    fun deleteWithUndo(item: Income) {
        val id = item.id ?: return
        if (id in pendingDeletes) return
        pendingDeletes.add(id)
        scope.launch {
            val result = snackbarHostState.showSnackbar(deleteMessage, undoLabel, duration = SnackbarDuration.Short)
            if (result != SnackbarResult.ActionPerformed && !isJWTExpired()) {
                incomeViewModel.removeIncome(item).collect { response ->
                    if (response is Response.Error) snackbarHostState.showSnackbar(response.errorMessage)
                }
            }
            pendingDeletes.remove(id)
        }
    }

    fun refresh() {
        if (isRefreshing) return
        scope.launch {
            isRefreshing = true
            try {
                incomeViewModel.fetchAllIncome().collect { incomeList = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                isRefreshing = false
                val result = snackbarHostState.showSnackbar(strIncomeRetrievingError, strRetry)
                if (result == SnackbarResult.ActionPerformed) refresh()
            } finally {
                isRefreshing = false
            }
        }
    }

    Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                ExtendedFloatingActionButton(
                    onClick = { showAddIncome = true },
                    expanded = expandedFab,
                    icon = { Icon(Icons.Filled.Add, stringResource(R.string.add_income)) },
                    text = { Text(stringResource(R.string.add_income)) }
                )
            }
        ) { contentPadding ->
            if (isLoading) {
                Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else Column(Modifier.fillMaxSize().padding(contentPadding)) {
                HeaderBar(
                    query = commentFilter.value,
                    onQueryChange = { incomeFilterViewModel.setCommentFilter(it) },
                    onSort = { scope.launch { incomeSortSheetState.show() } },
                    isFilterSet = isFilterSet,
                    showBackToTop = showBackToTop,
                    listState = listState,
                    onFilter = { scope.launch { incomeFilterSheetState.show() } }
                )
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = ::refresh,
                    modifier = Modifier.weight(1f)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = com.panosdim.moneytrack.paddingExtraLarge, end = com.panosdim.moneytrack.paddingExtraLarge, top = paddingLarge, bottom = androidx.compose.ui.unit.Dp(96f)),
                        state = listState
                    ) {
                        val visibleIncome = latestIncome.filterNot { it.id != null && it.id in pendingDeletes }
                        val grouped = incomeSortField.value == IncomeSortField.DATE && !isFilterSet && latestCommentFilter.isEmpty()
                        if (grouped) {
                            val data = sort(visibleIncome, incomeSortField.value, sortDirection.value).groupBy {
                                it.date.formatDate(DateTimeFormatter.ofPattern("MMMM yyyy"), false)
                            }
                            if (data.isEmpty()) {
                                item(key = "empty") { EmptyIncome(hasItems = latestIncome.isNotEmpty()) }
                            } else {
                                data.forEach { [date, group] ->
                                    item(key = "group-$date", contentType = "income-group") {
                                        Box(Modifier.animateItem()) {
                                            IncomeCardAggByDate(date, group, { selected ->
                                                income = selected
                                                scope.launch { editIncomeSheetState.show() }
                                            }, onDelete = ::deleteWithUndo)
                                        }
                                    }
                                }
                            }
                        } else {
                            val data = filter(
                                sort(visibleIncome, incomeSortField.value, sortDirection.value),
                                latestDateFilter, latestCommentFilter
                            )
                            if (data.isEmpty()) {
                                item(key = "empty") { EmptyIncome(hasItems = latestIncome.isNotEmpty()) }
                            } else {
                                items(data, key = { "income-${it.id}" }, contentType = { "income" }) { item ->
                                    Column(Modifier.animateItem()) {
                                        IncomeSwipeItem(item,
                                            onEdit = { income = it; scope.launch { editIncomeSheetState.show() } },
                                            onDelete = ::deleteWithUndo)
                                        if (item.id != data.last().id) HorizontalDivider()
                                    }
                                }
                                item(key = "total") {
                                    Text(
                                        modifier = Modifier.fillMaxWidth().padding(top = paddingLarge),
                                        textAlign = TextAlign.Center,
                                        style = MaterialTheme.typography.headlineMedium,
                                        text = stringResource(R.string.total, moneyFormat(data.fold(0f) { acc, entry -> acc + entry.amount }))
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        IncomeSortSheet(bottomSheetState = incomeSortSheetState)
        ProvideScreenSnackbar(snackbarHostState) {
            if (showAddIncome) {
                AddIncomeSheet(
                    bottomSheetState = addIncomeSheetState,
                    onDismiss = { showAddIncome = false },
                )
            }
            IncomeFilterSheet(bottomSheetState = incomeFilterSheetState)
            income?.let { EditIncomeSheet(it, bottomSheetState = editIncomeSheetState) }
        }
}

@Composable
private fun EmptyIncome(hasItems: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = paddingLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(paddingLarge)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(if (hasItems) R.string.no_income_results else R.string.no_income_yet))
    }
}

@Composable
private fun IncomeSwipeItem(item: Income, onEdit: (Income) -> Unit, onDelete: (Income) -> Unit) {
    val dismissState = rememberSwipeToDismissBoxState()
    var handlingDismiss by remember(item.id) { mutableStateOf(false) }
    LaunchedEffect(dismissState, item.id) {
        snapshotFlow { dismissState.settledValue }.collect { value ->
            if (value != SwipeToDismissBoxValue.Settled) {
                try {
                    dismissState.snapTo(SwipeToDismissBoxValue.Settled)
                } finally {
                    handlingDismiss = false
                }
            }
        }
    }
    SwipeToDismissBox(
        state = dismissState,
        onDismiss = { direction ->
            if (!handlingDismiss) {
                when (direction) {
                    SwipeToDismissBoxValue.StartToEnd -> {
                        handlingDismiss = true
                        onEdit(item)
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        handlingDismiss = true
                        onDelete(item)
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
        backgroundContent = {
            Box(Modifier.fillMaxSize().padding(horizontal = paddingLarge), contentAlignment =
                if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart) {
                Icon(
                    if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) Icons.Default.Delete else Icons.Default.Edit,
                    contentDescription = stringResource(if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) R.string.delete else R.string.edit_income)
                )
            }
        }
    ) { IncomeListItem(item, onEdit) }
}
