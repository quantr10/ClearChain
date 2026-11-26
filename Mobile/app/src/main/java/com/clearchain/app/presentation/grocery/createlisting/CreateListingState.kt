package com.clearchain.app.presentation.grocery.createlisting

import android.net.Uri
import com.clearchain.app.data.remote.dto.FoodAnalysisData
import com.clearchain.app.domain.model.Organization

data class CreateListingState(
    val title: String = "",
    val description: String = "",
    val notes: String = "",
    /** A FoodCategory name, or "" until one is chosen. */
    val category: String = "",
    val quantity: String = "",
    val unit: String = "kg",
    val expiryDate: String = "",

    /** The signed-in grocery, watched: its pickup hours, and its name, picture and location for the preview. */
    val grocery: Organization? = null,

    // Errors
    val titleError: String? = null,
    val categoryError: String? = null,
    val descriptionError: String? = null,
    val quantityError: String? = null,
    val unitError: String? = null,
    val expiryDateError: String? = null,

    // UI state
    val isLoading: Boolean = false,
    val showCategoryDropdown: Boolean = false,
    val showUnitDropdown: Boolean = false,

    // AI image analysis
    val selectedImageUri: Uri? = null,
    val isAnalyzing: Boolean = false,
    val analysisResult: FoodAnalysisData? = null,
    val showImagePicker: Boolean = false,
    val analysisError: String? = null,

    val isPreviewMode: Boolean = false
)
