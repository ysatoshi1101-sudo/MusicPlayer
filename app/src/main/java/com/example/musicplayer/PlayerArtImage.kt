package com.example.musicplayer

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.imageLoader
import coil.request.ImageRequest

// フル画面プレーヤーのアルバムアート表示。
// 正方形に近い画像は従来どおり枠いっぱいに切り抜いて表示する(contentScale)。
// 横長の画像(YouTubeのサムネイルなど)は、切り抜かずに全体を表示し、
// 正方形の枠に余った上下は「同じ画像をぼかして暗くしたもの」で埋める。
// どちらにするかは、読み込んだ画像の縦横比で自動的に決まる
@Composable
fun PlayerArtImage(
    model: Uri?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    onError: () -> Unit = {}
) {
    val context = LocalContext.current

    val painter = rememberAsyncImagePainter(
        model = model,
        imageLoader = context.imageLoader,
        contentScale = ContentScale.Fit,
        onError = { onError() }
    )

    // 読み込み前は大きさが「不明」で、その状態でwidthなどを読むとクラッシュする。
    // そのため、isSpecifiedで確認してから比較する(不明の間は「横長ではない」扱い)
    val imageSize = painter.intrinsicSize
    val isLandscape = imageSize.isSpecified && imageSize.width >= imageSize.height * LANDSCAPE_RATIO

    Box(modifier = modifier) {
        if (isLandscape) {
            // 背景: ごく小さいサイズで読み込んだ画像を枠いっぱいに引き伸ばすと、自然にぼける
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .size(BACKDROP_SIZE_PX)
                    .build(),
                contentDescription = null,
                modifier = Modifier.matchParentSize(),
                contentScale = ContentScale.Crop
            )
            // 前面の画像が目立つよう、背景を少し暗くする
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color.Black.copy(alpha = BACKDROP_DARKNESS))
            )
        }

        Image(
            painter = painter,
            contentDescription = contentDescription,
            modifier = Modifier.fillMaxSize(),
            contentScale = if (isLandscape) ContentScale.Fit else contentScale
        )
    }
}

private const val LANDSCAPE_RATIO = 1.2f
private const val BACKDROP_SIZE_PX = 12
private const val BACKDROP_DARKNESS = 0.5f
