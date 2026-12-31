package app.rlive.mumbai.data.remote

object FeedConfig {
    /**
     * Optional public metadata check against the community GTFS feed info file
     * (TracksideTransport/Mumbai-Suburban-Rail-GTFS). No private API keys or
     * unauthorized scrapers are embedded in RLive.
     */
    const val GTFS_FEED_INFO_URL =
        "https://raw.githubusercontent.com/TracksideTransport/Mumbai-Suburban-Rail-GTFS/main/gtfs/feed_info.txt"

    /**
     * Placeholder for an authorized GTFS-RT endpoint if/when Central Railway,
     * Western Railway, MMRDA, or MMRCL publish an open live-tracking feed.
     */
    const val AUTHORIZED_LIVE_GTFS_RT_URL = ""
}
