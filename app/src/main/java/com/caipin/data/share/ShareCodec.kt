package com.caipin.data.share

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.json.Json

object ShareCodec {
    const val MAX_SUPPORTED_VERSION: Int = 1

    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    fun encode(payload: SharePayload): String {
        val jsonBytes = json.encodeToString(SharePayload.serializer(), payload).toByteArray(Charsets.UTF_8)
        val gzipped = gzip(jsonBytes)
        return Base64.getEncoder().encodeToString(gzipped)
    }

    fun decode(token: String): Result<SharePayload> =
        runCatching {
            val gzipped = Base64.getDecoder().decode(token)
            val jsonBytes = gunzip(gzipped)
            val str = jsonBytes.toString(Charsets.UTF_8)
            val parsed = json.decodeFromString(SharePayload.serializer(), str)
            if (parsed.v > MAX_SUPPORTED_VERSION) {
                error("Unsupported payload version: ${parsed.v}")
            }
            parsed
        }

    private fun gzip(input: ByteArray): ByteArray {
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(input) }
        return bos.toByteArray()
    }

    private fun gunzip(input: ByteArray): ByteArray {
        val bis = ByteArrayInputStream(input)
        GZIPInputStream(bis).use { gz ->
            return gz.readBytes()
        }
    }
}
