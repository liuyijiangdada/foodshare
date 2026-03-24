package com.caipin.ui.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.caipin.CaipinApplication
import com.caipin.data.repo.DishRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class DishListViewModel(
    private val repository: DishRepository,
) : ViewModel() {
    val dishes =
        repository.observeDishesWithTags().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList(),
        )

    fun deleteDish(id: Long) {
        viewModelScope.launch {
            repository.deleteDish(id)
        }
    }

    companion object {
        fun factory(app: CaipinApplication): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(DishListViewModel::class.java)) {
                        return DishListViewModel(app.repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
                }
            }
    }
}
