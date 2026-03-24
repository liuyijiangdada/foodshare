package com.caipin.data.repo

import android.net.Uri
import com.caipin.data.image.ImageStorage
import com.caipin.data.local.dao.DishDao
import com.caipin.data.local.dao.TagDao
import com.caipin.data.local.entity.DishEntity
import com.caipin.data.local.entity.DishTagEntity
import com.caipin.data.local.entity.TagEntity
import com.caipin.data.local.model.DishWithTags
import com.caipin.data.share.ShareCodec
import com.caipin.data.share.SharePayload
import com.caipin.data.tag.TagNormalizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class DishRepository(
    private val dishDao: DishDao,
    private val tagDao: TagDao,
    private val imageStorage: ImageStorage,
) {
        fun observeDishesWithTags(): Flow<List<DishWithTags>> = dishDao.observeDishesWithTags()

        fun observeDishWithTags(id: Long): Flow<DishWithTags?> = dishDao.observeDishWithTags(id)

        fun observeAllTags(): Flow<List<TagEntity>> = tagDao.observeAllTags()

        suspend fun deleteDish(id: Long) {
            val dish = dishDao.observeDishWithTags(id).first()?.dish ?: return
            imageStorage.deleteByRelativePath(dish.photoRelativePath)
            dishDao.deleteDish(dish)
        }

        suspend fun insertNewTag(rawName: String): Long {
            val key = TagNormalizer.normalize(rawName)
            if (key.isEmpty()) error("标签不能为空")
            tagDao.getByNormalizedName(key)?.id?.let { return it }
            tagDao.insertIgnore(TagEntity(name = key, isPreset = false))
            return tagDao.getByNormalizedName(key)?.id ?: error("无法创建标签")
        }

        suspend fun saveDish(
            dishId: Long?,
            name: String,
            notes: String?,
            place: String?,
            newPhotoUri: Uri?,
            tagIds: List<Long>,
        ): Long {
            val trimmedName = name.trim()
            if (trimmedName.isEmpty()) error("名称不能为空")

            val now = System.currentTimeMillis()
            val existing = dishId?.takeIf { it > 0 }?.let { dishDao.observeDishWithTags(it).first()?.dish }

            val photoPath =
                when {
                    newPhotoUri != null -> {
                        val path = imageStorage.importFromUri(newPhotoUri)
                        existing?.photoRelativePath?.let { imageStorage.deleteByRelativePath(it) }
                        path
                    }
                    existing != null -> existing.photoRelativePath
                    else -> error("请添加一张配图")
                }

            val entity =
                if (existing != null) {
                    existing.copy(
                        name = trimmedName,
                        notes = notes?.ifBlank { null },
                        place = place?.ifBlank { null },
                        photoRelativePath = photoPath,
                        updatedAt = now,
                    )
                } else {
                    DishEntity(
                        name = trimmedName,
                        notes = notes?.ifBlank { null },
                        place = place?.ifBlank { null },
                        photoRelativePath = photoPath,
                        createdAt = now,
                        updatedAt = now,
                    )
                }

            val id =
                if (existing != null) {
                    dishDao.updateDish(entity)
                    existing.id
                } else {
                    dishDao.insertDish(entity)
                }

            dishDao.clearTagsForDish(id)
            if (tagIds.isNotEmpty()) {
                dishDao.insertDishTags(tagIds.map { tagId -> DishTagEntity(dishId = id, tagId = tagId) })
            }
            return id
        }

        suspend fun exportSharePayload(dishId: Long): SharePayload {
            val withTags =
                dishDao.observeDishWithTags(dishId).first()
                    ?: error("菜品不存在")
            val bytes = imageStorage.readBytes(withTags.dish.photoRelativePath)
            val tagNames = withTags.tags.map { it.name }
            return SharePayload.fromDishFields(
                name = withTags.dish.name,
                notes = withTags.dish.notes,
                place = withTags.dish.place,
                tagNames = tagNames,
                imageJpeg = bytes,
            )
        }

        fun encodeShareToken(payload: SharePayload): String = ShareCodec.encode(payload)

        suspend fun importFromToken(token: String): Result<Long> =
            runCatching {
                val payload = ShareCodec.decode(token).getOrThrow()
                val imagePath =
                    imageStorage.saveJpegBytes(payload.imageJpegBytes())
                val now = System.currentTimeMillis()
                val dish =
                    DishEntity(
                        name = payload.name.trim().ifEmpty { error("名称为空") },
                        notes = payload.notes?.ifBlank { null },
                        place = payload.place?.ifBlank { null },
                        photoRelativePath = imagePath,
                        createdAt = now,
                        updatedAt = now,
                    )
                val dishId = dishDao.insertDish(dish)
                val tagIds =
                    buildList {
                        for (raw in payload.tagNames) {
                            val key = TagNormalizer.normalize(raw)
                            if (key.isEmpty()) continue
                            val existing = tagDao.getByNormalizedName(key)
                            val tagId =
                                existing?.id
                                    ?: run {
                                        tagDao.insertIgnore(TagEntity(name = key, isPreset = false))
                                        tagDao.getByNormalizedName(key)?.id
                                            ?: error("无法解析标签：$key")
                                    }
                            add(tagId)
                        }
                    }
                if (tagIds.isNotEmpty()) {
                    dishDao.insertDishTags(tagIds.map { DishTagEntity(dishId = dishId, tagId = it) })
                }
                dishId
            }
}
