package com.eyelog.app.domain

import com.eyelog.app.data.db.CustomFieldEntity
import com.eyelog.app.data.model.CustomFieldType
import com.eyelog.app.data.model.EyeUsageLevel
import java.util.Locale
import kotlin.math.abs

data class TriggerInsight(
    val title: String,
    val badDaySummary: String,
    val normalDaySummary: String,
    val badRatioOrNorm: Float,
    val normalRatioOrNorm: Float,
    val impactScore: Double,
    val sampleNote: String
)

data class TriggerAnalysisReport(
    val threshold: Int,
    val badDayCount: Int,
    val normalDayCount: Int,
    val insights: List<TriggerInsight>
)

object TriggerAnalyzer {

    /**
     * 判断入睡时间是否属于熬夜（00:00 ~ 05:59）。
     */
    fun isLateSleep(timeStr: String?): Boolean? {
        if (timeStr.isNullOrBlank()) return null
        val parts = timeStr.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull() ?: return null
        return hour in 0..5
    }

    fun analyze(
        records: List<DayRecord>,
        customFields: List<CustomFieldEntity>,
        severityThreshold: Int = 2
    ): TriggerAnalysisReport {
        val validRecords = records.filter { it.hasAnyData }
        val badDays = validRecords.filter { it.maxSeverity >= severityThreshold }
        val normalDays = validRecords.filter { it.maxSeverity < severityThreshold }

        if (badDays.isEmpty() || normalDays.isEmpty()) {
            return TriggerAnalysisReport(
                threshold = severityThreshold,
                badDayCount = badDays.size,
                normalDayCount = normalDays.size,
                insights = emptyList()
            )
        }

        val insights = mutableListOf<TriggerInsight>()

        // 1. 昨晚 00:00 后入睡
        buildRateInsight(
            title = "昨晚 00:00 后入睡",
            badDays = badDays,
            normalDays = normalDays,
            extractor = { isLateSleep(it.dailyLife?.lastNightSleepTime) }
        )?.let { insights.add(it) }

        // 2. 高强度用眼 (>= 8 小时)
        buildRateInsight(
            title = "用眼时长 ≥ 8小时",
            badDays = badDays,
            normalDays = normalDays,
            extractor = { record ->
                EyeUsageLevel.fromName(record.dailyLife?.eyeUsageLevel)?.isHeavy
            }
        )?.let { insights.add(it) }

        // 3. 用眼休息次数（均值对比）
        buildAverageInsight(
            title = "用眼休息次数",
            unit = "次",
            badDays = badDays,
            normalDays = normalDays,
            extractor = { it.dailyLife?.restCount?.toDouble() }
        )?.let { insights.add(it) }

        // 4. 吃抗过敏药
        buildRateInsight(
            title = "吃抗过敏药",
            badDays = badDays,
            normalDays = normalDays,
            extractor = { it.dailyLife?.tookAntihistamine }
        )?.let { insights.add(it) }

        // 5. 自定义状态
        for (field in customFields) {
            when (field.fieldType) {
                CustomFieldType.BOOLEAN -> {
                    buildRateInsight(
                        title = field.name,
                        badDays = badDays,
                        normalDays = normalDays,
                        extractor = { it.customValues[field.id]?.boolValue }
                    )?.let { insights.add(it) }
                }
                CustomFieldType.COUNTER -> {
                    buildAverageInsight(
                        title = field.name,
                        unit = "次",
                        badDays = badDays,
                        normalDays = normalDays,
                        extractor = { it.customValues[field.id]?.intValue?.toDouble() }
                    )?.let { insights.add(it) }
                }
                CustomFieldType.CHOICE -> {
                    val options = field.options
                    var bestChoiceInsight: TriggerInsight? = null
                    for (option in options) {
                        val candidate = buildRateInsight(
                            title = "${field.name}：$option",
                            badDays = badDays,
                            normalDays = normalDays,
                            extractor = { record ->
                                val v = record.customValues[field.id]?.choiceValue
                                if (v == null) null else v == option
                            }
                        )
                        if (candidate != null && (bestChoiceInsight == null || candidate.impactScore > bestChoiceInsight.impactScore)) {
                            bestChoiceInsight = candidate
                        }
                    }
                    bestChoiceInsight?.let { insights.add(it) }
                }
            }
        }

        return TriggerAnalysisReport(
            threshold = severityThreshold,
            badDayCount = badDays.size,
            normalDayCount = normalDays.size,
            insights = insights.sortedByDescending { it.impactScore }
        )
    }

    private fun buildRateInsight(
        title: String,
        badDays: List<DayRecord>,
        normalDays: List<DayRecord>,
        extractor: (DayRecord) -> Boolean?
    ): TriggerInsight? {
        val badVals = badDays.mapNotNull(extractor)
        val normalVals = normalDays.mapNotNull(extractor)
        if (badVals.isEmpty() || normalVals.isEmpty()) return null

        val badRate = badVals.count { it }.toDouble() / badVals.size
        val normalRate = normalVals.count { it }.toDouble() / normalVals.size
        val diff = abs(badRate - normalRate)

        return TriggerInsight(
            title = title,
            badDaySummary = String.format(Locale.US, "%.0f%%", badRate * 100),
            normalDaySummary = String.format(Locale.US, "%.0f%%", normalRate * 100),
            badRatioOrNorm = badRate.toFloat(),
            normalRatioOrNorm = normalRate.toFloat(),
            impactScore = diff,
            sampleNote = "不适日 ${badVals.size} 天 / 正常日 ${normalVals.size} 天有记录"
        )
    }

    private fun buildAverageInsight(
        title: String,
        unit: String,
        badDays: List<DayRecord>,
        normalDays: List<DayRecord>,
        extractor: (DayRecord) -> Double?
    ): TriggerInsight? {
        val badVals = badDays.mapNotNull(extractor)
        val normalVals = normalDays.mapNotNull(extractor)
        if (badVals.isEmpty() || normalVals.isEmpty()) return null

        val badAvg = badVals.average()
        val normalAvg = normalVals.average()
        val maxVal = maxOf(badAvg, normalAvg, 1.0)
        val impact = abs(badAvg - normalAvg) / maxVal

        return TriggerInsight(
            title = title,
            badDaySummary = String.format(Locale.US, "均 %.1f %s", badAvg, unit),
            normalDaySummary = String.format(Locale.US, "均 %.1f %s", normalAvg, unit),
            badRatioOrNorm = (badAvg / maxVal).toFloat().coerceIn(0f, 1f),
            normalRatioOrNorm = (normalAvg / maxVal).toFloat().coerceIn(0f, 1f),
            impactScore = impact,
            sampleNote = "不适日 ${badVals.size} 天 / 正常日 ${normalVals.size} 天有记录"
        )
    }
}
