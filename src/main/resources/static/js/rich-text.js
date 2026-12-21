// 富文本正文统一清理：保留编辑器支持的安全标签和公众号可用的内联样式。
(function () {
  const allowed = new Set(['P', 'DIV', 'BR', 'H2', 'H3', 'STRONG', 'B', 'EM', 'I', 'U', 'S', 'SPAN', 'UL', 'OL', 'LI', 'BLOCKQUOTE', 'A', 'IMG']);
  const styleProps = new Set([
    'color', 'background-color', 'text-align', 'font-size', 'font-weight', 'font-style',
    'text-decoration', 'text-decoration-color', 'line-height', 'letter-spacing',
    'margin', 'margin-top', 'margin-bottom', 'margin-left', 'margin-right',
    'padding', 'padding-top', 'padding-bottom', 'padding-left', 'padding-right',
    'border', 'border-left', 'border-top', 'border-bottom', 'border-radius',
    'width', 'max-width', 'height', 'max-height', 'vertical-align'
  ]);
  const wrapStyle = 'font-size:16px;line-height:1.75;color:#3f3f3f;letter-spacing:.5px;word-break:break-word;';
  const imageStyle = 'display:block;max-width:100%;height:auto;margin:24px auto;border-radius:8px;';
  const wechatStyles = {
    P: 'margin:0 0 18px;line-height:1.75;text-align:justify;',
    DIV: 'margin:0 0 18px;line-height:1.75;text-align:justify;',
    H2: 'margin:30px 0 16px;padding-left:10px;border-left:4px solid #6d4aff;font-size:20px;font-weight:700;line-height:1.45;color:#1d1e36;',
    H3: 'margin:24px 0 12px;font-size:18px;font-weight:700;line-height:1.5;color:#1d1e36;',
    BLOCKQUOTE: 'margin:20px 0;padding:12px 16px;background:#f6f5ff;border-left:4px solid #c9c2ff;border-radius:0 6px 6px 0;color:#5a5c78;font-size:15px;line-height:1.75;',
    UL: 'margin:0 0 18px;padding-left:22px;list-style:disc;',
    OL: 'margin:0 0 18px;padding-left:22px;list-style:decimal;',
    LI: 'margin:8px 0;line-height:1.75;',
    STRONG: 'font-weight:700;color:#1d1e36;',
    B: 'font-weight:700;color:#1d1e36;',
    A: 'color:#576b95;text-decoration:none;word-break:break-all;'
  };

  function safeUrl(value, image) {
    try {
      const url = new URL(value, location.origin);
      if (url.protocol !== 'https:' && url.protocol !== 'http:') return null;
      if (image && url.origin !== location.origin) return null;
      return value;
    } catch (_) { return null; }
  }

  function cleanStyle(value) {
    return String(value || '').split(';').map(function (part) {
      const index = part.indexOf(':');
      if (index <= 0) return '';
      const property = part.slice(0, index).trim().toLowerCase();
      const styleValue = part.slice(index + 1).trim();
      if (!styleProps.has(property) || !styleValue || styleValue.length > 120) return '';
      if (/url\s*\(|expression|javascript:|@import|[\\<>]/i.test(styleValue)) return '';
      return property + ':' + styleValue;
    }).filter(Boolean).join(';');
  }

  function cleanNode(node, output) {
    if (node.nodeType === Node.TEXT_NODE) { output.appendChild(document.createTextNode(node.textContent)); return; }
    if (node.nodeType !== Node.ELEMENT_NODE) return;
    const tag = node.tagName;

    // 浏览器加粗/变色可能生成 font 标签，统一转成带内联样式的 span。
    if (tag === 'FONT') {
      const span = document.createElement('span');
      const color = node.getAttribute('color') || '';
      const style = cleanStyle(color ? 'color:' + color : '');
      if (style) span.setAttribute('style', style);
      for (const child of Array.from(node.childNodes)) cleanNode(child, span);
      output.appendChild(span);
      return;
    }

    const element = allowed.has(tag) ? document.createElement(tag.toLowerCase()) : null;
    const target = element || document.createDocumentFragment();

    if (element) {
      const style = cleanStyle(node.getAttribute('style') || '');
      if (style) element.setAttribute('style', style);
    }
    if (tag === 'A' && element) {
      const href = safeUrl(node.getAttribute('href') || '', false);
      if (href) { element.setAttribute('href', href); element.setAttribute('target', '_blank'); element.setAttribute('rel', 'noopener noreferrer'); }
    }
    if (tag === 'IMG') {
      if (!element) return;
      const src = safeUrl(node.getAttribute('src') || '', true);
      if (!src) return;
      element.setAttribute('src', src);
      element.setAttribute('alt', node.getAttribute('alt') || '');
      element.className = 'article-img';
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

  function mergeStyle(element, defaults) {
    if (!defaults) return;
    const styles = new Map();
    (element.getAttribute('style') || '').split(';').forEach(function (part) {
      const index = part.indexOf(':');
      if (index <= 0) return;
      const property = part.slice(0, index).trim().toLowerCase();
      const value = part.slice(index + 1).trim();
      if (property && value) styles.set(property, value);
    });
    defaults.split(';').forEach(function (part) {
      const index = part.indexOf(':');
      if (index <= 0) return;
      const property = part.slice(0, index).trim().toLowerCase();
      const value = part.slice(index + 1).trim();
      if (property && value && !styles.has(property)) styles.set(property, value);
    });
    const merged = Array.from(styles, function (entry) { return entry[0] + ':' + entry[1]; }).join(';');
    if (merged) element.setAttribute('style', merged + ';');
  }

  function onlyImage(element) {
    const children = Array.from(element.children);
    return children.length === 1 && children[0].tagName === 'IMG' && !element.textContent.trim();
  }

  // 与后端 WeChatPublishService 的转换规则保持一致，用于公众号风格预览。
  function toWeChat(html) {
    const source = new DOMParser().parseFromString('<section data-wx-root="1">' + (html || '') + '</section>', 'text/html');
    const root = source.querySelector('[data-wx-root="1"]');
    if (!root) return '';
    root.querySelectorAll('font').forEach(function (font) {
      const span = document.createElement('span');
      const color = font.getAttribute('color') || '';
      if (color) span.setAttribute('style', 'color:' + color);
      while (font.firstChild) span.appendChild(font.firstChild);
      font.replaceWith(span);
    });
    root.querySelectorAll('*').forEach(function (element) {
      const tag = element.tagName;
      if (tag === 'IMG') { mergeStyle(element, imageStyle); return; }
      if (tag === 'P') {
        mergeStyle(element, onlyImage(element) ? 'margin:0;text-align:center;' : wechatStyles.P);
        return;
      }
      mergeStyle(element, wechatStyles[tag] || '');
    });
    return '<section style="' + wrapStyle + '">' + root.innerHTML + '</section>';
  }

  window.RichText = { sanitize, toWeChat, marker: '<!-- RICH -->' };
})();
