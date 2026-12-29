package com.vivi.browser.web

import org.json.JSONObject

/**
 * 网页内 `blob:` 仅在对应 WebView 的文档中有效，看图器需先在页面里落成可加载地址。
 */
object WebPageImageResolver {

    /** 看图模式列表与长按入口仅接受远程图片地址。 */
    fun isHttpOrHttpsUrl(url: String): Boolean {
        val t = url.trim()
        return t.startsWith("http://", ignoreCase = true) ||
            t.startsWith("https://", ignoreCase = true)
    }

    fun isInlineDisplayable(url: String): Boolean =
        url.startsWith("data:image/", ignoreCase = true)

    fun needsInWebViewResolve(url: String): Boolean =
        url.startsWith("blob:", ignoreCase = true)

    /** Coil 可直接加载：http(s) 或已落盘的本地文件（不含裸 `data:` / `blob:`）。 */
    fun isGalleryLoadable(url: String): Boolean =
        GalleryInlineImageStorage.isCachedGalleryFile(url) ||
            url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)

    fun needsGalleryLocalPrepare(url: String): Boolean =
        needsInWebViewResolve(url) || isInlineDisplayable(url)

    /** 同步：在仍连着 DOM 的 img 上画 canvas（供 evaluateJavascript 直接返回值）。 */
    fun buildSyncCanvasDataUrlScript(imageUrl: String): String {
        val quoted = JSONObject.quote(imageUrl.trim())
        return """
            (function() {
              var target = $quoted;
              if (!target || !/^blob:/i.test(target)) return '';
              function matches(img) {
                if (img.src === target || img.currentSrc === target) return true;
                try {
                  return new URL(img.src, location.href).href === target;
                } catch (e) { return false; }
              }
              function fromImg(img) {
                var w = img.naturalWidth || img.width || 0;
                var h = img.naturalHeight || img.height || 0;
                if (w < 1 || h < 1) return '';
                try {
                  var canvas = document.createElement('canvas');
                  canvas.width = w;
                  canvas.height = h;
                  canvas.getContext('2d').drawImage(img, 0, 0);
                  return canvas.toDataURL('image/png');
                } catch (e) { return ''; }
              }
              var imgs = document.querySelectorAll('img');
              for (var i = 0; i < imgs.length; i++) {
                if (!matches(imgs[i])) continue;
                var data = fromImg(imgs[i]);
                if (data && /^data:image\//i.test(data)) return data;
              }
              return '';
            })()
        """.trimIndent()
    }

    /** 异步 fetch + 分片 base64（大图）或 [onResolved]（小图）。 */
    fun buildChunkedFetchScript(imageUrl: String, bridgeName: String): String {
        val quoted = JSONObject.quote(imageUrl.trim())
        val bridge = JSONObject.quote(bridgeName)
        return """
            (function() {
              var target = $quoted;
              var bridgeName = $bridge;
              function bridge() { return window[bridgeName]; }
              function doneUrl(dataUrl) {
                var b = bridge();
                if (b && b.onResolved) b.onResolved(dataUrl || '');
              }
              function doneFail() { doneUrl(''); }
              if (!target || !/^blob:/i.test(target)) { doneFail(); return; }
              function tryCanvas() {
                var imgs = document.querySelectorAll('img');
                for (var i = 0; i < imgs.length; i++) {
                  var img = imgs[i];
                  if (img.src !== target && img.currentSrc !== target) {
                    try {
                      if (new URL(img.src, location.href).href !== target) continue;
                    } catch (e) { continue; }
                  }
                  var w = img.naturalWidth || img.width || 0;
                  var h = img.naturalHeight || img.height || 0;
                  if (w < 1 || h < 1) continue;
                  try {
                    var canvas = document.createElement('canvas');
                    canvas.width = w;
                    canvas.height = h;
                    canvas.getContext('2d').drawImage(img, 0, 0);
                    return canvas.toDataURL('image/png');
                  } catch (e) {}
                }
                return '';
              }
              function pushChunks(blob, dataUrl) {
                var comma = dataUrl.indexOf(',');
                if (comma < 0) { doneFail(); return; }
                var base64 = dataUrl.substring(comma + 1);
                if (!base64) { doneFail(); return; }
                var b = bridge();
                if (!b || !b.begin) { doneUrl(dataUrl); return; }
                var chunkChars = 262144;
                var total = Math.max(1, Math.ceil(base64.length / chunkChars));
                var mime = (blob && blob.type) ? blob.type : 'image/jpeg';
                b.begin(total, mime);
                for (var i = 0; i < total; i++) {
                  b.chunk(i, base64.substring(i * chunkChars, (i + 1) * chunkChars));
                }
                b.complete();
              }
              function readBlob(blob) {
                var reader = new FileReader();
                reader.onloadend = function() {
                  var dataUrl = reader.result || '';
                  if (!dataUrl) {
                    doneUrl(tryCanvas());
                    return;
                  }
                  pushChunks(blob, dataUrl);
                };
                reader.onerror = function() { doneUrl(tryCanvas()); };
                reader.readAsDataURL(blob);
              }
              var sync = tryCanvas();
              if (sync) { doneUrl(sync); return; }
              fetch(target).then(function(r) {
                if (!r.ok) throw new Error('bad status');
                return r.blob();
              }).then(readBlob).catch(function() {
                var c = tryCanvas();
                if (c) doneUrl(c); else doneFail();
              });
            })();
        """.trimIndent()
    }

    /** 异步：经 [bridgeName].onResolved 回传（evaluateJavascript 无法可靠等待 Promise）。 */
    fun buildAsyncResolveScript(imageUrl: String, bridgeName: String): String {
        val quoted = JSONObject.quote(imageUrl.trim())
        val bridge = JSONObject.quote(bridgeName)
        return """
            (function() {
              var target = $quoted;
              var bridgeName = $bridge;
              function finish(v) {
                var b = window[bridgeName];
                if (b && b.onResolved) b.onResolved(v || '');
              }
              if (!target || !/^blob:/i.test(target)) { finish(''); return; }
              function matches(img) {
                if (img.src === target || img.currentSrc === target) return true;
                try {
                  return new URL(img.src, location.href).href === target;
                } catch (e) { return false; }
              }
              function tryCanvas() {
                var imgs = document.querySelectorAll('img');
                for (var i = 0; i < imgs.length; i++) {
                  if (!matches(imgs[i])) continue;
                  var w = imgs[i].naturalWidth || imgs[i].width || 0;
                  var h = imgs[i].naturalHeight || imgs[i].height || 0;
                  if (w < 1 || h < 1) continue;
                  try {
                    var canvas = document.createElement('canvas');
                    canvas.width = w;
                    canvas.height = h;
                    canvas.getContext('2d').drawImage(imgs[i], 0, 0);
                    var data = canvas.toDataURL('image/png');
                    if (data && /^data:image\//i.test(data)) return data;
                  } catch (e) {}
                }
                return '';
              }
              var sync = tryCanvas();
              if (sync) { finish(sync); return; }
              fetch(target).then(function(r) { return r.blob(); }).then(function(blob) {
                var reader = new FileReader();
                reader.onloadend = function() { finish(reader.result || ''); };
                reader.onerror = function() { finish(tryCanvas()); };
                reader.readAsDataURL(blob);
              }).catch(function() { finish(tryCanvas()); });
            })();
        """.trimIndent()
    }

    fun finalizeDataUrlForGallery(context: android.content.Context, dataUrl: String): String? {
        if (!isInlineDisplayable(dataUrl)) return null
        return GalleryInlineImageStorage.storeDataUrl(context, dataUrl)
    }
}