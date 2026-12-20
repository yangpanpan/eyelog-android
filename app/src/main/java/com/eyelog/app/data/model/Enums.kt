package com.eyelog.app.data.model

enum class EyeUsageLevel(val label: String, val shortLabel: String, val isHeavy: Boolean) {
    UNDER_4H("<4小时", "<4h", false),
    HOURS_4_TO_8("4-8小时", "4-8h", false),
    HOURS_8_TO_12("8-12小时", "8-12h", true),
    OVER_12H(">12小时", ">12h", true);

    companion object {
        fun fromName(name: String?): EyeUsageLevel? =
            entries.firstOrNull { it.name == name }
    }
}

enum class AllergyFeeling(val label: String) {
    SUSPECTED("疑似过敏"),
    NOT_ALLERGY("非过敏");

    companion object {
        fun fromName(name: String?): AllergyFeeling? =
            entries.firstOrNull { it.name == name }
    }
}

enum class CustomFieldType(val label: String, val description: String) {
    BOOLEAN("开关 (是/否)", "适合记录如：戴隐形眼镜、开空调、吃辛辣"),
    COUNTER("计数 (+1/-1)", "适合记录如：滴眼药水次数、喝咖啡杯数"),
    CHOICE("单选档位", "适合记录如：空气干燥度（正常/偏干/很干）");

    companion object {
        fun fromName(name: String?): CustomFieldType =
            entries.firstOrNull { it.name == name } ?: BOOLEAN
    }
}

object SeverityLabels {
    fun label(level: Int): String = when (level.coerceIn(0, 3)) {
        0 -> "无"
        1 -> "轻微"
        2 -> "明显"
        else -> "严重"
    }
}
