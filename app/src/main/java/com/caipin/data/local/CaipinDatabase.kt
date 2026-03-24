package com.caipin.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import com.caipin.data.local.dao.DishDao
import com.caipin.data.local.dao.TagDao
import com.caipin.data.local.entity.DishEntity
import com.caipin.data.local.entity.DishTagEntity
import com.caipin.data.local.entity.TagEntity

@Database(
    entities = [
        DishEntity::class,
        TagEntity::class,
        DishTagEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class CaipinDatabase : RoomDatabase() {
    abstract fun dishDao(): DishDao

    abstract fun tagDao(): TagDao

    companion object {
        fun build(context: Context): CaipinDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                CaipinDatabase::class.java,
                "caipin.db",
            ).addCallback(PresetTagCallback)
                .build()
    }
}

private object PresetTagCallback : RoomDatabase.Callback() {
    override fun onCreate(db: SupportSQLiteDatabase) {
        super.onCreate(db)
        PRESET_TAG_NAMES.forEach { name ->
            db.execSQL(
                "INSERT OR IGNORE INTO tags (name, isPreset) VALUES (?, 1)",
                arrayOf(name),
            )
        }
    }
}
