package app.ailiaili.core.network

internal actual fun unsupportedStreams(streams: List<StreamProbe>): Set<StreamProbe> =
    streams.filterTo(mutableSetOf()) { it.qn in app.ailiaili.core.model.unplayableQns }

internal actual val usesLibVlc: Boolean = true
