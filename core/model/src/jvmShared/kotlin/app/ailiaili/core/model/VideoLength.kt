package app.ailiaili.core.model

enum class VideoLength(val label: String) {
    Any("不限时长"), Short("5 分钟内"), Medium("5–20 分钟"), Long("20 分钟以上");

    fun includes(seconds: Int) = when (this) {
        Any -> true
        Short -> seconds in 1..300
        Medium -> seconds in 301..1199
        Long -> seconds >= 1200
    }
}
