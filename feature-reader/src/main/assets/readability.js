function viviExtractReadability() {
  var article = document.querySelector('article');
  var main = document.querySelector('main');
  var node = article || main || document.body;
  return JSON.stringify({
    title: document.title || '',
    contentHtml: node ? node.innerHTML : '',
    excerpt: (node && node.innerText) ? node.innerText.substring(0, 160) : ''
  });
}
viviExtractReadability();