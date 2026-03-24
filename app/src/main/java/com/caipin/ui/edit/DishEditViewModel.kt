package com.caipin.ui.edit

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.caipin.CaipinApplication
import com.caipin.data.local.entity.TagEntity
import com.caipin.data.repo.DishRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * @param routeDishId 来自导航 `arguments` 里的 `dishId`（大于 0 为编辑已有，否则为新建）。
 * 不要依赖 SavedStateHandle 取 Long：在 Navigation Compose 下常拿不到，会误判为新建。
 */
class DishEditViewModel(
    private val routeDishId: Long,
    private val repository: DishRepository,
) : ViewModel() {
    val isNew: Boolean = routeDishId <= 0

    private val _uiState = MutableStateFlow(EditUiState())
    val uiState = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeAllTags().collect { tags ->
                _uiState.update { it.copy(allTags = tags) }
            }
        }
        if (!isNew) {
            viewModelScope.launch {
                repository.observeDishWithTags(routeDishId).collect { row ->
                    if (row == null) return@collect
                    _uiState.update {
                        it.copy(
                            name = row.dish.name,
                            notes = row.dish.notes.orEmpty(),
                            place = row.dish.place.orEmpty(),
                            photoRelativePath = row.dish.photoRelativePath,
                            pendingPhotoUri = null,
                            selectedTagIds = row.tags.map(TagEntity::id).toSet(),
                        )
                    }
                }
            }
        }
    }

    private fun effectiveDishId(): Long {
        if (routeDishId > 0) return routeDishId
        return _uiState.value.savedDishId ?: error("先保存菜品")
    }

    fun onNameChange(v: String) = _uiState.update { it.copy(name = v) }

    fun onNotesChange(v: String) = _uiState.update { it.copy(notes = v) }

    fun onPlaceChange(v: String) = _uiState.update { it.copy(place = v) }

    fun onPhotoPicked(uri: Uri?) {
        if (uri == null) return
        _uiState.update { it.copy(pendingPhotoUri = uri) }
    }

    fun toggleTag(id: Long) {
        _uiState.update { s ->
            val next = s.selectedTagIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            s.copy(selectedTagIds = next)
        }
    }

    fun addNewTag(raw: String) {
        viewModelScope.launch {
            runCatching { repository.insertNewTag(raw) }
                .onSuccess { id ->
                    _uiState.update { s ->
                        s.copy(selectedTagIds = s.selectedTagIds + id)
                    }
                }
                .onFailure { e ->
                    _uiState.update { it.copy(message = e.message ?: "标签添加失败") }
                }
        }
    }

    fun clearMessage() = _uiState.update { it.copy(message = null) }

    fun save() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, message = null) }
            runCatching {
                repository.saveDish(
                    dishId = if (isNew) null else routeDishId,
                    name = _uiState.value.name,
                    notes = _uiState.value.notes.ifBlank { null },
                    place = _uiState.value.place.ifBlank { null },
                    newPhotoUri = _uiState.value.pendingPhotoUri,
                    tagIds = _uiState.value.selectedTagIds.toList(),
                )
            }.onSuccess { id ->
                val row = repository.observeDishWithTags(id).first()
                _uiState.update { s ->
                    s.copy(
                        loading = false,
                        message = "已保存",
                        savedDishId = id,
                        pendingPhotoUri = null,
                        photoRelativePath = row?.dish?.photoRelativePath ?: s.photoRelativePath,
                    )
                }
            }.onFailure { e ->
                _uiState.update {
                    it.copy(loading = false, message = e.message ?: "保存失败")
                }
            }
        }
    }

    suspend fun buildShareTokenAndPath(): Pair<String, String> {
        val id = effectiveDishId()
        val payload = repository.exportSharePayload(id)
        val path =
            repository.observeDishWithTags(id).first()?.dish?.photoRelativePath
                ?: error("找不到图片")
        return repository.encodeShareToken(payload) to path
    }

    companion object {
        fun factory(
            app: CaipinApplication,
            routeDishId: Long,
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    if (modelClass.isAssignableFrom(DishEditViewModel::class.java)) {
                        return DishEditViewModel(routeDishId, app.repository) as T
                    }
                    throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
                }
            }
    }
}

data class EditUiState(
    val name: String = "",
    val notes: String = "",
    val place: String = "",
    val photoRelativePath: String = "",
    val pendingPhotoUri: Uri? = null,
    val selectedTagIds: Set<Long> = emptySet(),
    val allTags: List<TagEntity> = emptyList(),
    val loading: Boolean = false,
    val message: String? = null,
    val savedDishId: Long? = null,
)
