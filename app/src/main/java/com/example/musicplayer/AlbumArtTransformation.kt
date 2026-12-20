package com.example.musicplayer

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import coil.intercept.Interceptor
import coil.request.ImageResult
import coil.size.Size
import coil.transform.Transformation
import kotlin.math.max
import kotlin.math.min

// YouTubeのサムネイルなどの横長画像には、上下・左右に真っ黒な帯(レターボックス/ピラーボックス)が
// 画像そのものに焼き込まれていることがある。その黒帯を表示の直前に切り取る。
// 元の画像ファイルは書き換えない(表示するときだけの変換)ので、既存の曲もそのまま効く。
// 正方形に近い普通のジャケット(横幅が高さの1.2倍未満)は何もしない
class LetterboxTrimTransformation : Transformation {

    // 変換の中身を変えたときは、古いキャッシュを使わないよう末尾の番号を上げる
    override val cacheKey: String = "LetterboxTrimTransformation_v2"

    override suspend fun transform(input: Bitmap, size: Size): Bitmap {
        val w = input.width
        val h = input.height
        if (w < h * MIN_LANDSCAPE_RATIO) return input

        // ハードウェアビットマップは1ピクセルずつ読めないため、念のため通常の形式にコピーする
        val src = if (input.config == Bitmap.Config.HARDWARE) {
            input.copy(Bitmap.Config.ARGB_8888, false) ?: return input
        } else {
            input
        }

        // 上下・左右それぞれ、端から何行(何列)連続で真っ黒かを数える
        val maxRows = (h * MAX_BAR_FRACTION).toInt()
        val maxColumns = (w * MAX_BAR_FRACTION).toInt()
        val top = countDarkRows(src, fromTop = true, maxRows = maxRows)
        val bottom = countDarkRows(src, fromTop = false, maxRows = maxRows)
        val left = countDarkColumns(src, fromLeft = true, maxColumns = maxColumns)
        val right = countDarkColumns(src, fromLeft = false, maxColumns = maxColumns)

        // 黒帯は左右(上下)で同じ太さのことが多いので、両側に共通する分だけを両側から切り取る。
        // 片側だけ暗い場合は、暗い画像の一部を黒帯と誤検出した可能性があるので切り取らない
        val trimY = barToTrim(min(top, bottom), h)
        val trimX = barToTrim(min(left, right), w)
        if (trimX == 0 && trimY == 0) return input

        // 中身が小さくなりすぎる場合は、暗い画像を黒帯と誤検出したとみなして何もしない
        val contentWidth = w - 2 * trimX
        val contentHeight = h - 2 * trimY
        if (contentWidth < w * MIN_CONTENT_FRACTION || contentHeight < h * MIN_CONTENT_FRACTION) return input

        return Bitmap.createBitmap(src, trimX, trimY, contentWidth, contentHeight)
    }

    // 数えた黒帯の太さ(bar)から、実際に切り取る量を決める。
    // ごく薄い暗い縁は黒帯とみなさず、黒帯のときは、境目のにじみを避けるための余裕を足す
    private fun barToTrim(bar: Int, length: Int): Int {
        val minBar = max(2, (length * MIN_BAR_FRACTION).toInt())
        if (bar < minBar) return 0
        return bar + max(2, (length * EDGE_MARGIN_FRACTION).toInt())
    }

    // 上(または下)から何行連続で真っ黒かを数える
    private fun countDarkRows(bitmap: Bitmap, fromTop: Boolean, maxRows: Int): Int {
        val h = bitmap.height
        var count = 0
        while (count < maxRows) {
            val y = if (fromTop) count else h - 1 - count
            if (!isDarkRow(bitmap, y)) break
            count++
        }
        return count
    }

    // 左(または右)から何列連続で真っ黒かを数える
    private fun countDarkColumns(bitmap: Bitmap, fromLeft: Boolean, maxColumns: Int): Int {
        val w = bitmap.width
        var count = 0
        while (count < maxColumns) {
            val x = if (fromLeft) count else w - 1 - count
            if (!isDarkColumn(bitmap, x)) break
            count++
        }
        return count
    }

    // 1行を等間隔にサンプリングして、すべて暗ければ黒帯の行とみなす
    private fun isDarkRow(bitmap: Bitmap, y: Int): Boolean {
        val w = bitmap.width
        val step = max(1, w / SAMPLES_PER_LINE)
        var x = 0
        while (x < w) {
            if (!isDark(bitmap.getPixel(x, y))) return false
            x += step
        }
        return true
    }

    // 1列を等間隔にサンプリングして、すべて暗ければ黒帯の列とみなす
    private fun isDarkColumn(bitmap: Bitmap, x: Int): Boolean {
        val h = bitmap.height
        val step = max(1, h / SAMPLES_PER_LINE)
        var y = 0
        while (y < h) {
            if (!isDark(bitmap.getPixel(x, y))) return false
            y += step
        }
        return true
    }

    private fun isDark(pixel: Int): Boolean {
        val brightness = (Color.red(pixel) + Color.green(pixel) + Color.blue(pixel)) / 3
        return brightness <= DARK_THRESHOLD
    }

    private companion object {
        const val MIN_LANDSCAPE_RATIO = 1.2f    // これ以上の横長画像だけを対象にする
        const val MAX_BAR_FRACTION = 0.40f      // 黒帯は、片側で縦(横)の40%までとみなす
        const val MIN_BAR_FRACTION = 0.03f      // 3%未満の暗い縁は黒帯とみなさない
        const val MIN_CONTENT_FRACTION = 0.30f  // 黒帯を除いた中身が縦横とも30%未満なら除去しない
        const val SAMPLES_PER_LINE = 32         // 1行(1列)につき調べる点の数
        const val DARK_THRESHOLD = 20           // 明るさ(0〜255)がこれ以下なら「暗い」
        const val EDGE_MARGIN_FRACTION = 0.012f // 境目のにじみを避けるための余分な切り取り(画像サイズに対する割合)
    }
}

// このアプリが保存したアルバムアート(filesDir内のalbum_art / album_art_manual)を読み込むときだけ、
// 上の黒帯除去を自動でかける。ユーザーが選んだ背景写真やプレイリストカバーなど、他の画像には触れない。
// MusicPlayerApplicationで画像読み込み(Coil)に登録するため、ImageView.load()も
// Compose(AsyncImage)も、各画面のコードを変えずにまとめて効く
class AlbumArtInterceptor : Interceptor {

    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val path = (request.data as? Uri)?.path
        if (path != null && path.contains("/album_art")) {
            val trimmed = request.newBuilder()
                .transformations(LetterboxTrimTransformation())
                .build()
            return chain.proceed(trimmed)
        }
        return chain.proceed(request)
    }
}
