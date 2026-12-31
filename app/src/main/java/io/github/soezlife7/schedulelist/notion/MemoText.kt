package io.github.soezlife7.schedulelist.notion

/** 메모 본문의 노션 블록 하나를 글로 나타낸 것 */
class MemoBlock(
    val id: String,
    val text: String,
    /** 사진, 표, 숨은 링크처럼 글로 다시 만들 수 없는 내용이 있으면 true. 앱에서 지우지 않는다. */
    val onlyInNotion: Boolean,
)

/** 앱에서 고친 한 줄을 노션 블록으로 바꾼 것 */
data class MemoLine(val type: String, val text: String, val checked: Boolean? = null)

const val DIVIDER_TEXT = "―――"

private val Numbered = Regex("""^\d{1,2}\. """)

/** 본문을 보여줄 때 붙인 표시를 거꾸로 읽는다. */
fun parseMemoLine(line: String): MemoLine = when {
    line == DIVIDER_TEXT -> MemoLine("divider", "")
    line.startsWith("• ") -> MemoLine("bulleted_list_item", line.drop(2))
    line.startsWith("☐ ") -> MemoLine("to_do", line.drop(2), checked = false)
    line.startsWith("☑ ") -> MemoLine("to_do", line.drop(2), checked = true)
    Numbered.containsMatchIn(line) -> MemoLine("numbered_list_item", line.replaceFirst(Numbered, ""))
    else -> MemoLine("paragraph", line)
}

/**
 * 고친 글에 그대로 남아 있는 블록을 찾는다. 결과는 줄 번호에서 블록 번호로 가는 짝이다.
 * 남은 블록은 건드리지 않아야 글꼴, 사진, 안쪽 내용이 사라지지 않는다. 줄이 가장 많이 남는 짝을 고른다.
 */
fun keptBlocks(blocks: List<String>, lines: List<String>): Map<Int, Int> {
    val blockLines = blocks.map { it.lines() }
    fun matches(block: Int, line: Int): Boolean {
        val wanted = blockLines[block]
        return line + wanted.size <= lines.size && wanted.indices.all { wanted[it] == lines[line + it] }
    }
    val best = Array(blocks.size + 1) { IntArray(lines.size + 1) }
    for (b in blocks.indices.reversed()) {
        for (l in lines.indices.reversed()) {
            val skip = maxOf(best[b + 1][l], best[b][l + 1])
            val size = blockLines[b].size
            best[b][l] = if (matches(b, l)) maxOf(skip, size + best[b + 1][l + size]) else skip
        }
    }
    val kept = mutableMapOf<Int, Int>()
    var b = 0
    var l = 0
    while (b < blocks.size && l < lines.size) {
        val size = blockLines[b].size
        when {
            matches(b, l) && best[b][l] == size + best[b + 1][l + size] -> {
                kept[l] = b
                l += size
                b++
            }
            best[b][l] == best[b + 1][l] -> b++
            else -> l++
        }
    }
    return kept
}
