package com.vivi.browser.feature.browser.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vivi.browser.data.entity.BookmarkEntity
import com.vivi.browser.design.ViviElevation
import com.vivi.browser.design.ViviHomeWordmark
import com.vivi.browser.design.ViviRadius
import com.vivi.browser.design.ViviSpacing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun WelcomeHomeOverlay(
    bookmarks: List<BookmarkEntity>,
    onOpenBookmark: (String) -> Unit,
    onRenameBookmark: (Long, String) -> Unit,
    onDeleteBookmark: (Long) -> Unit,
    onHideBookmark: (Long) -> Unit,
    onDismissOmniboxFocus: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var menuBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }
    var renameBookmark by remember { mutableStateOf<BookmarkEntity?>(null) }

    val menuTarget = menuBookmark
    if (menuTarget != null) {
        val label = menuTarget.title.ifBlank { bookmarkDisplayName(menuTarget.url) }
        WelcomeBookmarkActionDialog(
            displayTitle = label,
            onDismiss = { menuBookmark = null },
            onRename = {
                menuBookmark = null
                renameBookmark = menuTarget
            },
            onDelete = {
                menuBookmark = null
                onDeleteBookmark(menuTarget.id)
            },
            onHide = {
                menuBookmark = null
                onHideBookmark(menuTarget.id)
            },
        )
    }

    val renameTarget = renameBookmark
    if (renameTarget != null) {
        DownloadFileNameDialog(
            title = "重命名",
            initialName = renameTarget.title.ifBlank { bookmarkDisplayName(renameTarget.url) },
            onDismiss = { renameBookmark = null },
            onConfirm = { name ->
                onRenameBookmark(renameTarget.id, name)
                renameBookmark = null
            },
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { onDismissOmniboxFocus() })
            },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = ViviSpacing.lg, vertical = ViviSpacing.xl),
        ) {
            ViviHomeWordmark()
            if (bookmarks.isNotEmpty()) {
                Spacer(modifier = Modifier.height(40.dp))
                BookmarkGridRows(
                    bookmarks = bookmarks,
                    onOpenBookmark = onOpenBookmark,
                    onBookmarkLongPress = { menuBookmark = it },
                )
            }
        }
    }
}

@Composable
private fun BookmarkGridRows(
    bookmarks: List<BookmarkEntity>,
    onOpenBookmark: (String) -> Unit,
    onBookmarkLongPress: (BookmarkEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        bookmarks.chunked(5).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                row.forEach { bookmark ->
                    WelcomeBookmarkCell(
                        bookmark = bookmark,
                        onClick = { onOpenBookmark(bookmark.url) },
                        onLongClick = { onBookmarkLongPress(bookmark) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(5 - row.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WelcomeBookmarkCell(
    bookmark: BookmarkEntity,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = bookmark.title.ifBlank { bookmarkDisplayName(bookmark.url) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(ViviRadius.chip)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(vertical = 4.dp),
    ) {
        BookmarkSiteAvatar(url = bookmark.url, title = label, modifier = Modifier.size(44.dp))
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun BookmarkSiteAvatar(
    url: String,
    title: String,
    modifier: Modifier = Modifier,
) {
    val fallback = remember(url, title) { bookmarkGlyph(title, url) }
    var favicon by remember(url) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(url) {
        favicon = null
        val host = Uri.parse(url).host ?: return@LaunchedEffect
        favicon = loadFaviconBitmap(host)
    }
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = ViviElevation.card,
        tonalElevation = 0.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (favicon != null) {
                Image(
                    bitmap = favicon!!,
                    contentDescription = title,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                )
            } else {
                Text(
                    text = fallback,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

private fun bookmarkDisplayName(url: String): String {
    val host = Uri.parse(url).host?.removePrefix("www.") ?: return url
    return host.substringBefore('.').replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
}

private fun bookmarkGlyph(title: String, url: String): String {
    val fromTitle = title.trim().firstOrNull { !it.isWhitespace() }
    if (fromTitle != null && fromTitle.isLetterOrDigit()) {
        return fromTitle.uppercaseChar().toString()
    }
    val host = Uri.parse(url).host?.removePrefix("www.").orEmpty()
    val letter = host.firstOrNull { it.isLetter() }
    return (letter?.uppercaseChar() ?: '?').toString()
}

private suspend fun loadFaviconBitmap(host: String): ImageBitmap? = withContext(Dispatchers.IO) {
    val sizes = listOf(128, 64)
    for (sz in sizes) {
        try {
            val link = URL("https://www.google.com/s2/favicons?domain=$host&sz=$sz")
            val conn = link.openConnection()
            conn.connectTimeout = 4_000
            conn.readTimeout = 4_000
            conn.getInputStream().use { stream ->
                val bmp = BitmapFactory.decodeStream(stream) ?: return@withContext null
                if (bmp.width < 8 || bmp.height < 8) return@withContext null
                return@withContext bmp.asImageBitmap()
            }
        } catch (_: Exception) {
            // try next size
        }
    }
    null
}