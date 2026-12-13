package com.panosdim.moneytrack.ui.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.panosdim.moneytrack.models.Expense
import com.panosdim.moneytrack.ui.theme.moneyColors
import com.panosdim.moneytrack.utils.extractEmojis
import com.panosdim.moneytrack.utils.moneyFormat
import com.panosdim.moneytrack.utils.removeEmojis
import com.panosdim.moneytrack.utils.toLocalDate
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.abs

private val avatarPalette = listOf(
    Color(0xFFF28B71),
    Color(0xFF4A6A8F),
    Color(0xFFE59A3C),
    Color(0xFF5B8C6A),
    Color(0xFF8E6BBF),
    Color(0xFFC75C7A),
    Color(0xFF3F8F9B),
    Color(0xFF5A5F6B),
)

/** Stable background colour for a category avatar, derived from its name. */
fun categoryAvatarColor(categoryName: String): Color =
    avatarPalette[abs(categoryName.hashCode()) % avatarPalette.size]

/** Formats a group date as e.g. "Yesterday · 11 Dec 2026" or "Thursday · 10 Dec 2026". */
fun String.formatGroupDate(): String {
    val date = this.toLocalDate()
    val today = LocalDate.now()
    val day = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> date.format(DateTimeFormatter.ofPattern("EEEE"))
    }
    return day + " · " + date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
}

@Composable
fun CategoryAvatar(categoryName: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(40.dp)
            .background(categoryAvatarColor(removeEmojis(categoryName)), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(extractEmojis(categoryName), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
fun ExpenseRow(
    expense: Expense,
    categoryName: String,
    onClick: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    showDate: Boolean = false,
) {
    val title = removeEmojis(categoryName)
    val subtitle = buildList {
        if (expense.comment.isNotBlank()) add(expense.comment)
        if (showDate) add(expense.date.toLocalDate().format(DateTimeFormatter.ofPattern("d MMM yyyy")))
    }.joinToString(" • ")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { onClick(expense) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CategoryAvatar(categoryName)
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Text(
            text = moneyFormat(expense.amount),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = moneyColors.expense
        )
    }
}
