(function () {
  if (window.__viviInjected) return;
  window.__viviInjected = true;

  function notifyVideo(el) {
    var src = el.currentSrc || el.src;
    var poster = el.poster || "";
    if (src && window.ViviVideo) {
      window.ViviVideo.onVideoUrl(src, poster);
    }
  }

  document.querySelectorAll("video").forEach(function (v) {
    v.addEventListener("play", function () { notifyVideo(v); });
    notifyVideo(v);
  });

  new MutationObserver(function () {
    document.querySelectorAll("video").forEach(function (v) {
      if (!v.dataset.viviHooked) {
        v.dataset.viviHooked = "1";
        v.addEventListener("play", function () { notifyVideo(v); });
      }
    });
  }).observe(document.documentElement, { childList: true, subtree: true });

  function absUrl(src) {
    if (!src) return "";
    try {
      return new URL(src, location.href).href;
    } catch (err) {
      return "";
    }
  }

  function resolveTapImageSrc(img) {
    if (!img || img.tagName !== "IMG") return "";
    var lazyAttrs = [
      "data-src", "data-original", "data-lazy-src", "data-lazy", "data-url",
      "data-echo", "data-actualsrc", "data-actual-src", "data-big", "data-large",
      "data-src-retina", "zoomfile", "file", "data-zoom-image"
    ];
    var i, v, u;
    for (i = 0; i < lazyAttrs.length; i++) {
      v = img.getAttribute(lazyAttrs[i]);
      if (!v) continue;
      u = absUrl(v);
      if (u && /^https?:/i.test(u)) return u;
    }
    u = absUrl(img.currentSrc || img.src || "");
    return u && /^https?:/i.test(u) ? u : "";
  }

  function tapTargetImage(target) {
    if (!target) return null;
    if (target.tagName === "IMG") return target;
    return target.closest ? target.closest("img") : null;
  }

  document.addEventListener(
    "click",
    function (e) {
      if (!window.ViviImage) return;
      var img = tapTargetImage(e.target);
      if (!img) return;
      var src = resolveTapImageSrc(img);
      if (!src) return;
      e.preventDefault();
      e.stopPropagation();
      window.ViviImage.onImageTap(src);
    },
    true
  );
})();