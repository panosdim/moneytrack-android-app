package com.panosdim.moneytrack.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Card
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Category
import com.panosdim.moneytrack.models.Expense
import com.panosdim.moneytrack.models.Income
import com.panosdim.moneytrack.models.LoginRequest
import com.panosdim.moneytrack.models.LoginResponse
import com.panosdim.moneytrack.models.Response
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.paddingSmall
import com.panosdim.moneytrack.prefs
import com.panosdim.moneytrack.rest.client
import com.panosdim.moneytrack.ui.theme.moneyColors
import com.panosdim.moneytrack.utils.DisposableEffectWithLifecycle
import com.panosdim.moneytrack.utils.categoryDisplayIcon
import com.panosdim.moneytrack.utils.categoryDisplayName
import com.panosdim.moneytrack.utils.isJWTExpired
import com.panosdim.moneytrack.utils.moneyFormat
import com.panosdim.moneytrack.viewmodels.CategoriesViewModel
import com.panosdim.moneytrack.viewmodels.ExpensesViewModel
import com.panosdim.moneytrack.viewmodels.IncomeViewModel
import io.ktor.client.call.body
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import androidx.compose.ui.platform.LocalLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen() {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    val expensesOnCategorySheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    val today = LocalDate.now()
    var selectedDate by remember { mutableStateOf(today.withDayOfMonth(1)) }
    val startOfMonth = selectedDate
    val endOfMonth = selectedDate.withDayOfMonth(selectedDate.lengthOfMonth())
    val startOfYear = selectedDate.withDayOfYear(1)
    val endOfYear = selectedDate.withDayOfYear(selectedDate.lengthOfYear())

    var totalMonthIncome by remember { mutableStateOf(BigDecimal.ZERO) }
    var totalMonthExpenses by remember { mutableStateOf(BigDecimal.ZERO) }
    var totalMonthSavings by remember { mutableStateOf(BigDecimal(0)) }
    var totalYearSavings by remember { mutableStateOf(BigDecimal(0)) }

    var totalSavings by remember { mutableStateOf(BigDecimal(0)) }

    var expensesOnCategory: List<Expense> by remember {
        mutableStateOf(emptyList())
    }
    var selectedCategory by remember { mutableStateOf<Category?>(null) }

    val expensesViewModel: ExpensesViewModel = viewModel()
    val categoriesViewModel: CategoriesViewModel = viewModel()
    val incomeViewModel: IncomeViewModel = viewModel()

    var isLoadingExpenses by remember {
        mutableStateOf(false)
    }

    var isLoadingIncome by remember {
        mutableStateOf(false)
    }

    var isLoadingCategories by remember {
        mutableStateOf(false)
    }

    var isJWTExpired by remember {
        mutableStateOf(false)
    }

    val isLoading by remember {
        derivedStateOf { isLoadingExpenses || isLoadingCategories || isLoadingIncome || isJWTExpired }
    }

    var income by remember { mutableStateOf(emptyList<Income>()) }
    var expenses by remember { mutableStateOf(emptyList<Expense>()) }
    var categories by remember { mutableStateOf(emptyList<Category>()) }

    DisposableEffectWithLifecycle(
        onResume = {
            if (isJWTExpired()) {
                isJWTExpired = true
                scope.launch {
                    runCatching {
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
        }
    )

    fun calculateSavings() {
        totalMonthIncome = income.filter {
            val date = LocalDate.parse(it.date)
            (date.isAfter(startOfMonth) || date.isEqual(startOfMonth)) &&
                    (date.isBefore(endOfMonth) || date.isEqual(endOfMonth))
        }.sumOf { it.amount.toBigDecimal() }

        totalMonthExpenses = expenses.filter {
            val date = LocalDate.parse(it.date)
            (date.isAfter(startOfMonth) || date.isEqual(startOfMonth)) &&
                    (date.isBefore(endOfMonth) || date.isEqual(endOfMonth))
        }.sumOf { it.amount.toBigDecimal() }

        totalMonthSavings = totalMonthIncome - totalMonthExpenses

        val totalYearIncome = income.filter {
            val date = LocalDate.parse(it.date)
            (date.isAfter(startOfYear) || date.isEqual(startOfYear)) &&
                    (date.isBefore(endOfYear) || date.isEqual(endOfYear))
        }.sumOf { it.amount.toBigDecimal() }

        val totalYearExpenses = expenses.filter {
            val date = LocalDate.parse(it.date)
            (date.isAfter(startOfYear) || date.isEqual(startOfYear)) &&
                    (date.isBefore(endOfYear) || date.isEqual(endOfYear))
        }.sumOf { it.amount.toBigDecimal() }

        totalYearSavings = totalYearIncome - totalYearExpenses

        val totalIncome = income.sumOf { it.amount.toBigDecimal() }
        val totalExpenses = expenses.sumOf { it.amount.toBigDecimal() }
        totalSavings = totalIncome - totalExpenses
    }

    val expensesResponse = expensesViewModel.expenses.collectAsStateWithLifecycle(initialValue = Response.Loading)
    val incomeResponse = incomeViewModel.income.collectAsStateWithLifecycle(initialValue = Response.Loading)
    val categoriesResponse = categoriesViewModel.categories.collectAsStateWithLifecycle(initialValue = Response.Loading)

    val expensesError = stringResource(R.string.expenses_retrieving_error)
    val incomeError = stringResource(R.string.income_retrieving_error)
    val categoriesError = stringResource(R.string.categories_retrieve_error)
    fun retryExpenses() { scope.launch { try { expensesViewModel.fetchAllExpenses().collect { expenses = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { snackbarHostState.showSnackbar(expensesError) } } }
    fun retryIncome() { scope.launch { try { incomeViewModel.fetchAllIncome().collect { income = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { snackbarHostState.showSnackbar(incomeError) } } }
    fun retryCategories() { scope.launch { try { categoriesViewModel.fetchAllCategories().collect { categories = it } } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (_: Exception) { snackbarHostState.showSnackbar(categoriesError) } } }

    FetchErrorSnackbar(expensesResponse.value, snackbarHostState, ::retryExpenses)
    FetchErrorSnackbar(incomeResponse.value, snackbarHostState, ::retryIncome)
    FetchErrorSnackbar(categoriesResponse.value, snackbarHostState, ::retryCategories)

    if (!isJWTExpired) {

        when (expensesResponse.value) {
            is Response.Success -> {
                isLoadingExpenses = false

                expenses =
                    (expensesResponse.value as Response.Success<List<Expense>>).data
            }

            is Response.Error -> isLoadingExpenses = false

            is Response.Loading -> {
                isLoadingExpenses = true
            }
        }

        when (incomeResponse.value) {
            is Response.Success -> {
                isLoadingIncome = false

                income =
                    (incomeResponse.value as Response.Success<List<Income>>).data
            }

            is Response.Error -> isLoadingIncome = false

            is Response.Loading -> {
                isLoadingIncome = true
            }
        }

        when (categoriesResponse.value) {
            is Response.Success -> {
                isLoadingCategories = false

                categories =
                    (categoriesResponse.value as Response.Success<List<Category>>).data
            }

            is Response.Error -> isLoadingCategories = false

            is Response.Loading -> {
                isLoadingCategories = true
            }
        }

        calculateSavings()
    }

    val monthLabel = selectedDate.format(DateTimeFormatter.ofPattern("LLLL yyyy", LocalLocale.current.platformLocale))
    var showMonthYearPicker by remember { mutableStateOf(false) }
    var pickerDate by remember { mutableStateOf(selectedDate) }
    var monthMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    val availableYears = (expenses.mapNotNull { it.date.take(4).toIntOrNull() } +
            income.mapNotNull { it.date.take(4).toIntOrNull() } +
            selectedDate.year + today.year).distinct().sortedDescending()

    if (showMonthYearPicker) {
        AlertDialog(
            onDismissRequest = { showMonthYearPicker = false },
            title = { Text(stringResource(R.string.select_month_year)) },
            text = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(paddingSmall),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ExposedDropdownMenuBox(
                        expanded = monthMenuExpanded,
                        onExpandedChange = { monthMenuExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedButton(
                            onClick = { monthMenuExpanded = true },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        ) {
                            Text(pickerDate.format(DateTimeFormatter.ofPattern("LLLL", LocalLocale.current.platformLocale)))
                        }
                        ExposedDropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false }
                        ) {
                            java.time.Month.entries.forEach { month ->
                                DropdownMenuItem(
                                    text = { Text(month.getDisplayName(java.time.format.TextStyle.FULL_STANDALONE, LocalLocale.current.platformLocale)) },
                                    onClick = {
                                        pickerDate = pickerDate.withMonth(month.value)
                                        monthMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                    ExposedDropdownMenuBox(
                        expanded = yearMenuExpanded,
                        onExpandedChange = { yearMenuExpanded = it },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedButton(
                            onClick = { yearMenuExpanded = true },
                            modifier = Modifier.menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        ) {
                            Text(pickerDate.year.toString())
                        }
                        ExposedDropdownMenu(
                            expanded = yearMenuExpanded,
                            onDismissRequest = { yearMenuExpanded = false }
                        ) {
                            availableYears.forEach { year ->
                                DropdownMenuItem(
                                    text = { Text(year.toString()) },
                                    onClick = {
                                        pickerDate = pickerDate.withYear(year)
                                        yearMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedDate = pickerDate
                    showMonthYearPicker = false
                }) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showMonthYearPicker = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { contentPadding ->
        if (isLoading) {
            DashboardSkeleton(Modifier.fillMaxSize().padding(contentPadding))
        } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(paddingLarge)
                .wrapContentSize(Alignment.TopCenter)
        ) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = paddingLarge),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
                colors = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(paddingLarge)
                ) {
                    Text(
                        text = stringResource(R.string.total_savings),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = moneyFormat(totalSavings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1,
                        color = when {
                            totalSavings.signum() > 0 -> moneyColors.income
                            totalSavings.signum() < 0 -> moneyColors.expense
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { selectedDate = selectedDate.minusMonths(1) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.previous_month)
                    )
                }
                TextButton(onClick = {
                    pickerDate = selectedDate
                    showMonthYearPicker = true
                }) {
                    Text(text = monthLabel, style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = { selectedDate = selectedDate.plusMonths(1) }) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = stringResource(R.string.next_month)
                    )
                }
            }


            val categoryById = categories.associateBy { it.id }
            val monthExpensesPerCategories = expenses.filter {
                val date = LocalDate.parse(it.date)
                !date.isBefore(startOfMonth) && !date.isAfter(endOfMonth)
            }.groupBy { it.category }
                .mapNotNull { [categoryId, categoryExpenses] ->
                    categoryById[categoryId]?.let { category ->
                        category to categoryExpenses.sumOf { it.amount.toBigDecimal() }.toFloat()
                    }
                }
                .sortedByDescending { it.second }

            val monthExpenseTotal = monthExpensesPerCategories.sumOf { it.second.toDouble() }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = paddingLarge, bottom = paddingSmall, start = paddingLarge, end = paddingLarge),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.categories),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    HeaderSavings(stringResource(R.string.month_savings), totalMonthSavings)
                    HeaderSavings(stringResource(R.string.year_savings), totalYearSavings)
                }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                state = listState
            ) {
                items(monthExpensesPerCategories.size) { index ->
                    val entry = monthExpensesPerCategories[index]
                    val category = entry.first
                    val amount = entry.second
                    ListItem(
                        leadingContent = {
                            Text(
                                categoryDisplayIcon(category.category),
                                style = MaterialTheme.typography.headlineLarge
                            )
                        },
                        trailingContent = {
                            Text(
                                text = moneyFormat(amount),
                                style = MaterialTheme.typography.headlineSmall,
                                color = moneyColors.expense
                            )
                        },
                        modifier = Modifier.clickable {
                            selectedCategory = category
                            expensesOnCategory = expenses.filter {
                                val date = LocalDate.parse(it.date)
                                it.category == category.id &&
                                        !date.isBefore(startOfMonth) && !date.isAfter(endOfMonth)
                            }.sortedByDescending { it.amount }
                            scope.launch { expensesOnCategorySheetState.show() }
                        }
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(paddingSmall)) {
                            Text(
                                categoryDisplayName(category.category),
                                color = moneyColors.category
                            )
                            LinearProgressIndicator(
                                progress = { if (monthExpenseTotal > 0.0) (amount / monthExpenseTotal).toFloat().coerceIn(0f, 1f) else 0f },
                                modifier = Modifier.fillMaxWidth(),
                                color = moneyColors.expense
                            )
                        }
                    }
                    if (index < monthExpensesPerCategories.size - 1) {
                        HorizontalDivider()
                    }
                }
            }
        }

        ExpensesOnCategorySheet(
            bottomSheetState = expensesOnCategorySheetState,
            selectedCategory?.category ?: "",
            expensesOnCategory
        )
        }
    }
}

@Composable
private fun DashboardSkeleton(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "dashboard loading")
    val opacity by transition.animateFloat(
        initialValue = 0.4f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "placeholder opacity"
    )
    val placeholderColor = MaterialTheme.colorScheme.onSurfaceVariant
    val placeholder = placeholderColor.copy(alpha = opacity)
    Column(modifier.padding(paddingLarge), verticalArrangement = Arrangement.spacedBy(paddingLarge)) {
        // Total savings: one-line card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(Modifier.width(120.dp).height(20.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                Box(Modifier.width(100.dp).height(24.dp).clip(MaterialTheme.shapes.small).background(placeholder))
            }
        }
        // Month selector
        Box(
            Modifier.fillMaxWidth().height(48.dp).clip(MaterialTheme.shapes.medium).background(placeholder)
        )
        // Categories header with month & year savings
        Row(
            Modifier.fillMaxWidth().padding(horizontal = paddingLarge),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.width(120.dp).height(28.dp).clip(MaterialTheme.shapes.small).background(placeholder))
            Box(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                repeat(2) {
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(paddingSmall)) {
                        Box(Modifier.width(56.dp).height(10.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                        Box(Modifier.width(72.dp).height(16.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                    }
                }
            }
        }
        // Category rows
        repeat(4) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = paddingSmall),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(Modifier.width(36.dp).height(36.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(paddingLarge)) {
                    Box(Modifier.fillMaxWidth(0.5f).height(16.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                    Box(Modifier.fillMaxWidth().height(4.dp).clip(MaterialTheme.shapes.small).background(placeholder))
                }
                Box(Modifier.width(72.dp).height(20.dp).clip(MaterialTheme.shapes.small).background(placeholder))
            }
        }
    }
}

@Composable
private fun HeaderSavings(label: String, amount: BigDecimal) {
    Column(horizontalAlignment = Alignment.End) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = moneyFormat(amount),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            maxLines = 1,
            color = when {
                amount.signum() > 0 -> moneyColors.income
                amount.signum() < 0 -> moneyColors.expense
                else -> MaterialTheme.colorScheme.onSurface
            }
        )
    }
}
