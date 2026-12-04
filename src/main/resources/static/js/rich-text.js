// 富文本正文统一清理：只保留编辑器支持的标签和安全链接。
(function () {
  const allowed = new Set(['P', 'DIV', 'BR', 'H2', 'H3', 'STRONG', 'B', 'EM', 'I', 'U', 'S', 'UL', 'OL', 'LI', 'BLOCKQUOTE', 'A', 'IMG']);
  function safeUrl(value, image) {
    try {
      const url = new URL(value, location.origin);
      if (url.protocol !== 'https:' && url.protocol !== 'http:') return null;
      if (image && url.origin !== location.origin) return null;
      return value;
    } catch (_) { return null; }
  }
  function cleanNode(node, output) {
    if (node.nodeType === Node.TEXT_NODE) { output.appendChild(document.createTextNode(node.textContent)); return; }
    if (node.nodeType !== Node.ELEMENT_NODE) return;
    const tag = node.tagName;
    const target = allowed.has(tag) ? document.createElement(tag.toLowerCase()) : document.createDocumentFragment();
    if (tag === 'A') {
      const href = safeUrl(node.getAttribute('href') || '', false);
      if (href) { target.setAttribute('href', href); target.setAttribute('target', '_blank'); target.setAttribute('rel', 'noopener noreferrer'); }
    }
    if (tag === 'IMG') {
      const src = safeUrl(node.getAttribute('src') || '', true);
      if (!src) return;
      target.setAttribute('src', src);
      target.setAttribute('alt', node.getAttribute('alt') || '');
      target.className = 'article-img';
    }
    for (const child of Array.from(node.childNodes)) cleanNode(child, target);
    output.appendChild(target);
  }
  function sanitize(html) {
    const source = new DOMParser().parseFromString(html || '', 'text/html');
    const result = document.createElement('div');
    for (const child of Array.from(source.body.childNodes)) cleanNode(child, result);
    return result.innerHTML;
  }
  window.RichText = { sanitize, marker: '<!-- RICH -->' };
})();
