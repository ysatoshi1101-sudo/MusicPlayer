package com.example.musicplayer

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

// ImageLoaderFactoryを実装すると、アプリ全体の画像読み込み(Coil)の設定をここで1回だけ決められる。
// ImageView.load()もCompose(AsyncImage)も、ここで作ったImageLoaderを自動的に使う
class MusicPlayerApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        val mode = runBlocking { ThemePreferences(this@MusicPlayerApplication).themeMode.first() }
        applyNightMode(mode)
    }

    // 横長アルバムアートの黒帯除去(AlbumArtTransformation.kt)を全画面共通で有効にする
    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components { add(AlbumArtInterceptor()) }
            .build()
    }
}
