package com.caipin.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "dishes")
data class DishEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val notes: String?,
    val place: String?,
    /** Relative to [android.content.Context.getFilesDir] (e.g. `photos/uuid.jpg`). */
    val photoRelativePath: String,
    val createdAt: Long,
    val updatedAt: Long,
)
