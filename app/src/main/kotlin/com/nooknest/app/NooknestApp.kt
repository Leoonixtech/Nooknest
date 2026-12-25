package com.nooknest.app

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.nooknest.app.data.LibraryRepository
import com.nooknest.app.data.SettingsRepository
import com.nooknest.app.download.DownloadCoordinator
import com.nooknest.app.engine.OkHttpDownloader
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.localization.ContentCountry
import org.schabi.newpipe.extractor.localization.Localization

class NooknestApp : Application(), SingletonImageLoader.Factory {

  lateinit var settings: SettingsRepository
    private set

  lateinit var library: LibraryRepository
    private set

  lateinit var downloads: DownloadCoordinator
    private set

  override fun onCreate() {
    super.onCreate()
    NewPipe.init(OkHttpDownloader, Localization.DEFAULT, ContentCountry.DEFAULT)
    settings = SettingsRepository(this)
    library = LibraryRepository(this)
    downloads = DownloadCoordinator(this, library)
  }

  override fun newImageLoader(context: PlatformContext): ImageLoader = ImageLoader.Builder(context)
    .components {
      add(OkHttpNetworkFetcherFactory(callFactory = { OkHttpDownloader.client }))
    }
    .build()
}
