package com.panosdim.moneytrack.ui.expenses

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
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.panosdim.moneytrack.models.Category
import com.panosdim.moneytrack.models.Expense
import com.panosdim.moneytrack.models.LoginResponse
import com.panosdim.moneytrack.models.Response
import com.panosdim.moneytrack.paddingExtraLarge
import com.panosdim.moneytrack.paddingLarge
import androidx.compose.ui.unit.dp
import com.panosdim.moneytrack.prefs
import com.panosdim.moneytrack.rest.client
import com.panosdim.moneytrack.ui.FetchErrorSnackbar
import com.panosdim.moneytrack.ui.ProvideScreenSnackbar
import com.panosdim.moneytrack.ui.HeaderBar
import com.panosdim.moneytrack.utils.DisposableEffectWithLifecycle
import com.panosdim.moneytrack.utils.ExpenseSortField
import com.panosdim.moneytrack.utils.SortDirection
import com.panosdim.moneytrack.utils.filter
import com.panosdim.moneytrack.utils.isJWTExpired
import com.panosdim.moneytrack.utils.moneyFormat
import com.panosdim.moneytrack.utils.sort
import com.panosdim.moneytrack.viewmodels.CategoriesViewModel
import com.panosdim.moneytrack.viewmodels.ExpensesFilterViewModel
import com.panosdim.moneytrack.viewmodels.ExpensesSortViewModel
import com.panosdim.moneytrack.viewmodels.ExpensesViewModel
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.contentType
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesScreen() {
    val scope = rememberCoroutineScope()
    val expensesSortViewModel: ExpensesSortViewModel = viewModel()
    val expensesFilterViewModel: ExpensesFilterViewModel = viewModel()
    val expensesViewModel: ExpensesViewModel = viewModel()
    val categoriesViewModel: CategoriesViewModel = viewModel()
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
    val expensesSortSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val expensesFilterSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val addExpenseSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val editExpenseSheetState = rememberBottomSheetState(initialValue = SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    var showAddExpense by remember { mutableStateOf(false) }

    val expenseSortField = expensesSortViewModel.expenseSortField.collectAsStateWithLifecycle(initialValue = ExpenseSortField.DATE)
    val sortDirection = expensesSortViewModel.sortDirection.collectAsStateWithLifecycle(initialValue = SortDirection.DESC)
    val dateFilter = expensesFilterViewModel.filterDate.collectAsStateWithLifecycle(initialValue = null)
    val categoryFilter = expensesFilterViewModel.filterCategory.collectAsStateWithLifecycle(initialValue = null)
    val commentFilter = expensesFilterViewModel.filterComment.collectAsStateWithLifecycle(initialValue = "")
    val isFilterSet by remember { derivedStateOf { dateFilter.value != null || categoryFilter.value != null } }

    var isLoadingExpenses by remember { mutableStateOf(false) }
    var isLoadingCategories by remember { mutableStateOf(false) }
    var isJWTExpired by remember { mutableStateOf(false) }
    val isLoading by remember { derivedStateOf { isLoadingExpenses || isLoadingCategories || isJWTExpired } }
    var expenses by remember { mutableStateOf(emptyList<Expense>()) }
    var categories by remember { mutableStateOf(emptyList<Category>()) }
    var expense: Expense? by remember { mutableStateOf(null) }
    val pendingDeletes = remember { mutableStateListOf<Int>() }
    val snackbarHostState = remember { SnackbarHostState() }
    val strExpensesRetrievingError = stringResource(R.string.expenses_retrieving_error)
    val strCategoriesRetrieveError = stringResource(R.string.categories_retrieve_error)
    val strRetry = stringResource(R.string.retry)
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

    val expensesResponse = expensesViewModel.expenses.collectAsStateWithLifecycle(initialValue = Response.Loading)
    val categoriesResponse = categoriesViewModel.categories.collectAsStateWithLifecycle(initialValue = Response.Loading)
    fun refreshExpenses() {
        scope.launch {
            try { expensesViewModel.fetchAllExpenses().collect { expenses = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { snackbarHostState.showSnackbar(strExpensesRetrievingError) }
        }
    }
    fun refreshCategories() {
        scope.launch {
            try { categoriesViewModel.fetchAllCategories().collect { categories = it } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { snackbarHostState.showSnackbar(strCategoriesRetrieveError) }
        }
    }
    FetchErrorSnackbar(expensesResponse.value, snackbarHostState, ::refreshExpenses)
    FetchErrorSnackbar(categoriesResponse.value, snackbarHostState, ::refreshCategories)
    if (!isJWTExpired) {
        when (expensesResponse.value) {
            is Response.Success -> {
                isLoadingExpenses = false
                expenses = (expensesResponse.value as Response.Success<List<Expense>>).data
            }
            is Response.Error -> {
                isLoadingExpenses = false
            }
            is Response.Loading -> isLoadingExpenses = true
        }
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

    val deleteMessage = stringResource(R.string.expense_pending_delete)
    val undoLabel = stringResource(R.string.undo)
    val latestExpenses by rememberUpdatedState(expenses)
    val latestCategories by rememberUpdatedState(categories)
    val latestDateFilter by rememberUpdatedState(dateFilter.value)
    val latestCategoryFilter by rememberUpdatedState(categoryFilter.value)
    val latestCommentFilter by rememberUpdatedState(commentFilter.value)
    fun deleteWithUndo(item: Expense) {
        val id = item.id ?: return
        if (id in pendingDeletes) return
        pendingDeletes.add(id)
        scope.launch {
            val result = snackbarHostState.showSnackbar(deleteMessage, undoLabel, duration = SnackbarDuration.Short)
            if (result != SnackbarResult.ActionPerformed && !isJWTExpired()) {
                expensesViewModel.removeExpense(item).collect { response ->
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
                expensesViewModel.fetchAllExpenses().collect { expenses = it }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                isRefreshing = false
                val result = snackbarHostState.showSnackbar(
                    strExpensesRetrievingError, strRetry)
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
                    onClick = { showAddExpense = true },
                    expanded = expandedFab,
                    icon = { Icon(Icons.Filled.Add, stringResource(R.string.add_expense)) },
                    text = { Text(stringResource(R.string.add_expense)) }
                )
            }
        ) { contentPadding ->
            if (isLoading) {
                Box(Modifier.fillMaxSize().padding(contentPadding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            } else Column(Modifier.fillMaxSize().padding(contentPadding)) {
                HeaderBar(
                    query = commentFilter.value,
                    onQueryChange = { expensesFilterViewModel.setCommentFilter(it) },
                    onSort = { scope.launch { expensesSortSheetState.show() } },
                    isFilterSet = isFilterSet,
                    showBackToTop = showBackToTop,
                    listState = listState,
                    onFilter = { scope.launch { expensesFilterSheetState.show() } }
                )
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = ::refresh,
                    modifier = Modifier.weight(1f)
                ) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(start = paddingExtraLarge, end = paddingExtraLarge, top = paddingLarge, bottom = 96.dp),
                        state = listState
                    ) {
                        val visibleExpenses = latestExpenses.filterNot { it.id != null && it.id in pendingDeletes }
                        val grouped = expenseSortField.value == ExpenseSortField.DATE && !isFilterSet && latestCommentFilter.isEmpty()
                        if (grouped) {
                            val data = sort(visibleExpenses, latestCategories, expenseSortField.value, sortDirection.value).groupBy { it.date }
                            if (data.isEmpty()) {
                                item(key = "empty") { EmptyExpenses(hasItems = latestExpenses.isNotEmpty()) }
                            } else {
                                data.forEach { [date, group] ->
                                    item(key = "group-$date", contentType = "expense-group") {
                                        Box(Modifier.animateItem()) {
                                            ExpenseCardAggByDate(date, group, latestCategories, { selected ->
                                                expense = selected
                                                scope.launch { editExpenseSheetState.show() }
                                            }, onDelete = ::deleteWithUndo)
                                        }
                                    }
                                }
                            }
                        } else {
                            val data = filter(
                                sort(visibleExpenses, latestCategories, expenseSortField.value, sortDirection.value),
                                latestDateFilter, latestCategoryFilter, latestCommentFilter
                            )
                            if (data.isEmpty()) {
                                item(key = "empty") { EmptyExpenses(hasItems = latestExpenses.isNotEmpty()) }
                            } else {
                                items(data, key = { "expense-${it.id}" }, contentType = { "expense" }) { item ->
                                    Column(Modifier.animateItem()) {
                                        ExpenseSwipeItem(item, latestCategories,
                                            onEdit = { expense = it; scope.launch { editExpenseSheetState.show() } },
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
        ExpensesSortSheet(bottomSheetState = expensesSortSheetState)
        ProvideScreenSnackbar(snackbarHostState) {
            if (showAddExpense) {
                AddExpenseSheet(
                    categories,
                    bottomSheetState = addExpenseSheetState,
                    onDismiss = { showAddExpense = false },
                )
            }
            ExpensesFilterSheet(bottomSheetState = expensesFilterSheetState, categories = categories)
            expense?.let { EditExpenseSheet(it, categories, bottomSheetState = editExpenseSheetState) }
        }
}

@Composable
private fun EmptyExpenses(hasItems: Boolean) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = paddingLarge),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(paddingLarge)
    ) {
        Icon(Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(stringResource(if (hasItems) R.string.no_expenses_results else R.string.no_expenses_yet))
    }
}

@Composable
private fun ExpenseSwipeItem(
    item: Expense,
    categories: List<Category>,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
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
                    contentDescription = stringResource(if (dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart) R.string.delete else R.string.edit_expense)
                )
            }
        }
    ) {
        ExpenseRow(
            expense = item,
            categoryName = com.panosdim.moneytrack.utils.getCategoryName(item.category, categories),
            onClick = onEdit,
            showDate = true
        )
    }
}
