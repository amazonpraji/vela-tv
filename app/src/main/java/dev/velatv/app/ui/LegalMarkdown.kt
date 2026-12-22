package dev.velatv.app.ui

/** Block-level elements of the small Markdown subset used by the bundled legal documents. */
sealed interface LegalBlock {
    data class Heading(val level: Int, val text: String) : LegalBlock
    data class Bullet(val text: String) : LegalBlock
    data class Paragraph(val text: String) : LegalBlock
    data object Divider : LegalBlock
}

/**
 * Parses the Markdown files under `assets/legal/` (headings, bullet lists, paragraphs and
 * horizontal rules). Inline styling is applied by the Compose layer in [LegalScreen].
 */
object LegalMarkdown {

    private val STAR_DIVIDER = Regex("""^(\*\s*){3,}$""")
    private val DASH_DIVIDER = Regex("""^(-\s*){3,}$""")

    fun parse(markdown: String): List<LegalBlock> {
        val blocks = mutableListOf<LegalBlock>()
        val paragraph = StringBuilder()

        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                blocks += LegalBlock.Paragraph(paragraph.toString())
                paragraph.clear()
            }
        }

        markdown.replace("\r\n", "\n").split('\n').forEach { rawLine ->
            val line = rawLine.trim()
            when {
                line.isEmpty() -> flushParagraph()

                STAR_DIVIDER.matches(line) || DASH_DIVIDER.matches(line) -> {
                    flushParagraph()
                    blocks += LegalBlock.Divider
                }

                line.startsWith("#") -> {
                    val level = line.takeWhile { it == '#' }.length
                    if (level in 1..4 && line.getOrNull(level) == ' ') {
                        flushParagraph()
                        blocks += LegalBlock.Heading(level, line.substring(level + 1).trim())
                    } else {
                        appendLine(paragraph, line)
                    }
                }

                line.startsWith("- ") || line.startsWith("* ") -> {
                    flushParagraph()
                    blocks += LegalBlock.Bullet(line.substring(2).trim())
                }

                else -> appendLine(paragraph, line)
            }
        }
        flushParagraph()
        return blocks
    }

    private fun appendLine(paragraph: StringBuilder, line: String) {
        if (paragraph.isNotEmpty()) paragraph.append(' ')
        paragraph.append(line)
    }
}
