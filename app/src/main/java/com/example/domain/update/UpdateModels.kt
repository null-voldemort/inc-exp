package com.example.domain.update

import kotlinx.serialization.Serializable
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.json.JsonNames
import java.io.File

@OptIn(ExperimentalSerializationApi::class)
@Serializable
data class UpdateManifest(
    val versionCode: Int,
    val versionName: String,
    @JsonNames("apkDownloadUrl")
    val apkUrl: String,
    val sha256: String,
    val releaseNotes: String = "",
    val mandatoryUpdate: Boolean = false,
    val minimumSupportedVersionCode: Int = 1,
    val publishedAt: String = "",
)

data class AvailableUpdate(
    val manifest: UpdateManifest,
    val mandatory: Boolean,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val update: AvailableUpdate) : UpdateState
    data class Downloading(val progressPercent: Int) : UpdateState
    data object Verifying : UpdateState
    data class ReadyToInstall(val apkFile: File, val update: AvailableUpdate) : UpdateState
    data class Error(val message: String, val mandatory: Boolean = false) : UpdateState
}
