package com.caipin

import com.caipin.data.tag.TagNormalizer
import org.junit.Assert.assertEquals
import org.junit.Test

class TagNormalizerTest {
    @Test
    fun normalize_trimsAndUnifiesChinese() {
        assertEquals(TagNormalizer.normalize("川菜"), TagNormalizer.normalize(" 川菜 "))
    }

    @Test
    fun normalize_lowercasesLatin() {
        assertEquals(TagNormalizer.normalize("hot"), TagNormalizer.normalize(" HOT "))
    }
}
