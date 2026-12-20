package com.example.musicplayer

// 一覧から曲を選んで再生するときの、再生キューの並び順を決める(各画面から共通で使う)。
// 選んだ曲から一覧の最後まで並べ、そのあとに「選んだ曲より前の曲」を続ける。
// 例: 1〜10曲目のうち5曲目を選ぶと、5,6,7,8,9,10,1,2,3,4 の順になり、全曲が1回ずつ再生される。
// 並び順の方針を変えたくなったときは、この関数だけを直せばよい
fun List<Song>.rotatedFrom(startIndex: Int): List<Song> {
    if (startIndex <= 0 || startIndex >= size) return this
    return drop(startIndex) + take(startIndex)
}
