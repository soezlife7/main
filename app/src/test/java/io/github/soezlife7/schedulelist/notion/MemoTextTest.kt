package io.github.soezlife7.schedulelist.notion

import org.junit.Assert.assertEquals
import org.junit.Test

class MemoTextTest {
    @Test
    fun `바뀌지 않은 블록만 그대로 둔다`() {
        // 가운데 한 줄을 고치고 끝에 한 줄을 더했다.
        assertEquals(mapOf(0 to 0, 2 to 2), keptBlocks(listOf("가", "나", "다"), listOf("가", "나나", "다", "라")))
        assertEquals(mapOf(0 to 1), keptBlocks(listOf("가", "나"), listOf("나")))
        assertEquals(emptyMap<Int, Int>(), keptBlocks(listOf("가"), emptyList()))
    }

    @Test
    fun `여러 줄 블록은 모든 줄이 같아야 남는다`() {
        assertEquals(mapOf(1 to 0), keptBlocks(listOf("가\n나", "다"), listOf("새 줄", "가", "나")))
        assertEquals(mapOf(2 to 1), keptBlocks(listOf("가\n나", "다"), listOf("가", "바뀜", "다")))
    }

    @Test
    fun `보여줄 때 붙인 표시를 거꾸로 읽는다`() {
        assertEquals(MemoLine("bulleted_list_item", "하나"), parseMemoLine("• 하나"))
        assertEquals(MemoLine("numbered_list_item", "둘"), parseMemoLine("2. 둘"))
        assertEquals(MemoLine("to_do", "셋", checked = true), parseMemoLine("☑ 셋"))
        assertEquals(MemoLine("divider", ""), parseMemoLine(DIVIDER_TEXT))
        assertEquals(MemoLine("paragraph", "2026. 계획"), parseMemoLine("2026. 계획"))
    }
}
