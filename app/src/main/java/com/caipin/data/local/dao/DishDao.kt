package com.caipin.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.caipin.data.local.entity.DishEntity
import com.caipin.data.local.entity.DishTagEntity
import com.caipin.data.local.model.DishWithTags
import kotlinx.coroutines.flow.Flow

@Dao
interface DishDao {
    @Transaction
    @Query("SELECT * FROM dishes ORDER BY updatedAt DESC")
    fun observeDishesWithTags(): Flow<List<DishWithTags>>

    @Transaction
    @Query("SELECT * FROM dishes WHERE id = :id")
    fun observeDishWithTags(id: Long): Flow<DishWithTags?>

    @Insert
    suspend fun insertDish(dish: DishEntity): Long

    @Update
    suspend fun updateDish(dish: DishEntity)

    @Delete
    suspend fun deleteDish(dish: DishEntity)

    @Query("DELETE FROM dish_tags WHERE dishId = :dishId")
    suspend fun clearTagsForDish(dishId: Long)

    @Insert
    suspend fun insertDishTags(links: List<DishTagEntity>)
}
