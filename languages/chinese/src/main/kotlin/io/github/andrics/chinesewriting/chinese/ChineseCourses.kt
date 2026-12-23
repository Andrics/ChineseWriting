package io.github.andrics.chinesewriting.chinese

import io.github.andrics.chinesewriting.core.model.Course
import io.github.andrics.chinesewriting.core.model.CourseLevel
import io.github.andrics.chinesewriting.core.model.CourseUnit

internal object ChineseCourses {
    private const val UNIT_SIZE = 10

    /** Characters with few strokes, grouped by topic, for people who have never written Chinese. */
    private val FIRST_STEPS = listOf(
        "Numbers" to "一二三十八六七九五四",
        "People and size" to "人大天太小少女子儿个",
        "Nature" to "日月木水火山土石田雨",
        "The body" to "口目耳手足心头牙毛力",
        "Places and directions" to "上下中左右东西门里外",
        "Everyday life" to "王工厂车书刀衣米饭茶",
        "Animals" to "牛马羊鸟鱼虫犬贝龙虎",
        "First words" to "你我他她好们是不有在",
        "Characters from parts" to "明林森从众休看男安家",
    )

    fun build(rows: Sequence<String>): List<Course> {
        val hsk = rows.filter { it.isNotEmpty() }
            .map { it.split('\t') }
            .groupBy({ it[0] }, { it[1].toInt() to it[2].symbols() })
        return listOf(
            Course(
                id = "first",
                title = "First steps",
                description = "Simple characters that teach the basic strokes",
                levels = listOf(
                    CourseLevel(
                        id = "first-1",
                        title = "First steps",
                        units = FIRST_STEPS.mapIndexed { index, (title, symbols) ->
                            CourseUnit("first-1-${index + 1}", title, symbols.symbols())
                        },
                    ),
                ),
            ),
            Course(
                id = "hsk3",
                title = "HSK 3.0",
                description = "The current exam, with the 2026 word list",
                levels = levels("hsk3", hsk.getValue("hsk3")),
            ),
            Course(
                id = "hsk2",
                title = "HSK 2.0",
                description = "The earlier exam with six levels",
                levels = levels("hsk2", hsk.getValue("hsk2")),
            ),
        )
    }

    private fun levels(course: String, levels: List<Pair<Int, List<String>>>) = levels.map { (level, symbols) ->
        CourseLevel(
            id = "$course-$level",
            title = if (level == 7) "Level 7–9" else "Level $level",
            units = symbols.chunked(UNIT_SIZE).mapIndexed { index, chunk ->
                CourseUnit("$course-$level-${index + 1}", "Lesson ${index + 1}", chunk)
            },
        )
    }
}
