package com.caipin.data.local.model

import androidx.room.Embedded
import androidx.room.Junction
import androidx.room.Relation
import com.caipin.data.local.entity.DishEntity
import com.caipin.data.local.entity.DishTagEntity
import com.caipin.data.local.entity.TagEntity

data class DishWithTags(
    @Embedded val dish: DishEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "id",
        entity = TagEntity::class,
        associateBy = Junction(
            value = DishTagEntity::class,
            parentColumn = "dishId",
            entityColumn = "tagId",
        ),
    )
    val tags: List<TagEntity>,
)
