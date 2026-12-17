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
})();