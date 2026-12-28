package com.enternalrev.cyrozen

import android.app.Application
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.enternalrev.cyrozen.core.network.CyrozenHttp

class CyrozenApp : Application(), SingletonImageLoader.Factory {
    override fun newImageLoader(context: android.content.Context): ImageLoader {
        return ImageLoader.Builder(context)
            .components {
                add(OkHttpNetworkFetcherFactory(callFactory = { CyrozenHttp.client }))
            }
            .build()
    }
}
