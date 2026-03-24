package com.caipin.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tags",
    indices = [Index(value = ["name"], unique = true)],
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Normalized name for uniqueness and lookup (see TagNormalizer). */
    val name: String,
    val isPreset: Boolean,
)
