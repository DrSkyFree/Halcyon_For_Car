package com.ella.music.data

/**
 * 车机版固定网格列数。
 *
 * 车机屏幕尺寸差异很大，但「让用户自己改列数」在车上没有意义：
 * 改多了封面被裁切、改少了又要横向反复滑动。横屏 Android 车机一律
 * 使用下列固定值，相关设置项已在 0.2.33 随「分类网格列数」一起下线。
 */
internal object LibrarySettingsDefaults {
    /** 专辑 / 流派 / 年份等分类页的大卡片网格列数。 */
    const val CategoryGridColumns = 5

    /** 曲库歌曲网格的列数。 */
    const val CarGridColumns = 5
}
