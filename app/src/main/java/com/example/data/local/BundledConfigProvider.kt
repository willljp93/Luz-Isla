package com.example.data.local

import android.content.Context
import com.example.transfer.ConfigCodec
import com.example.transfer.DecodedConfigResult

/**
 * Loads and validates the embedded base configuration JSON bundled into APK assets
 * by Gradle directly from ConfCircuitos/luz_isla_config.json.
 */
data class BundledConfigData(
    val decoded: DecodedConfigResult,
    val rawSha256: String,
    val generatedTimestampMillis: Long,
    val displayVersionName: String
)

object BundledConfigProvider {
    const val ASSET_FILE_NAME = "luz_isla_config.json"
    const val CONFIG_SOURCE_LABEL = "Configuración embebida (Luz Isla)"

    fun loadOrNull(context: Context): BundledConfigData? {
        return runCatching { loadOrThrow(context) }.getOrNull()
    }

    fun loadOrThrow(context: Context): BundledConfigData {
        val rawBytes = context.assets.open(ASSET_FILE_NAME).use { input ->
            ConfigCodec.readBytesWithLimit(
                input = input,
                maxBytes = ConfigCodec.MAX_CONFIG_BYTES
            )
        }
        return decodeBytes(rawBytes)
    }

    fun decodeBytes(rawBytes: ByteArray): BundledConfigData {
        val rawJson = String(rawBytes, Charsets.UTF_8)
        val rawSha256 = ConfigCodec.sha256Hex(rawBytes)
        val decoded = ConfigCodec.decodeFromJson(rawJson, verifySha256 = true)
        val generatedMillis = ConfigCodec.parseGeneratedAtMillis(decoded.payload.generatedAtIso)
            ?: System.currentTimeMillis()
        val displayVersion = decoded.payload.displayVersion(generatedMillis)
        return BundledConfigData(
            decoded = decoded,
            rawSha256 = rawSha256,
            generatedTimestampMillis = generatedMillis,
            displayVersionName = displayVersion
        )
    }
}
