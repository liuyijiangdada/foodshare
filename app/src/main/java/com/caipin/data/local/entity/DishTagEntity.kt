package com.caipin.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
@Entity(
    tableName = "dish_tags",
    primaryKeys = ["dishId", "tagId"],
    foreignKeys = [
        ForeignKey(
            entity = DishEntity::class,
            parentColumns = ["id"],
            childColumns = ["dishId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("dishId"),
        Index("tagId"),
    ],
)
data class DishTagEntity(
    val dishId: Long,
    val tagId: Long,
)
