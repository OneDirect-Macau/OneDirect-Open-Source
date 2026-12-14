package io.onedirect.kit.cluster

enum class TransitKind {
    BUS,
    LRT,
}

sealed interface ClusterMarkerPresentation {
    val memberCount: Int

    data class Single(
        val kind: TransitKind,
    ) : ClusterMarkerPresentation {
        override val memberCount: Int = 1
    }

    data class BusStopCount(
        val count: Int,
        val label: String,
    ) : ClusterMarkerPresentation {
        override val memberCount: Int = count
    }

    data class TransitIcon(
        val kind: TransitKind,
        val count: Int,
    ) : ClusterMarkerPresentation {
        override val memberCount: Int = count
    }
}

data class ClusterPresentationConfig(
    val showBusStopCountLabel: Boolean = true,
    val mixedClusterIcon: TransitKind = TransitKind.LRT,
)

class ClusterMarkerPresenter(
    private val config: ClusterPresentationConfig = ClusterPresentationConfig(),
) {
    fun <T> present(
        cluster: StationCluster<T>,
        kindOf: (T) -> TransitKind,
    ): ClusterMarkerPresentation {
        require(cluster.items.isNotEmpty()) { "Cluster must contain at least one station" }
        val kinds = cluster.items.map(kindOf).toSet()
        val count = cluster.items.size
        if (count == 1) return ClusterMarkerPresentation.Single(kinds.single())

        if (kinds == setOf(TransitKind.BUS) && config.showBusStopCountLabel) {
            return ClusterMarkerPresentation.BusStopCount(
                count = count,
                label = busClusterDescription(count),
            )
        }
        val iconKind = when {
            kinds.size > 1 -> config.mixedClusterIcon
            kinds.single() == TransitKind.LRT -> TransitKind.LRT
            else -> TransitKind.BUS
        }
        return ClusterMarkerPresentation.TransitIcon(
            kind = iconKind,
            count = count,
        )
    }
}

fun busClusterDescription(count: Int): String {
    require(count >= 2) { "A cluster label requires at least two stops" }
    return "${count}個巴士站牌"
}

fun busClusterBadgeText(count: Int): String {
    require(count >= 1) { "A cluster badge requires at least one stop" }
    return if (count > 99) "99+" else count.toString()
}
