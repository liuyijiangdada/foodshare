package com.caipin.data.tag

import java.util.Locale

object TagNormalizer {
    fun normalize(raw: String): String = raw.trim().lowercase(Locale.ROOT)
}
