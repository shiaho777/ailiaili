package app.ailiaili.core.network

/** DASH 视频流的可播性探测输入：档位、编码串、分辨率。 */
internal data class StreamProbe(
    val qn: Int,
    val codecs: String,
    val width: Int,
    val height: Int,
)

internal expect fun unsupportedStreams(streams: List<StreamProbe>): Set<StreamProbe>

internal expect val usesLibVlc: Boolean
