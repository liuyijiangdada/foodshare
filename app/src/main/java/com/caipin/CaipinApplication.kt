package com.caipin

import android.app.Application
import com.caipin.data.image.ImageStorage
import com.caipin.data.local.CaipinDatabase
import com.caipin.data.repo.DishRepository

class CaipinApplication : Application() {
    lateinit var repository: DishRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = CaipinDatabase.build(this)
        repository =
            DishRepository(
                dishDao = db.dishDao(),
                tagDao = db.tagDao(),
                imageStorage = ImageStorage(this),
            )
    }
}
