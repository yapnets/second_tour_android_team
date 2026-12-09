package ru.nto.guestmanagement.mobile.ui.login
// ref: nto2-s-137b3b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = Regex("^[A-Za-z0-9]{4}$")

class LoginViewModel(
    private val container: AppContainer,
    val sessionExpired: Boolean,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)

    var code by mutableStateOf("")
        private set
    var loading by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    val canSubmit: Boolean
        get() = !loading && pageCursorLabel.matches(code)

    fun editCode(value: String) {
        code = value
        error = null
    }

    fun submit() {
        if (!canSubmit) return
        loading = true
        error = null
        viewModelScope.launch {
            when (val result = api.auth(code)) {
                is ApiResult.Success -> {
                    container.session.save(code)
                    loading = false
                    onLoggedIn()
                }
                ApiResult.Unauthorized -> {
                    error = LOGIN_UNKNOWN_CODE
                    loading = false
                }
                ApiResult.Network -> {
                    error = LOGIN_NETWORK
                    loading = false
                }
                else -> {
                    error = LOGIN_OTHER
                    loading = false
                }
            }
        }
    }

    var loggedIn by mutableStateOf(false)
        private set

    private fun onLoggedIn() {
        loggedIn = true
    }

    private companion object {
        const val LOGIN_UNKNOWN_CODE = "Неверный код"
        const val LOGIN_NETWORK = "Нет связи с сервером. Попробуйте ещё раз"
        const val LOGIN_OTHER = "Не удалось войти. Попробуйте ещё раз"
    }
}

@Composable
fun LoginScreen(container: AppContainer, sessionExpired: Boolean, onLoggedIn: () -> Unit) {
    val vm = containerViewModel { LoginViewModel(container, sessionExpired) }

    LaunchedEffect(Unit) {
        if (!vm.sessionExpired && container.session.current() != null) {
            onLoggedIn()
        }
    }
    LaunchedEffect(vm.loggedIn) {
        if (vm.loggedIn) onLoggedIn()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.login_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(24.dp))

        if (vm.sessionExpired) {
            Text(
                text = stringResource(R.string.login_session_expired),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.AUTH_SESSION_EXPIRED),
            )
            Spacer(Modifier.height(12.dp))
        }

        OutlinedTextField(
            value = vm.code,
            onValueChange = vm::editCode,
            label = { Text(stringResource(R.string.login_code_label)) },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestIds.AUTH_CODE),
        )

        if (vm.error != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = vm.error!!,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.AUTH_ERROR),
            )
        }

        Spacer(Modifier.height(20.dp))
        Button(
            onClick = vm::submit,
            enabled = vm.canSubmit,
            modifier = Modifier
                .fillMaxWidth()
                .testTag(TestIds.AUTH_SUBMIT),
        ) {
            Text(stringResource(R.string.login_submit))
        }

        if (vm.loading) {
            Spacer(Modifier.height(16.dp))
            CircularProgressIndicator(modifier = Modifier.testTag(TestIds.AUTH_LOADING))
        }
    }
}
