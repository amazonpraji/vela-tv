package dev.velatv.app.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LegalMarkdownTest {

    @Test
    fun parsesHeadingsByLevel() {
        val blocks = LegalMarkdown.parse("# Title\n\n## Section\n\n### Sub-section\n#### Detail")
        assertEquals(
            listOf(
                LegalBlock.Heading(1, "Title"),
                LegalBlock.Heading(2, "Section"),
                LegalBlock.Heading(3, "Sub-section"),
                LegalBlock.Heading(4, "Detail"),
            ),
            blocks,
        )
    }

    @Test
    fun parsesBulletsAndDividers() {
        val blocks = LegalMarkdown.parse("Intro\n\n- first item\n- second item\n\n* * *\n\nOutro")
        assertEquals(
            listOf(
                LegalBlock.Paragraph("Intro"),
                LegalBlock.Bullet("first item"),
                LegalBlock.Bullet("second item"),
                LegalBlock.Divider,
                LegalBlock.Paragraph("Outro"),
            ),
            blocks,
        )
    }

    @Test
    fun joinsSoftWrappedLinesIntoOneParagraph() {
        val blocks = LegalMarkdown.parse("first line\nsecond line\n\nnext paragraph")
        assertEquals(
            listOf(
                LegalBlock.Paragraph("first line second line"),
                LegalBlock.Paragraph("next paragraph"),
            ),
            blocks,
        )
    }

    @Test
    fun keepsInlineMarkdownForTheRenderer() {
        val blocks = LegalMarkdown.parse("- **Bold** and `code` and [link](https://example.com) and *italic*")
        assertEquals(
            listOf(LegalBlock.Bullet("**Bold** and `code` and [link](https://example.com) and *italic*")),
            blocks,
        )
    }

    @Test
    fun bundledPrivacyPolicyContainsGeneratorPolicyAndAppAddendum() {
        val blocks = LegalMarkdown.parse(readAsset("privacy-policy.md"))
        assertTrue(LegalBlock.Heading(1, "Privacy Policy") in blocks)
        assertTrue(LegalBlock.Heading(1, "Additional Disclosures for Vela TV") in blocks)
        assertTrue(LegalBlock.Heading(2, "Information stored only on your device") in blocks)
        assertTrue(blocks.any { it is LegalBlock.Bullet && it.text.contains("ACCESS_LOCAL_NETWORK") })
        assertTrue(blocks.any { it is LegalBlock.Paragraph && it.text.contains("operated by netrostack") })
        assertTrue(blocks.any { it is LegalBlock.Paragraph && it.text.contains("contact@netrostack.com") })
        assertTrue(blocks.none { it is LegalBlock.Paragraph && it.text.startsWith("{{") })
    }

    @Test
    fun bundledTermsContainGeneratorTermsAndAppAddendum() {
        val blocks = LegalMarkdown.parse(readAsset("terms-and-conditions.md"))
        assertTrue(LegalBlock.Heading(1, "Terms & Conditions") in blocks)
        assertTrue(LegalBlock.Heading(1, "Additional Terms for Vela TV") in blocks)
        assertTrue(LegalBlock.Heading(2, "Vela TV is a player only") in blocks)
        assertTrue(blocks.any { it is LegalBlock.Paragraph && it.text.contains("no in-app purchases") })
    }

    private fun readAsset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/legal/$name"),
            File("app/src/main/assets/legal/$name"),
        )
        val file = candidates.firstOrNull { it.isFile }
            ?: error("Bundled legal asset not found in ${candidates.map { it.absolutePath }}")
        return file.readText()
    }
}
