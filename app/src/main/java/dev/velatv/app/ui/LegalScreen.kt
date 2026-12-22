package dev.velatv.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** Legal documents bundled in `assets/legal/` and also published under `docs/legal/`. */
enum class LegalDocument(val label: String, val assetPath: String) {
    PRIVACY("Privacy Policy", "legal/privacy-policy.md"),
    TERMS("Terms & Conditions", "legal/terms-and-conditions.md"),
}

/**
 * Shows the Privacy Policy and the Terms & Conditions natively (no WebView, no network) so the
 * documents are always readable inside the app, including on Android TV with a remote.
 */
@Composable
fun LegalScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var document by remember { mutableStateOf(LegalDocument.PRIVACY) }
    // A separate scroll state per document so switching chips always starts at the top.
    val listState = remember(document) { LazyListState() }
    val blocks = remember(document) {
        runCatching {
            context.assets.open(document.assetPath).bufferedReader().use { it.readText() }
        }.map { LegalMarkdown.parse(it) }
            .getOrElse { listOf(LegalBlock.Paragraph("This document could not be loaded.")) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onBack) { Text("Back") }
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Legal",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LegalDocument.entries.forEach { entry ->
                FilterChip(
                    selected = document == entry,
                    onClick = { document = entry },
                    label = { Text(entry.label) },
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .widthIn(max = 860.dp)
                    .fillMaxHeight(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(blocks) { _, block ->
                    when (block) {
                        is LegalBlock.Heading -> Text(
                            text = inlineMarkdown(block.text),
                            style = when (block.level) {
                                1 -> MaterialTheme.typography.headlineSmall
                                2 -> MaterialTheme.typography.titleMedium
                                else -> MaterialTheme.typography.titleSmall
                            },
                            fontWeight = FontWeight.Bold,
                            color = if (block.level == 1) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(top = if (block.level == 1) 8.dp else 6.dp),
                        )

                        is LegalBlock.Bullet -> Row(Modifier.fillMaxWidth()) {
                            Text(
                                text = "•",
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(18.dp),
                            )
                            Text(
                                text = inlineMarkdown(block.text),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }

                        is LegalBlock.Paragraph -> Text(
                            text = inlineMarkdown(block.text),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        LegalBlock.Divider -> HorizontalDivider(
                            modifier = Modifier.padding(vertical = 8.dp),
                            color = MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
    }
}

private val INLINE_TOKEN = Regex(
    """\*\*(.+?)\*\*|`([^`]+)`|\[([^\]]+)]\((https?://[^\s)]+)\)|\*([^*\s][^*]*?)\*""",
)

/** Renders the inline Markdown used in the legal documents: bold, code, links and italics. */
@Composable
private fun inlineMarkdown(text: String): AnnotatedString {
    val strongColor = MaterialTheme.colorScheme.onBackground
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
            textDecoration = TextDecoration.Underline,
        ),
    )
    return buildAnnotatedString {
        var index = 0
        for (match in INLINE_TOKEN.findAll(text)) {
            if (match.range.first > index) append(text.substring(index, match.range.first))
            val boldText = match.groups[1]?.value
            val codeText = match.groups[2]?.value
            val linkLabel = match.groups[3]?.value
            val linkUrl = match.groups[4]?.value
            val italicText = match.groups[5]?.value
            when {
                boldText != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = strongColor)) {
                    append(boldText)
                }

                codeText != null -> withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = codeBackground,
                        color = strongColor,
                    ),
                ) { append(codeText) }

                linkLabel != null && linkUrl != null -> withLink(LinkAnnotation.Url(linkUrl, linkStyles)) {
                    append(linkLabel)
                }

                italicText != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(italicText)
                }
            }
            index = match.range.last + 1
        }
        if (index < text.length) append(text.substring(index))
    }
}
