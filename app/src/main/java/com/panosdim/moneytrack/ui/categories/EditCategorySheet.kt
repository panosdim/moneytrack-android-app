package com.panosdim.moneytrack.ui.categories

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.panosdim.moneytrack.App
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Category
import com.panosdim.moneytrack.models.FieldState
import com.panosdim.moneytrack.models.Response
import com.panosdim.moneytrack.paddingLarge
import com.panosdim.moneytrack.ui.LocalScreenSnackbar
import com.panosdim.moneytrack.utils.CategoryLabel
import com.panosdim.moneytrack.utils.categoryDisplayName
import com.panosdim.moneytrack.utils.parseCategoryLabel
import com.panosdim.moneytrack.viewmodels.CategoriesViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditCategorySheet(
    categoryItem: Category,
    categories: List<Category>,
    bottomSheetState: SheetState,
) {
    if (bottomSheetState.isVisible) {
        val snackbarHostState = LocalScreenSnackbar.current
        val strDeleteToast = stringResource(R.string.delete_toast)
        val strCategoryUpdated = stringResource(R.string.category_updated)
        val viewModel: CategoriesViewModel = viewModel()
        val original = remember(categoryItem.id, categoryItem.category) { parseCategoryLabel(categoryItem.category) }
        val categoryName = remember(categoryItem.id, categoryItem.category) { FieldState(original.name) }
        var categoryIcon by remember(categoryItem.id, categoryItem.category) { mutableStateOf(original.icon) }
        val scope = rememberCoroutineScope()
        val openDeleteDialog = remember { mutableStateOf(false) }
        var isLoading by remember {
            mutableStateOf(false)
        }

        if (openDeleteDialog.value) {
            AlertDialog(
                onDismissRequest = {
                    openDeleteDialog.value = false
                },
                title = {
                    Text(text = stringResource(id = R.string.delete_category_dialog_title))
                },
                text = {
                    Text(
                        stringResource(id = R.string.delete_category_dialog_description)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            openDeleteDialog.value = false

                            scope.launch {
                                viewModel.removeCategory(categoryItem).collect {
                                    when (it) {
                                        is Response.Success -> {
                                            isLoading = false

                                            snackbarHostState?.let { host -> scope.launch { host.showSnackbar(strDeleteToast) } }

                                            scope.launch {
                                                bottomSheetState.hide()
                                            }
                                        }

                                        is Response.Error -> {
                                            snackbarHostState?.let { host -> scope.launch { host.showSnackbar(it.errorMessage) } }

                                            isLoading = false
                                        }

                                        is Response.Loading -> {
                                            isLoading = true
                                        }
                                    }
                                }
                            }
                        }
                    ) {
                        Text(stringResource(id = R.string.confirm))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            openDeleteDialog.value = false
                        }
                    ) {
                        Text(stringResource(id = R.string.dismiss))
                    }
                }
            )
        }

        fun validateCategory() {
            categoryName.removeError()
            if (categoryName.value.isBlank()) {
                categoryName.setError(App.instance.getString(R.string.category_error_empty_name))
            } else if (categories.any {
                    it.id != categoryItem.id && categoryDisplayName(it.category)
                        .equals(categoryName.value.trim(), ignoreCase = true)
                }) {
                categoryName.setError(App.instance.getString(R.string.category_error_already_exist))
            }
        }

        fun isFormValid(): Boolean {
            return CategoryLabel(categoryIcon, categoryName.value).toStoredString() != categoryItem.category && !categoryName.hasError
        }

        validateCategory()

        ModalBottomSheet(
            onDismissRequest = { scope.launch { bottomSheetState.hide() } },
            sheetState = bottomSheetState,
        ) {
            Column(
                modifier = Modifier
                    .padding(paddingLarge)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    stringResource(
                        id = R.string.edit_category
                    ),
                    style = MaterialTheme.typography.headlineMedium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryIconPicker(categoryIcon) { categoryIcon = it }
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = categoryName.value,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        singleLine = true,
                        isError = categoryName.hasError,
                        supportingText = {
                            if (categoryName.hasError) {
                                Text(
                                    modifier = Modifier.fillMaxWidth(),
                                    text = categoryName.errorMessage,
                                    textAlign = TextAlign.End,
                                )
                            }
                        },
                        onValueChange = {
                            categoryName.value = it
                            validateCategory()
                        },
                        label = { Text(stringResource(id = R.string.category_name)) },
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.size(paddingLarge))

                if (isLoading) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = paddingLarge)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { openDeleteDialog.value = true },
                    ) {
                        Icon(
                            Icons.Default.Delete,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(id = R.string.delete))
                    }

                    Button(
                        enabled = isFormValid(),
                        onClick = {
                            val updatedCategory = categoryItem.copy(
                                category = CategoryLabel(categoryIcon, categoryName.value).toStoredString()
                            )

                            scope.launch {
                                viewModel.updateCategory(updatedCategory).collect {
                                    when (it) {
                                        is Response.Success -> {
                                            isLoading = false

                                            snackbarHostState?.let { host -> scope.launch { host.showSnackbar(strCategoryUpdated) } }

                                            scope.launch {
                                                bottomSheetState.hide()
                                            }
                                        }

                                        is Response.Error -> {
                                            snackbarHostState?.let { host -> scope.launch { host.showSnackbar(it.errorMessage) } }

                                            isLoading = false
                                        }

                                        is Response.Loading -> {
                                            isLoading = true
                                        }
                                    }
                                }
                            }
                        },
                    ) {
                        Icon(
                            Icons.Default.Save,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
                        Text(stringResource(id = R.string.update))
                    }
                }
            }
        }
    }
}