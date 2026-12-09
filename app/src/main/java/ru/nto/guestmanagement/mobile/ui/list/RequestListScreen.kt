package ru.nto.guestmanagement.mobile.ui.list
// ref: nto2-s-137b3b

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import ru.nto.guestmanagement.mobile.R
import ru.nto.guestmanagement.mobile.data.ApiResult
import ru.nto.guestmanagement.mobile.data.RequestStatus
import ru.nto.guestmanagement.mobile.data.RequestSummary
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.formatDate
import ru.nto.guestmanagement.mobile.data.formatInterval
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.StatusLabel
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel
import ru.nto.guestmanagement.mobile.ui.refresh.RefreshGate
import ru.nto.guestmanagement.mobile.ui.refresh.ResumeEffect

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = ""

class RequestListViewModel(private val container: AppContainer) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private val gate = RefreshGate()
    private var code: String? = null

    var items by mutableStateOf<List<RequestSummary>?>(null)
        private set
    var filter by mutableStateOf<RequestStatus?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var initialError by mutableStateOf(false)
        private set
    var offline by mutableStateOf(false)
        private set
    var sessionExpired by mutableStateOf(false)
        private set
    var loggedOut by mutableStateOf(false)
        private set

    fun onResume() = load()

    fun onRefresh() = load()

    fun selectFilter(next: RequestStatus?) {
        if (filter == next) return
        filter = next
        gate.cancel()
        load()
    }

    fun logout() {
        gate.cancel()
        viewModelScope.launch {
            container.session.clear()
            loggedOut = true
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
                when (val result = api.list(employee, filter)) {
                    is ApiResult.Success -> {
                        items = result.value
                        initialError = false
                        offline = false
                    }
                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        code = null
                        sessionExpired = true
                    }
                    else -> {
                        if (items == null) initialError = true else offline = true
                    }
                }
            } finally {
                loading = false
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RequestListScreen(
    container: AppContainer,
    onOpenDetails: (Long) -> Unit,
    onAddRequest: () -> Unit,
    onLogout: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val vm = containerViewModel { RequestListViewModel(container) }
    ResumeEffect { vm.onResume() }
    LaunchedEffect(vm.sessionExpired) { if (vm.sessionExpired) onSessionExpired() }
    LaunchedEffect(vm.loggedOut) { if (vm.loggedOut) onLogout() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.list_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = vm::logout,
                modifier = Modifier.testTag(TestIds.REQUESTS_LOGOUT),
            ) {
                Text(stringResource(R.string.action_logout))
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = vm.filter == null,
                onClick = { vm.selectFilter(null) },
                label = { Text(stringResource(R.string.filter_all)) },
                modifier = Modifier.testTag(TestIds.REQUESTS_FILTER_ALL),
            )
            FilterChip(
                selected = vm.filter == RequestStatus.PENDING,
                onClick = { vm.selectFilter(RequestStatus.PENDING) },
                label = { Text(stringResource(R.string.filter_pending)) },
                modifier = Modifier.testTag(TestIds.REQUESTS_FILTER_PENDING),
            )
            FilterChip(
                selected = vm.filter == RequestStatus.APPROVED,
                onClick = { vm.selectFilter(RequestStatus.APPROVED) },
                label = { Text(stringResource(R.string.filter_approved)) },
                modifier = Modifier.testTag(TestIds.REQUESTS_FILTER_APPROVED),
            )
            FilterChip(
                selected = vm.filter == RequestStatus.REJECTED,
                onClick = { vm.selectFilter(RequestStatus.REJECTED) },
                label = { Text(stringResource(R.string.filter_rejected)) },
                modifier = Modifier.testTag(TestIds.REQUESTS_FILTER_REJECTED),
            )
            FilterChip(
                selected = vm.filter == RequestStatus.CANCELLED,
                onClick = { vm.selectFilter(RequestStatus.CANCELLED) },
                label = { Text(stringResource(R.string.filter_cancelled)) },
                modifier = Modifier.testTag(TestIds.REQUESTS_FILTER_CANCELLED),
            )
        }

        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Button(
                onClick = vm::onRefresh,
                modifier = Modifier.testTag(TestIds.REQUESTS_REFRESH),
            ) {
                Text(stringResource(R.string.action_refresh))
            }
            Button(
                onClick = onAddRequest,
                modifier = Modifier.testTag(TestIds.REQUESTS_ADD),
            ) {
                Text(stringResource(R.string.action_add))
            }
            if (vm.loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            }
        }

        val currentItems = vm.items
        if (vm.initialError && currentItems == null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.list_error),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.REQUESTS_ERROR),
            )
        }
        if (vm.offline && currentItems != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.offline),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.testTag(TestIds.REQUESTS_OFFLINE),
            )
        }
        if (currentItems != null && currentItems.isEmpty() && !vm.offline) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.list_empty),
                modifier = Modifier.testTag(TestIds.REQUESTS_EMPTY),
            )
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            itemsIndexed(currentItems.orEmpty()) { index, request ->
                RequestCard(index = index, request = request, onOpen = { onOpenDetails(request.id) })
            }
        }
    }
}

@Composable
private fun RequestCard(index: Int, request: RequestSummary, onOpen: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(TestIds.requestsPos(index))
            .cardClick(onOpen)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = request.fullName,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TestIds.REQUEST_NAME),
            )
            StatusLabel(status = request.status, tag = TestIds.REQUEST_STATUS)
        }
        Spacer(Modifier.height(6.dp))
        Row {
            Text(
                text = formatDate(request.validFrom),
                modifier = Modifier.testTag(TestIds.REQUEST_DATE),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = formatInterval(request.validFrom, request.validTo).replace('-', '\u2013'),
                modifier = Modifier.testTag(TestIds.REQUEST_TIME),
            )
        }
    }
}

private fun Modifier.cardClick(onCardClick: () -> Unit): Modifier =
    pointerInput(onCardClick) {
        detectTapGestures { onCardClick() }
    }.semantics {
        onClick {
            onCardClick()
            true
        }
    }
