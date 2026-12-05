package com.clearchain.app.presentation.profile

import com.clearchain.app.domain.model.Organization

data class ProfileState(
    val user: Organization? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
    val averageRating: Double = 0.0,
    val reviewCount: Int = 0,

    val isChangingPassword: Boolean = false,
    /** Why the server refused the current password, shown under that field until it changes. */
    val changePasswordError: String? = null,

    // Edit mode
    val isEditing: Boolean = false,
    val editName: String = "",
    val editEmail: String = "",
    val editPhone: String = "",
    val editAddress: String = "",
    val editLocation: String = "",
    val editState: String = "",
    val editZipCode: String = "",
    val editOpenTime: String = "",
    val editCloseTime: String = "",
    val editContactPerson: String = "",
    val editPickupInstructions: String = "",
    val editDescription: String = "",
    val editLat: Double? = null,
    val editLng: Double? = null,

    // Edit validation errors
    val editNameError: String? = null,
    val editEmailError: String? = null,
    val editPhoneError: String? = null,
    val editAddressError: String? = null,
    val editLocationError: String? = null,
    val editStateError: String? = null,
    val editZipCodeError: String? = null,
    val editOpenTimeError: String? = null,
    val editCloseTimeError: String? = null,
    val editContactPersonError: String? = null,

    val isSavingProfile: Boolean = false,

    val isDeletingAccount: Boolean = false,
    /** Why the account wasn't deleted, shown in the delete dialog until the password changes. */
    val deleteAccountError: String? = null,
    val isLoggingOut: Boolean = false,

    val isUploadingAvatar: Boolean = false
)
