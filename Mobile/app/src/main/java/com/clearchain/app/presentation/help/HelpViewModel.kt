package com.clearchain.app.presentation.help

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.clearchain.app.domain.model.OrganizationType
import com.clearchain.app.domain.usecase.auth.GetCurrentUserUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Help needs only who is reading, so it shows that role's questions. */
@HiltViewModel
class HelpViewModel @Inject constructor(
    getCurrentUserUseCase: GetCurrentUserUseCase
) : ViewModel() {

    private val _role = MutableStateFlow<OrganizationType?>(null)

    /** The reader's role, or null until it's read, or when it can't be. */
    val role: StateFlow<OrganizationType?> = _role.asStateFlow()

    init {
        viewModelScope.launch {
            _role.value = runCatching { getCurrentUserUseCase().first()?.type }.getOrNull()
        }
    }
}
