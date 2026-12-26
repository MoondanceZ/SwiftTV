package app.swifttv.player

/** Manual navigation follows the inspector order, independent of the playback queue. */
object RouteSelection {
    fun step(sources: List<Entry>, activeUrl: String?, forward: Boolean): Entry? {
        if (sources.size < 2) return null
        val index = sources.indexOfFirst { it.url == activeUrl }
        if (index < 0) return if (forward) sources.first() else sources.last()
        val delta = if (forward) 1 else -1
        return sources[(index + delta + sources.size) % sources.size]
    }

    fun label(sources: List<Entry>, source: Entry): String {
        val index = sources.indexOfFirst { it.url == source.url }
        val kind = SourceRoutes.label(source)
        return if (sources.size < 2 || index < 0) kind
            else "${kind.removeSuffix(" 线路")} 线路 ${index + 1}/${sources.size}"
    }

    fun remembered(channel: Channel, state: CatalogState, now: Long): Entry? {
        val saved = state.preferredSourceIds[channel.id] ?: return null
        if ((state.stats[saved]?.cooldownUntil ?: 0L) > now) return null
        return channel.sources.firstOrNull { sourceId(it.url) == saved }
    }
}
