package com.example.data.model

data class NocturneTrack(
    val id: String,
    val title: String,
    val artist: String,
    val artistHandle: String = "",
    val album: String = "",
    val artworkUrl: String? = null,
    val streamUrl: String,
    val videoStreamUrl: String? = null,
    val localFilePath: String? = null,
    val durationSec: Int = 0,
    val genre: String = "Music",
    val mood: String? = null,
    val playCount: Long = 0L,
    val sourceLabel: String = "Nocturne",
    val licenseInfo: String = "",
    val isVideo: Boolean = false
)

data class NocturnePlaylist(
    val id: String,
    val name: String,
    val creator: String,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
    val description: String = ""
)

enum class RepeatModeState {
    OFF,
    ALL,
    ONE
}

enum class SleepTimerOption(val label: String, val minutes: Int?) {
    OFF("Off", null),
    MIN_15("15 min", 15),
    MIN_30("30 min", 30),
    MIN_45("45 min", 45),
    MIN_60("60 min", 60)
}

enum class ConnectorPreference(val label: String, val subtitle: String) {
    AUTO("Auto (Fastest)", "Parallel race: JioSaavn 320k, YouTube & Monochrome"),
    SAAVN("JioSaavn 320k", "Direct 320 kbps AAC streams via encrypted CDN"),
    YOUTUBE("YouTube Engine", "On-device NewPipe high-bitrate audio & HD video"),
    MONOCHROME("Monochrome Hi-Fi", "Lossless FLAC & high-bitrate audio nodes"),
    PIPED("SoundCloud / Piped", "SoundCloud direct & federated proxy fallback")
}

enum class AudioQualityPreference(val label: String) {
    HIGH("320k MP3 / AAC"),
    LOSSLESS("Hi-Fi FLAC / 320k"),
    BALANCED("192k Balanced")
}

enum class ChartRegion(val code: String, val label: String) {
    US("us", "Global / US"),
    GB("gb", "UK"),
    IN("in", "India"),
    JP("jp", "Japan")
}

sealed class DownloadProgress {
    data object Idle : DownloadProgress()
    data class Downloading(val percent: Int, val stage: String = "Downloading") : DownloadProgress()
    data class Completed(val localPath: String, val fileSizeBytes: Long) : DownloadProgress()
    data class Failed(val message: String) : DownloadProgress()
}
