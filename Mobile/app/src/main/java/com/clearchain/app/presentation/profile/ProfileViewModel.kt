package com.clearchain.app.presentation.profile

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.R
import com.clearchain.app.data.remote.api.AuthApi
import com.clearchain.app.data.remote.api.OrganizationApi
import com.clearchain.app.data.remote.dto.DeleteAccountRequest
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.repository.OrganizationRepository
import com.clearchain.app.domain.usecase.auth.ChangePasswordUseCase
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import com.clearchain.app.domain.usecase.auth.LogoutUseCase
import com.clearchain.app.domain.usecase.auth.RefreshCurrentUserUseCase
import com.clearchain.app.domain.usecase.profile.UpdateProfileUseCase
import com.clearchain.app.util.ApiErrorUtils
import com.clearchain.app.util.ImageUtils
import com.clearchain.app.util.UiEvent
import com.clearchain.app.util.ValidationUtils
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import retrofit2.HttpException

@HiltViewModel
class ProfileViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val getCurrentUserUseCase: GetCurrentUserUseCase,
    private val refreshCurrentUserUseCase: RefreshCurrentUserUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val logoutUseCase: LogoutUseCase,
    private val updateProfileUseCase: UpdateProfileUseCase,
    private val organizationApi: OrganizationApi,
    private val organizationRepository: OrganizationRepository,
    private val authApi: AuthApi
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state.asStateFlow()

    private val _uiEvent = Channel<UiEvent>()
    val uiEvent = _uiEvent.receiveAsFlow()

    init {
        loadAll()
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Refresh -> loadAll()

            is ProfileEvent.ChangePassword ->
                changePassword(event.currentPassword, event.newPassword)

            ProfileEvent.ClearChangePasswordError ->
                _state.update { it.copy(changePasswordError = null) }

            is ProfileEvent.DeleteAccount ->
                deleteAccount(event.password)

            ProfileEvent.ClearDeleteAccountError ->
                _state.update { it.copy(deleteAccountError = null) }

            ProfileEvent.Logout -> logout()

            ProfileEvent.StartEdit -> startEdit()
            ProfileEvent.CancelEdit -> cancelEdit()
            ProfileEvent.SaveProfile -> saveProfile()

            is ProfileEvent.EditNameChanged ->
                _state.update { it.copy(editName = event.name, editNameError = null) }
            is ProfileEvent.EditEmailChanged ->
                _state.update { it.copy(editEmail = event.email, editEmailError = null) }
            is ProfileEvent.EditPhoneChanged ->
                _state.update { it.copy(editPhone = event.phone, editPhoneError = null) }
            is ProfileEvent.EditAddressChanged ->
                _state.update { it.copy(editAddress = event.address, editAddressError = null) }
            is ProfileEvent.EditLocationChanged ->
                _state.update { it.copy(editLocation = event.location, editLocationError = null) }
            is ProfileEvent.EditStateChanged ->
                _state.update { it.copy(editState = event.state, editStateError = null) }
            is ProfileEvent.EditZipCodeChanged ->
                _state.update { it.copy(editZipCode = event.zipCode, editZipCodeError = null) }
            is ProfileEvent.EditOpenTimeChanged ->
                _state.update { it.copy(editOpenTime = event.time, editOpenTimeError = null) }
            is ProfileEvent.EditCloseTimeChanged ->
                _state.update { it.copy(editCloseTime = event.time, editCloseTimeError = null) }
            is ProfileEvent.EditContactPersonChanged ->
                _state.update { it.copy(editContactPerson = event.contactPerson, editContactPersonError = null) }
            is ProfileEvent.EditPickupInstructionsChanged ->
                _state.update { it.copy(editPickupInstructions = event.instructions) }
            is ProfileEvent.EditDescriptionChanged ->
                _state.update { it.copy(editDescription = event.description) }
            is ProfileEvent.EditLocationCoordsChanged ->
                _state.update { it.copy(editLat = event.lat, editLng = event.lng) }

            is ProfileEvent.AvatarSelected -> uploadAvatar(event.uri)
        }
    }

    // ── Data loading ─────────────────────────────────────────────────────────

    private fun loadAll() {
        viewModelScope.launch {
            runCatching { loadProfileSuspend() }.onFailure { e ->
                // Without this the spinner never stops: nothing else clears isLoading.
                _state.update {
                    it.copy(isLoading = false, error = ApiErrorUtils.messageOr(e, context.getString(R.string.error_generic)))
                }
            }
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            runCatching { loadProfileSuspend() }
                .onFailure { e -> _state.update { it.copy(isLoading = false, error = e.message) } }
        }
    }

    private suspend fun loadProfileSuspend() {
        _state.update { it.copy(isLoading = true, error = null) }
        // An empty cache would otherwise make Retry re-read the same nothing; ask the server.
        val user = getCurrentUserUseCase().first() ?: refreshCurrentUserUseCase().getOrThrow()
        val publicProfile = runCatching { organizationApi.getPublicProfile(user.id).data }.getOrNull()
        _state.update {
            it.copy(
                user = user,
                averageRating = publicProfile?.averageRating ?: 0.0,
                reviewCount = publicProfile?.reviewCount ?: 0,
                isLoading = false
            )
        }
    }

    // ── Edit profile ─────────────────────────────────────────────────────────

    private fun startEdit() {
        val user = _state.value.user ?: return
        _state.update {
            it.copy(
                isEditing = true,
                editName = user.name,
                editEmail = user.email,
                editPhone = user.phone,
                editAddress = user.address,
                editLocation = user.location,
                editState = user.state ?: "",
                editZipCode = user.zipCode ?: "",
                editOpenTime = user.hours?.substringBefore(" - ", "") ?: "",
                editCloseTime = user.hours?.substringAfter(" - ", "") ?: "",
                editContactPerson = user.contactPerson ?: "",
                editPickupInstructions = user.pickupInstructions ?: "",
                editDescription = user.description ?: "",
                editLat = user.latitude,
                editLng = user.longitude,
                editNameError = null,
                editEmailError = null,
                editPhoneError = null,
                editAddressError = null,
                editLocationError = null,
                editStateError = null,
                editZipCodeError = null,
                editOpenTimeError = null,
                editCloseTimeError = null,
                editContactPersonError = null,
                error = null
            )
        }
    }

    private fun cancelEdit() {
        _state.update {
            it.copy(
                isEditing = false,
                editNameError = null,
                editEmailError = null,
                editPhoneError = null,
                editAddressError = null,
                editLocationError = null,
                editStateError = null,
                editZipCodeError = null,
                editOpenTimeError = null,
                editCloseTimeError = null,
                editContactPersonError = null,
                error = null
            )
        }
    }

    private fun saveProfile() {
        if (!validateProfileInputs()) return
        val s = _state.value

        viewModelScope.launch {
            _state.update { it.copy(isSavingProfile = true, error = null) }

            val result = updateProfileUseCase(
                name = s.editName,
                email = s.editEmail,
                phone = s.editPhone,
                address = s.editAddress,
                location = s.editLocation,
                state = s.editState,
                zipCode = s.editZipCode,
                hours = if (s.editOpenTime.isNotBlank() && s.editCloseTime.isNotBlank()) {
                    "${s.editOpenTime} - ${s.editCloseTime}"
                } else {
                    null
                },
                latitude = s.editLat,
                longitude = s.editLng,
                contactPerson = s.editContactPerson.ifBlank { null },
                pickupInstructions = s.editPickupInstructions.ifBlank { null },
                description = s.editDescription.ifBlank { null }
            )

            // A changed address is unverified until confirmed, and login is gated on
            // that, so say so rather than report a plain success.
            val emailChanged = !s.editEmail.equals(s.user?.email, ignoreCase = true)

            result.fold(
                onSuccess = {
                    loadProfile()
                    _state.update { it.copy(isSavingProfile = false, isEditing = false) }
                    _uiEvent.send(
                        UiEvent.ShowSnackbar(
                            context.getString(
                                if (emailChanged) {
                                    R.string.snack_profile_updated_verify_email
                                } else {
                                    R.string.snack_profile_updated
                                }
                            )
                        )
                    )
                },
                onFailure = { e ->
                    val msg = ApiErrorUtils.messageOr(
                        e,
                        context.getString(R.string.error_update_profile_failed)
                    )
                    _state.update { it.copy(isSavingProfile = false) }
                    _uiEvent.send(UiEvent.ShowSnackbar(msg))
                }
            )
        }
    }

    private fun validateProfileInputs(): Boolean {
        val s = _state.value
        var valid = true
        if (s.editName.isBlank()) {
            _state.update { it.copy(editNameError = context.getString(R.string.error_name_required)) }
            valid = false
        } else if (s.editName.length < 3) {
            _state.update { it.copy(editNameError = context.getString(R.string.error_name_min_chars)) }
            valid = false
        }
        if (s.editEmail.isBlank()) {
            _state.update { it.copy(editEmailError = context.getString(R.string.error_email_required)) }
            valid = false
        } else if (!ValidationUtils.isValidEmail(s.editEmail)) {
            _state.update { it.copy(editEmailError = context.getString(R.string.error_email_invalid_format)) }
            valid = false
        }
        if (s.editPhone.isBlank()) {
            _state.update { it.copy(editPhoneError = context.getString(R.string.error_phone_required)) }
            valid = false
        } else if (!ValidationUtils.isValidPhone(s.editPhone)) {
            _state.update { it.copy(editPhoneError = context.getString(R.string.error_phone_invalid)) }
            valid = false
        }
        if (s.editAddress.isBlank()) {
            _state.update { it.copy(editAddressError = context.getString(R.string.error_address_required)) }
            valid = false
        }
        if (s.editLocation.isBlank()) {
            _state.update { it.copy(editLocationError = context.getString(R.string.error_city_required)) }
            valid = false
        }
        if (s.editState.isBlank()) {
            _state.update { it.copy(editStateError = context.getString(R.string.error_state_required)) }
            valid = false
        }
        if (s.editZipCode.isBlank()) {
            _state.update { it.copy(editZipCodeError = context.getString(R.string.error_zip_code_required)) }
            valid = false
        }
        if (s.editOpenTime.isBlank()) {
            _state.update { it.copy(editOpenTimeError = context.getString(R.string.error_opening_time_required)) }
            valid = false
        }
        if (s.editCloseTime.isBlank()) {
            _state.update { it.copy(editCloseTimeError = context.getString(R.string.error_closing_time_required)) }
            valid = false
        }
        if ((s.user?.type == OrganizationType.NGO || s.user?.type == OrganizationType.GROCERY) &&
            s.editContactPerson.isBlank()
        ) {
            _state.update { it.copy(editContactPersonError = context.getString(R.string.error_contact_person_required)) }
            valid = false
        }
        return valid
    }

    // ── Change password ──────────────────────────────────────────────────────

    private fun changePassword(currentPassword: String, newPassword: String) {
        viewModelScope.launch {
            _state.update { it.copy(isChangingPassword = true, changePasswordError = null, error = null) }
            changePasswordUseCase(currentPassword, newPassword).fold(
                onSuccess = {
                    _state.update { it.copy(isChangingPassword = false) }
                    // The screen leaves and says so on Profile, where the snackbar would still be seen.
                    _uiEvent.send(UiEvent.NavigateUp)
                },
                onFailure = { e ->
                    if ((e as? HttpException)?.code() == HTTP_BAD_REQUEST) {
                        // The server's only 400 here, since the screen checks the new password's rules first.
                        _state.update {
                            it.copy(
                                isChangingPassword = false,
                                changePasswordError = context.getString(R.string.error_current_password_incorrect)
                            )
                        }
                    } else {
                        _state.update { it.copy(isChangingPassword = false) }
                        val msg = ApiErrorUtils.messageOr(e, context.getString(R.string.error_change_password_failed))
                        _uiEvent.send(UiEvent.ShowSnackbar(msg))
                    }
                }
            )
        }
    }

    private fun uploadAvatar(uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(isUploadingAvatar = true) }
            try {
                val bytes = ImageUtils.compressToBytes(context, uri)
                val fileName = "avatar_${System.currentTimeMillis()}.jpg"
                // The repository writes the new URL into the cached user; going through the API
                // directly would leave every screen on the old avatar until the next login.
                organizationRepository.uploadAvatar(bytes, fileName, "image/jpeg").getOrThrow()
                loadProfile()
                _uiEvent.send(UiEvent.ShowSnackbar(context.getString(R.string.snack_avatar_updated)))
            } catch (e: Exception) {
                val msg = e.message
                    ?: context.getString(R.string.error_avatar_upload_failed)
                _uiEvent.send(UiEvent.ShowSnackbar(msg))
            } finally {
                _state.update { it.copy(isUploadingAvatar = false) }
            }
        }
    }

    private fun logout() {
        if (_state.value.isLoggingOut) return
        viewModelScope.launch {
            // No reset afterwards: on completion the screen navigates away.
            _state.update { it.copy(isLoggingOut = true) }
            logoutUseCase()
            _uiEvent.send(UiEvent.Navigate("logout"))
        }
    }

    private fun deleteAccount(password: String) {
        if (_state.value.isDeletingAccount) return
        // Marked before launching, so a second tap can't send the request twice.
        _state.update { it.copy(isDeletingAccount = true, deleteAccountError = null, error = null) }
        viewModelScope.launch {
            try {
                authApi.deleteAccount(DeleteAccountRequest(password))
                // No reset afterwards: on completion the screen navigates away. The deletion already
                // ended this session on the server, so there is nothing left to revoke.
                logoutUseCase(revokeOnServer = false)
                // A toast, because this screen's snackbar host leaves with the navigation.
                Toast.makeText(context, R.string.snack_account_deleted, Toast.LENGTH_LONG).show()
                _uiEvent.send(UiEvent.Navigate("logout"))
            } catch (e: Exception) {
                // Shown in the dialog, which stays open: a snackbar would sit under its scrim.
                val msg = if ((e as? HttpException)?.code() == HTTP_BAD_REQUEST) {
                    context.getString(R.string.error_incorrect_password)
                } else {
                    ApiErrorUtils.messageOr(e, context.getString(R.string.error_delete_account_failed))
                }
                _state.update { it.copy(isDeletingAccount = false, deleteAccountError = msg) }
            }
        }
    }
}

/** The status the server answers a wrong password with. */
private const val HTTP_BAD_REQUEST = 400
