package app.rlive.mumbai.core.di

import android.content.Context
import app.rlive.mumbai.data.local.PreferencesStore
import app.rlive.mumbai.data.local.RLiveDatabase
import app.rlive.mumbai.data.local.TransitAssetLoader
import app.rlive.mumbai.data.remote.CommunityTrackingBackend
import app.rlive.mumbai.data.remote.NetworkMonitor
import app.rlive.mumbai.data.remote.TransitNetworkClient
import app.rlive.mumbai.data.repository.TransitRepository
import app.rlive.mumbai.data.tracking.HybridTrackingEngine

class AppContainer(context: Context) {
    val database = RLiveDatabase.getInstance(context)
    val preferencesStore = PreferencesStore(context)
    val assetLoader = TransitAssetLoader(context)
    val networkClient = TransitNetworkClient()
    val communityBackend = CommunityTrackingBackend()
    val networkMonitor = NetworkMonitor(context)
    val trackingEngine = HybridTrackingEngine(context)
    val repository = TransitRepository(
        db = database,
        assetLoader = assetLoader,
        prefs = preferencesStore,
        networkClient = networkClient,
        communityBackend = communityBackend
    )
}
