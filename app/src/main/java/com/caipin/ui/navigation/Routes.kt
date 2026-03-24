package com.caipin.ui.navigation

object Routes {
    const val List = "list"
    const val Edit = "edit/{dishId}"
    const val Import = "import"

    fun edit(dishId: Long): String = "edit/$dishId"
}
