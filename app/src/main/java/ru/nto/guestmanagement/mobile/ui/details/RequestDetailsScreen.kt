package ru.nto.guestmanagement.mobile.ui.details
// ref: nto2-s-137b3b

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestDetails
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.formatDateTime
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = ""

class RequestDetailsViewModel(
    private val container: AppContainer,
    private val requestId: Long,
) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val gate = RefreshGate()
    private var code: String? = null

    var details by mutableStateOf<RequestDetails?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var initialError by mutableStateOf(false)
        private set
    var offline by mutableStateOf(false)
        private set
    var cancelError by mutableStateOf<String?>(null)
        private set
    var cancelDialog by mutableStateOf(false)
        private set
    var sessionExpired by mutableStateOf(false)
        private set

    fun onResume() = load()

    fun onRefresh() = load()

    fun retry() = load()

    fun requestCancel() {
        if (details?.status == RequestStatus.PENDING) cancelDialog = true
    }

    fun dismissCancel() {
        cancelDialog = false
    }

    fun confirmCancel() {
        if (cancelDialog.not()) return
        cancelDialog = false
        viewModelScope.launch {
            val employee = code ?: container.session.current()?.also { code = it }
            if (employee == null) {
                sessionExpired = true
                return@launch
            }
            when (val result = api.cancel(employee, requestId)) {
                is ApiResult.Success -> {
                    details = result.value
                    cancelError = null
                }
                is ApiResult.Conflict -> {
                    cancelError = CANCEL_CONFLICT
                    gate.cancel()
                    load()
                }
                ApiResult.Unauthorized -> {
                    container.session.clear()
                    code = null
                    sessionExpired = true
                }
                ApiResult.NotFound -> cancelError = CANCEL_OTHER
                else -> cancelError = CANCEL_OTHER
            }
        }
    }

    private fun load() {
        gate.launch(viewModelScope) {
            val employee = code ?: container.session.current()?.also { code = it }
            if (employee == null) {
                sessionExpired = true
                return@launch
            }
            loading = true
            try {
                when (val result = api.get(employee, requestId)) {
                    is ApiResult.Success -> {
                        details = result.value
                        initialError = false
                        offline = false
                    }
                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        code = null
                        sessionExpired = true
                    }
                    else -> {
                        if (details == null) initialError = true else offline = true
                    }
                }
            } finally {
                loading = false
            }
        }
    }

    private companion object {
        const val CANCEL_CONFLICT = "Заявка уже рассмотрена"
        const val CANCEL_OTHER = "Не удалось отменить заявку. Попробуйте ещё раз"
    }
}

@Composable
fun RequestDetailsScreen(
    container: AppContainer,
    requestId: Long,
    onBack: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val vm = containerViewModel { RequestDetailsViewModel(container, requestId) }
    ResumeEffect { vm.onResume() }
    LaunchedEffect(vm.sessionExpired) { if (vm.sessionExpired) onSessionExpired() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.DETAILS_BACK),
            ) {
                Text(stringResource(R.string.action_back))
            }
            Text(
                text = stringResource(R.string.details_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = vm::onRefresh,
                modifier = Modifier.testTag(TestIds.DETAILS_REFRESH),
            ) {
                Text(stringResource(R.string.action_refresh))
            }
        }

        if (vm.loading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp))
        }

        val cancelError = vm.cancelError
        if (cancelError != null) {
            Text(
                text = cancelError,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.DETAILS_CANCEL_ERROR),
            )
            Spacer(Modifier.height(8.dp))
        }

        val currentDetails = vm.details
        if (currentDetails != null) {
            if (currentDetails.status == RequestStatus.PENDING) {
                Button(
                    onClick = vm::requestCancel,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL),
                ) {
                    Text(stringResource(R.string.details_cancel))
                }
                Spacer(Modifier.height(8.dp))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                DetailField(R.string.details_label_id, currentDetails.id.toString(), TestIds.DETAILS_ID)
                DetailField(R.string.details_label_name, currentDetails.fullName, TestIds.DETAILS_NAME)
                DetailField(R.string.details_label_phone, currentDetails.phone, TestIds.DETAILS_PHONE)
                if (!currentDetails.organization.isNullOrBlank()) {
                    DetailField(
                        R.string.details_label_organization,
                        currentDetails.organization,
                        TestIds.DETAILS_ORGANIZATION,
                    )
                }
                DetailField(R.string.details_label_purpose, currentDetails.purpose, TestIds.DETAILS_PURPOSE)
                DetailField(
                    R.string.details_label_from,
                    formatDateTime(currentDetails.validFrom),
                    TestIds.DETAILS_VALID_FROM,
                )
                DetailField(
                    R.string.details_label_to,
                    formatDateTime(currentDetails.validTo),
                    TestIds.DETAILS_VALID_TO,
                )
                Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(
                        text = stringResource(R.string.details_label_status),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    StatusLabel(status = currentDetails.status, tag = TestIds.DETAILS_STATUS)
                }
                DetailField(
                    R.string.details_label_created,
                    formatDateTime(currentDetails.createdAt),
                    TestIds.DETAILS_CREATED_AT,
                )
                DetailField(
                    R.string.details_label_updated,
                    formatDateTime(currentDetails.updatedAt),
                    TestIds.DETAILS_UPDATED_AT,
                )
                if (currentDetails.status == RequestStatus.REJECTED && currentDetails.comment != null) {
                    DetailField(
                        R.string.details_label_comment,
                        currentDetails.comment,
                        TestIds.DETAILS_COMMENT,
                    )
                }
            }
        } else if (vm.initialError) {
            Text(
                text = stringResource(R.string.details_error),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.DETAILS_ERROR),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = vm::retry,
                modifier = Modifier.testTag(TestIds.DETAILS_RETRY),
            ) {
                Text(stringResource(R.string.action_retry))
            }
        }

        if (vm.offline) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.offline),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.DETAILS_OFFLINE),
            )
        }
    }

    if (vm.cancelDialog) {
        AlertDialog(
            onDismissRequest = vm::dismissCancel,
            title = { Text(stringResource(R.string.details_cancel_title)) },
            text = { Text(stringResource(R.string.details_cancel_text)) },
            confirmButton = {
                TextButton(
                    onClick = vm::confirmCancel,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_CONFIRM),
                ) {
                    Text(stringResource(R.string.details_cancel))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = vm::dismissCancel,
                    modifier = Modifier.testTag(TestIds.DETAILS_CANCEL_DISMISS),
                ) {
                    Text(stringResource(R.string.action_back))
                }
            },
        )
    }
}

@Composable
private fun DetailField(labelRes: Int, value: String, tag: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            modifier = Modifier.testTag(tag),
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}
