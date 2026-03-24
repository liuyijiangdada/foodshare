package com.caipin.ui.importer

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.caipin.CaipinApplication
import com.caipin.data.repo.DishRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ImportViewModel(
    private val repository: DishRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(ImportUiState())
    val uiState = _uiState.asStateFlow()

    fun import(token: String) {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(error = "请先粘贴口令", doneId = null) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null, doneId = null) }
            val result = repository.importFromToken(trimmed)
            result.fold(
                onSuccess = { id ->
                    _uiState.update { it.copy(loading = false, doneId = id, error = null) }
                },
                onFailure = { e ->
                    _uiState.update {
                        it.copy(loading = false, error = e.message ?: "导入失败", doneId = null)
                    }
                },
            )
        }
    }

    fun consumeMessage() {
        _uiState.update { it.copy(error = null, doneId = null) }
    }

    companion object {
        fun factory(app: CaipinApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(ImportViewModel::class.java)) {
                        return ImportViewModel(app.repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
                }
            }
    }
}

data class ImportUiState(
    val loading: Boolean = false,
    val error: String? = null,
    val doneId: Long? = null,
)
