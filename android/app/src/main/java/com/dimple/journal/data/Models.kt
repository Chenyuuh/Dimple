package com.dimple.journal.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 每天一条元数据：当天抽到的是哪句鼓励。
 * 存下来而不是每次现算，是为了「换一句」之后重启还是那句。
 */
@Entity(tableName = "day_meta", indices = [Index(value = ["epochDay"], unique = true)])
data class DayMeta(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Long,
    val quoteIndex: Int,
    val quoteText: String,
    val createdAt: Long,
)

/** 一张照片。takenAt 是拍摄时间，epochDay 是它被记进 Dimple 的那一天。 */
@Entity(tableName = "photos", indices = [Index("epochDay"), Index("takenAt")])
data class Photo(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val epochDay: Long,
    val takenAt: Long,
    val path: String,
    val caption: String = "",
    val width: Int = 0,
    val height: Int = 0,
)

/** 时间轴上的留言。photoId 为空表示这条留言只属于当天，不挂在某张照片上。 */
@Entity(tableName = "notes", indices = [Index("photoId"), Index("epochDay")])
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val photoId: Long? = null,
    val epochDay: Long,
    val text: String,
    val createdAt: Long,
)

/** 一个愿望。count 是「许过几次」，pinned 是「手动把它放大」。 */
@Entity(tableName = "wishes")
data class Wish(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val text: String,
    val count: Int = 1,
    val pinned: Boolean = false,
    val achieved: Boolean = false,
    val tint: Int = 0,
    val createdAt: Long,
    val lastWishedAt: Long,
)
