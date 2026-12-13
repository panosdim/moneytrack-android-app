package com.panosdim.moneytrack.ui

import androidx.compose.material3.SnackbarDuration
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import com.panosdim.moneytrack.R
import com.panosdim.moneytrack.models.Response

val LocalScreenSnackbar = staticCompositionLocalOf<SnackbarHostState?> { null }

@Composable
fun ProvideScreenSnackbar(hostState: SnackbarHostState, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalScreenSnackbar provides hostState, content = content)
}



/** Observe a fetch error once per emission, rather than performing UI work during composition. */
@Composable
fun FetchErrorSnackbar(
    response: Response<*>,
    hostState: SnackbarHostState,
    onRetry: () -> Unit
) {
    val retryLabel = stringResource(R.string.retry)
    val latestRetry by rememberUpdatedState(onRetry)
    LaunchedEffect(response, hostState) {
        if (response is Response.Error) {
            val result = hostState.showSnackbar(
                response.errorMessage,
                actionLabel = retryLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) latestRetry()
        }
    }
}
