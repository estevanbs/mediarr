package com.mediarr.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory

class MediarrApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.crashReporter.install()
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .okHttpClient { container.currentHttpClient() }
            .crossfade(true)
            .build()
    }
}
