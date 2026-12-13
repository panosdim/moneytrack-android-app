package com.panosdim.moneytrack.ui.expenses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Category
import com.panosdim.moneytrack.models.Expense
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.utils.getCategoryName
import com.panosdim.moneytrack.utils.moneyFormat

@Composable
fun ExpenseCardAggByDate(
    date: String,
    expensesList: List<Expense>,
    categories: List<Category>,
    selectedExpense: (expense: Expense) -> Unit,
    onDelete: (Expense) -> Unit = {},
    showDate: Boolean = true
) {
    val total = expensesList.fold(0f) { acc, e -> acc + e.amount }
    Card(
        modifier = Modifier
            .padding(vertical = paddingLarge)
            .fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (showDate) date.formatGroupDate() else stringResource(R.string.total, ""),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = moneyFormat(total),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            expensesList.forEachIndexed { index, expense ->
                GroupedExpenseSwipeItem(
                    expense,
                    getCategoryName(expense.category, categories),
                    selectedExpense,
                    onDelete
                )
                if (index < expensesList.size - 1) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupedExpenseSwipeItem(
    expense: Expense,
    categoryName: String,
    selectedExpense: (Expense) -> Unit,
    onDelete: (Expense) -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()
    var handlingDismiss by remember(expense.id) { mutableStateOf(false) }
    LaunchedEffect(dismissState, expense.id) {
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
                        selectedExpense(expense)
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        handlingDismiss = true
                        onDelete(expense)
                    }
                    SwipeToDismissBoxValue.Settled -> Unit
                }
            }
        },
        backgroundContent = {
            val isDelete = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            Box(
                Modifier.fillMaxSize().padding(horizontal = paddingLarge),
                contentAlignment = if (isDelete) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Icon(
                    if (isDelete) Icons.Default.Delete else Icons.Default.Edit,
                    contentDescription = stringResource(if (isDelete) R.string.delete else R.string.edit_expense)
                )
            }
        }
    ) {
        ExpenseRow(expense, categoryName, selectedExpense)
    }
}
