package com.vivi.browser.reader

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.text.HtmlCompat
import com.vivi.browser.design.ViviSpacing
import com.vivi.browser.design.readerTypography

@Composable
fun ReaderScreen(
    article: ArticleContent,
    sourceUrl: String,
    bodySizeSp: Float,
    onBack: () -> Unit,
    onFontSmaller: () -> Unit,
    onFontLarger: () -> Unit,
) {
    val typo = readerTypography(bodySizeSp)
    val plain = HtmlCompat.fromHtml(article.contentHtml, HtmlCompat.FROM_HTML_MODE_COMPACT).toString()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = ViviSpacing.xl, vertical = ViviSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = ViviSpacing.readerMaxWidth)
                .padding(bottom = ViviSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
            }
            TextButton(onClick = onFontSmaller) { Text("A−", style = typo.meta) }
            TextButton(onClick = onFontLarger) { Text("A+", style = typo.meta) }
        }
        Column(modifier = Modifier.widthIn(max = ViviSpacing.readerMaxWidth)) {
            Text(text = article.title, style = typo.title, modifier = Modifier.padding(bottom = ViviSpacing.md))
            Text(
                text = sourceUrl,
                style = typo.meta.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                modifier = Modifier.padding(bottom = ViviSpacing.xxl),
            )
            Text(text = plain, style = typo.body, textAlign = TextAlign.Start)
        }
    }
}