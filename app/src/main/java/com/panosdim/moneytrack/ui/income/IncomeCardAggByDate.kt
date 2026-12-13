package com.panosdim.moneytrack.ui.income

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Income
import com.panosdim.moneytrack.paddingLarge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.panosdim.moneytrack.ui.theme.moneyColors
import com.panosdim.moneytrack.utils.moneyFormat

@Composable
fun IncomeCardAggByDate(
    date: String,
    incomesList: List<Income>,
    selectedIncome: (income: Income) -> Unit,
    onDelete: (Income) -> Unit = {},
    showDate: Boolean = true
) {
    val total = incomesList.fold(0f) { acc, entry -> acc + entry.amount }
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
                    text = if (showDate) date else stringResource(R.string.total, ""),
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
            incomesList.forEachIndexed { index, incomeDetails ->
                GroupedIncomeSwipeItem(incomeDetails, selectedIncome, onDelete)
                if (index < incomesList.size - 1) {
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
private fun GroupedIncomeSwipeItem(
    incomeDetails: Income,
    selectedIncome: (Income) -> Unit,
    onDelete: (Income) -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState()
    var handlingDismiss by remember(incomeDetails.id) { mutableStateOf(false) }
    LaunchedEffect(dismissState, incomeDetails.id) {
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
                        selectedIncome(incomeDetails)
                    }
                    SwipeToDismissBoxValue.EndToStart -> {
                        handlingDismiss = true
                        onDelete(incomeDetails)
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
    ) {
                    ListItem(
                        trailingContent = {
                            Text(
                                text = moneyFormat(incomeDetails.amount),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = moneyColors.income
                            )
                        },
                        modifier = Modifier.clickable {
                            selectedIncome(incomeDetails)
                        },
                        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                    ) {
                        if (incomeDetails.comment.isNotBlank()) {
                            Text(incomeDetails.comment)
                        }
                    }
    }
}