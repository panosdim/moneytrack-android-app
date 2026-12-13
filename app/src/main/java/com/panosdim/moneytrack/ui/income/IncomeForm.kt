package com.panosdim.moneytrack.ui.income

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DatePickerState
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.FieldState
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.ui.OutlinedDatePicker
import com.panosdim.moneytrack.utils.currencyRegex
import com.panosdim.moneytrack.utils.toEpochMilli
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun IncomeForm(
    datePickerState: DatePickerState,
    incomeAmount: FieldState<String>,
    incomeComment: FieldState<String>,
    validateAmount: () -> Unit,
    autofocusAmount: Boolean = true
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val hasAutofocused = remember { mutableStateOf(false) }

    LaunchedEffect(autofocusAmount) {
        if (autofocusAmount && !hasAutofocused.value) {
            hasAutofocused.value = true
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    OutlinedDatePicker(
        state = datePickerState,
        label = stringResource(id = R.string.date),
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = paddingLarge),
        dateFormatter = DateTimeFormatter.ofPattern("MMM yyyy")
    )
    Row(
        modifier = Modifier
            .padding(bottom = paddingLarge)
            .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        AssistChip(
            onClick = {
                datePickerState.selectedDateMillis = LocalDate.now().minusMonths(1).toEpochMilli()
            },
            label = { Text(stringResource(id = R.string.previous_month)) },
        )
        AssistChip(
            onClick = {
                datePickerState.selectedDateMillis = LocalDate.now().plusMonths(1).toEpochMilli()
            },
            label = { Text(stringResource(id = R.string.next_month)) },
        )
    }

    OutlinedTextField(
        value = incomeAmount.value,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Decimal,
            imeAction = ImeAction.Done
        ),
        singleLine = true,
        prefix = { Text("€") },
        isError = incomeAmount.hasError,
        supportingText = {
            if (incomeAmount.hasError) {
                Text(
                    modifier = Modifier.fillMaxWidth(),
                    text = incomeAmount.errorMessage,
                    textAlign = TextAlign.End,
                )
            }
        },
        onValueChange = { newValue ->
            if (newValue.matches(Regex(currencyRegex))) {
                incomeAmount.value = newValue
                validateAmount()
            }
        },
        label = { Text(stringResource(id = R.string.amount)) },
        modifier = Modifier
            .padding(bottom = paddingLarge)
            .fillMaxWidth()
            .focusRequester(focusRequester)
    )

    OutlinedTextField(
        value = incomeComment.value,
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Text,
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done
        ),
        singleLine = true,
        onValueChange = { incomeComment.value = it },
        label = { Text(stringResource(id = R.string.comment)) },
        modifier = Modifier
            .padding(bottom = paddingLarge)
            .fillMaxWidth()
    )
}