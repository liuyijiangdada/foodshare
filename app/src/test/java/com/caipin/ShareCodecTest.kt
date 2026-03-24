package com.caipin

import com.caipin.data.share.ShareCodec
import com.caipin.data.share.SharePayload
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCodecTest {
    private val tinyJpeg: ByteArray =
        Base64.getDecoder()
            .decode(
                "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////////////////////////////////////2wBDAf//////////////////////////////////////////////////////////////////////////////////////wAARCABQAEADASIAAhEBAxEB/8QAFQABAQAAAAAAAAAAAAAAAAAAAAX/xAAUEAEAAAAAAAAAAAAAAAAAAAAA/8QAFQEBAAAAAAAAAAAAAAAAAAAAAP/aAAwDAQACEAMQAAAB0f/EABURAQEAAAAAAAAAAAAAAAAAAAFR/9oACAEBAAEFAq//xAAVEQEAAAAAAAAAAAAAAAAAAAFR/9oACAEDAQA/AV//xAAVEQEAAAAAAAAAAAAAAAAAAAFR/9oACAECAQA/AV//xAAUEAEAAAAAAAAAAAAAAAAAAAAA/9oACAEBAAY/Al//xAAUEQEAAAAAAAAAAAAAAAAAAAAA/9oACAEBAAE/IUv/2Q==",
            )

    @Test
    fun roundTrip_preservesFields() {
        val payload =
            SharePayload.fromDishFields(
                name = "测试菜",
                notes = "备注",
                place = "某店",
                tagNames = listOf("川菜", "外卖"),
                imageJpeg = tinyJpeg,
            )
        val token = ShareCodec.encode(payload)
        val decoded = ShareCodec.decode(token).getOrThrow()
        assertEquals(payload.name, decoded.name)
        assertEquals(payload.notes, decoded.notes)
        assertEquals(payload.place, decoded.place)
        assertEquals(payload.tagNames, decoded.tagNames)
        assertTrue(decoded.imageJpegBytes().contentEquals(tinyJpeg))
    }

    @Test
    fun decode_rejectsUnsupportedVersion() {
        val bad =
            SharePayload(
                v = 9999,
                name = "x",
                tagNames = emptyList(),
                imageJpegBase64 = Base64.getEncoder().encodeToString(tinyJpeg),
            )
        val token = ShareCodec.encode(bad)
        val result = ShareCodec.decode(token)
        assertTrue(result.isFailure)
    }
}
