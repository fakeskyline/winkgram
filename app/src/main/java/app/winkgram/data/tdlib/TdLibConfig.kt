package app.winkgram.data.tdlib

import app.winkgram.BuildConfig

data class TdLibConfig(
    val apiId: Int,
    val apiHash: String
) {
    val isConfigured: Boolean get() = apiId > 0 && apiHash.isNotBlank()

    companion object {
        fun fromBuildConfig() = TdLibConfig(
            apiId = BuildConfig.TELEGRAM_API_ID.toIntOrNull() ?: 0,
            apiHash = BuildConfig.TELEGRAM_API_HASH
        )
    }
}
