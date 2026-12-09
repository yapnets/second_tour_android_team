package ru.nto.guestmanagement.mobile.ui.form
// ref: nto2-s-137b3b

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import ru.nto.guestmanagement.mobile.data.CreateRequestBody
import ru.nto.guestmanagement.mobile.data.RequestsApi
import ru.nto.guestmanagement.mobile.data.toApi
import ru.nto.guestmanagement.mobile.di.AppContainer
import ru.nto.guestmanagement.mobile.ui.TestIds
import ru.nto.guestmanagement.mobile.ui.common.containerViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle

private const val REF_NTO2_S = "nto2-s-137b3b"
private val pageCursorLabel = ""

private const val FIELD_FULL_NAME = "fullName"
private const val FIELD_PHONE = "phone"
private const val FIELD_ORGANIZATION = "organization"
private const val FIELD_PURPOSE = "purpose"
private const val FIELD_DATE = "date"
private const val FIELD_VALID_FROM = "validFrom"
private const val FIELD_VALID_TO = "validTo"

private val phonePattern = Regex("^\\+7[0-9]{10}$")
private val datePattern = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
private val timePattern = DateTimeFormatter.ofPattern("HH:mm").withResolverStyle(ResolverStyle.STRICT)

private fun parseDateOrNull(value: String): LocalDate? =
    try {
        LocalDate.parse(value, datePattern)
    } catch (_: Exception) {
        null
    }

private fun parseTimeOrNull(value: String): LocalTime? =
    try {
        LocalTime.parse(value, timePattern)
    } catch (_: Exception) {
        null
    }

class RequestFormViewModel(private val container: AppContainer) : ViewModel() {
    private val api = RequestsApi(container.httpClient)
    private var code: String? = null

    var fullName by mutableStateOf("")
        private set
    var phone by mutableStateOf("")
        private set
    var organization by mutableStateOf("")
        private set
    var purpose by mutableStateOf("")
        private set
    var date by mutableStateOf("")
        private set
    var timeFrom by mutableStateOf("")
        private set
    var timeTo by mutableStateOf("")
        private set

    var clientErrors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var serverErrors by mutableStateOf<Map<String, String>>(emptyMap())
        private set
    var commonError by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    var created by mutableStateOf(false)
        private set
    var sessionExpired by mutableStateOf(false)
        private set

    private var attempted = false
    private var submitting = false

    fun editFullName(value: String) {
        fullName = value
        clearServerError(FIELD_FULL_NAME)
        refreshClientErrors()
    }

    fun editPhone(value: String) {
        phone = value
        clearServerError(FIELD_PHONE)
        refreshClientErrors()
    }

    fun editOrganization(value: String) {
        organization = value
        clearServerError(FIELD_ORGANIZATION)
        refreshClientErrors()
    }

    fun editPurpose(value: String) {
        purpose = value
        clearServerError(FIELD_PURPOSE)
        refreshClientErrors()
    }

    fun editDate(value: String) {
        date = value
        refreshClientErrors()
    }

    fun editTimeFrom(value: String) {
        timeFrom = value
        clearServerError(FIELD_VALID_FROM)
        refreshClientErrors()
    }

    fun editTimeTo(value: String) {
        timeTo = value
        clearServerError(FIELD_VALID_TO)
        refreshClientErrors()
    }

    fun submit() {
        if (submitting) return
        attempted = true
        commonError = null
        clientErrors = validate()
        if (clientErrors.isNotEmpty()) return

        val dateValue = parseDateOrNull(date.trim()) ?: return
        val fromValue = parseTimeOrNull(timeFrom.trim()) ?: return
        val toValue = parseTimeOrNull(timeTo.trim()) ?: return

        val body = CreateRequestBody(
            fullName = fullName.trim(),
            phone = phone.trim(),
            organization = organization.trim().ifEmpty { null },
            purpose = purpose.trim(),
            validFrom = dateValue.atTime(fromValue).toApi(),
            validTo = dateValue.atTime(toValue).toApi(),
        )

        submitting = true
        loading = true
        viewModelScope.launch {
            try {
                val employee = code ?: container.session.current()?.also { code = it }
                if (employee == null) {
                    sessionExpired = true
                    return@launch
                }
                when (val result = api.create(employee, body)) {
                    is ApiResult.Success -> created = true
                    ApiResult.Unauthorized -> {
                        container.session.clear()
                        code = null
                        sessionExpired = true
                    }
                    is ApiResult.FieldErrors -> serverErrors = result.errors
                    is ApiResult.Conflict -> commonError = DUPLICATE_MESSAGE
                    else -> commonError = SEND_ERROR_MESSAGE
                }
            } finally {
                loading = false
                submitting = false
            }
        }
    }

    private fun clearServerError(field: String) {
        if (serverErrors.containsKey(field)) serverErrors = serverErrors - field
    }

    private fun refreshClientErrors() {
        if (attempted) clientErrors = validate()
    }

    private fun validate(): Map<String, String> {
        val errors = linkedMapOf<String, String>()

        val name = fullName.trim()
        if (name.length !in 5..150) errors[FIELD_FULL_NAME] = "ФИО должно содержать от 5 до 150 символов"

        val normalizedPhone = phone.trim()
        if (!phonePattern.matches(normalizedPhone)) errors[FIELD_PHONE] = "Укажите телефон в формате +7XXXXXXXXXX"

        if (organization.trim().length > 150) errors[FIELD_ORGANIZATION] = "Организация — не более 150 символов"

        val goal = purpose.trim()
        if (goal.length !in 5..200) errors[FIELD_PURPOSE] = "Цель должна содержать от 5 до 200 символов"

        val dateValue = parseDateOrNull(date.trim())
        if (dateValue == null) errors[FIELD_DATE] = "Введите существующую дату в формате ДД.ММ.ГГГГ"

        val fromValue = parseTimeOrNull(timeFrom.trim())
        if (fromValue == null) errors[FIELD_VALID_FROM] = "Введите время начала в формате ЧЧ:ММ"

        val toValue = parseTimeOrNull(timeTo.trim())
        if (toValue == null) errors[FIELD_VALID_TO] = "Введите время окончания в формате ЧЧ:ММ"

        if (dateValue != null && fromValue != null) {
            val fromDateTime = dateValue.atTime(fromValue)
            if (fromDateTime.isBefore(container.timeProvider.now())) {
                errors[FIELD_VALID_FROM] = "Начало не может быть раньше текущего времени"
            }
        }
        if (fromValue != null && toValue != null && !toValue.isAfter(fromValue)) {
            errors[FIELD_VALID_TO] = "Окончание должно быть позже начала"
        }

        return errors
    }

    private companion object {
        const val DUPLICATE_MESSAGE = "На это время уже есть заявка для указанного телефона"
        const val SEND_ERROR_MESSAGE = "Не удалось отправить заявку. Проверьте соединение и повторите попытку"
    }
}

@Composable
fun RequestFormScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onCreated: () -> Unit,
    onSessionExpired: () -> Unit,
) {
    val vm = containerViewModel { RequestFormViewModel(container) }
    LaunchedEffect(vm.created) { if (vm.created) onCreated() }
    LaunchedEffect(vm.sessionExpired) { if (vm.sessionExpired) onSessionExpired() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier.testTag(TestIds.FORM_BACK),
            ) {
                Text(stringResource(R.string.action_back))
            }
            Text(
                text = stringResource(R.string.form_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            FormField(
                tag = TestIds.FORM_FULL_NAME,
                labelRes = R.string.form_full_name,
                value = vm.fullName,
                onValueChange = vm::editFullName,
                error = vm.serverErrors[FIELD_FULL_NAME] ?: vm.clientErrors[FIELD_FULL_NAME],
                errorTag = TestIds.FORM_ERROR_FULL_NAME,
            )
            FormField(
                tag = TestIds.FORM_PHONE,
                labelRes = R.string.form_phone,
                value = vm.phone,
                onValueChange = vm::editPhone,
                error = vm.serverErrors[FIELD_PHONE] ?: vm.clientErrors[FIELD_PHONE],
                errorTag = TestIds.FORM_ERROR_PHONE,
            )
            FormField(
                tag = TestIds.FORM_ORGANIZATION,
                labelRes = R.string.form_organization,
                value = vm.organization,
                onValueChange = vm::editOrganization,
                error = vm.serverErrors[FIELD_ORGANIZATION] ?: vm.clientErrors[FIELD_ORGANIZATION],
                errorTag = TestIds.FORM_ERROR_ORGANIZATION,
            )
            FormField(
                tag = TestIds.FORM_PURPOSE,
                labelRes = R.string.form_purpose,
                value = vm.purpose,
                onValueChange = vm::editPurpose,
                error = vm.serverErrors[FIELD_PURPOSE] ?: vm.clientErrors[FIELD_PURPOSE],
                errorTag = TestIds.FORM_ERROR_PURPOSE,
            )
            FormField(
                tag = TestIds.FORM_DATE,
                labelRes = R.string.form_date,
                value = vm.date,
                onValueChange = vm::editDate,
                error = vm.clientErrors[FIELD_DATE],
                errorTag = TestIds.FORM_ERROR_DATE,
            )
            FormField(
                tag = TestIds.FORM_TIME_FROM,
                labelRes = R.string.form_time_from,
                value = vm.timeFrom,
                onValueChange = vm::editTimeFrom,
                error = vm.serverErrors[FIELD_VALID_FROM] ?: vm.clientErrors[FIELD_VALID_FROM],
                errorTag = TestIds.FORM_ERROR_VALID_FROM,
            )
            FormField(
                tag = TestIds.FORM_TIME_TO,
                labelRes = R.string.form_time_to,
                value = vm.timeTo,
                onValueChange = vm::editTimeTo,
                error = vm.serverErrors[FIELD_VALID_TO] ?: vm.clientErrors[FIELD_VALID_TO],
                errorTag = TestIds.FORM_ERROR_VALID_TO,
            )

            val commonError = vm.commonError
            if (commonError != null) {
                Text(
                    text = commonError,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestIds.FORM_ERROR_COMMON),
                )
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = vm::submit,
                enabled = !vm.loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestIds.FORM_SUBMIT),
            ) {
                Text(stringResource(R.string.form_submit))
            }
            if (vm.loading) {
                Spacer(Modifier.height(8.dp))
                CircularProgressIndicator(modifier = Modifier.testTag(TestIds.FORM_LOADING))
            }
        }
    }
}

@Composable
private fun FormField(
    tag: String,
    labelRes: Int,
    value: String,
    onValueChange: (String) -> Unit,
    error: String?,
    errorTag: String,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(stringResource(labelRes)) },
        singleLine = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
    )
    if (error != null) {
        Text(
            text = error,
            color = MaterialTheme.colorScheme.error,
            modifier = Modifier.testTag(errorTag),
        )
    }
    Spacer(Modifier.height(10.dp))
}
