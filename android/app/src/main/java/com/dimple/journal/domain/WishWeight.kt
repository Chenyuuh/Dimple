package com.dimple.journal.domain

import com.dimple.journal.data.Wish
import kotlin.math.max

/**
 * 愿望圆的「重量」：许得越多越大，被钉住的额外加一截。
 * 最近许过的会有一点加温，但不足以盖过次数。
 */
object WishWeight {

    val tints = 5

    fun score(wish: Wish, now: Long = Clock.now()): Float {
        var s = 1f + (wish.count.coerceAtLeast(1) - 1) * 1.35f
        if (wish.pinned) s += 6f
        val daysSince = (now - wish.lastWishedAt).coerceAtLeast(0L) / 86_400_000f
        val warmth = (1f - (daysSince / 10f).coerceIn(0f, 1f)) * 1.2f
        return s + warmth
    }

    /** 居中五枚的排序：钉住 > 许愿次数 > 最近许愿 > 创建顺序。 */
    fun rankComparator(now: Long = Clock.now()): Comparator<Wish> =
        compareByDescending<Wish> { it.pinned }
            .thenByDescending { it.count }
            .thenByDescending { it.lastWishedAt }
            .thenBy { it.createdAt }

    fun mainWishes(wishes: List<Wish>, now: Long = Clock.now()): List<Wish> =
        wishes.sortedWith(rankComparator(now)).take(5)

    fun radiusScale(rank: Int): Float = when (rank) {
        0 -> 1.00f
        1 -> 0.90f
        2 -> 0.84f
        3 -> 0.78f
        else -> 0.73f
    }

    fun baseRadius(shortSide: Float): Float = max(58f, shortSide * 0.255f)
}
