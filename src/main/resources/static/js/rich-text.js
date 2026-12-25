// 富文本正文统一清理：保留编辑器支持的标签、公众号可用的内联样式和粘贴格式。
(function () {
  const allowed = new Set([
    'P', 'DIV', 'SECTION', 'ARTICLE', 'HEADER', 'FOOTER', 'MAIN', 'ASIDE',
    'H1', 'H2', 'H3', 'H4', 'H5', 'H6', 'BR', 'HR',
    'STRONG', 'B', 'EM', 'I', 'U', 'S', 'DEL', 'INS', 'MARK', 'SMALL', 'SUB', 'SUP', 'SPAN',
    'UL', 'OL', 'LI', 'BLOCKQUOTE', 'PRE', 'CODE',
    'A', 'IMG',
    'TABLE', 'THEAD', 'TBODY', 'TFOOT', 'TR', 'TH', 'TD', 'CAPTION', 'COLGROUP', 'COL',
    'FIGURE', 'FIGCAPTION'
  ]);
  const ignored = new Set(['SCRIPT', 'STYLE', 'NOSCRIPT', 'TEMPLATE', 'META', 'LINK', 'TITLE', 'IFRAME', 'OBJECT', 'EMBED']);
  const stylePropRe = /^(color|background(-color)?|font(-family|-size|-weight|-style|-variant)?|text-align|text-decoration(-color|-line|-style)?|text-indent|text-transform|text-shadow|letter-spacing|word-spacing|line-height|white-space|word-break|overflow-wrap|vertical-align|margin(-top|-right|-bottom|-left)?|padding(-top|-right|-bottom|-left)?|border(-top|-right|-bottom|-left)?(-color|-style|-width)?|border-radius|border-collapse|border-spacing|width|min-width|max-width|height|min-height|max-height|list-style(-type|-position|-image)?|table-layout|box-sizing|opacity|display)$/;
  const copyAttrs = {
    IMG: ['width', 'height'],
    TABLE: ['border', 'cellpadding', 'cellspacing', 'width', 'align', 'bgcolor'],
    THEAD: ['align', 'valign'], TBODY: ['align', 'valign'], TFOOT: ['align', 'valign'],
    TR: ['align', 'valign', 'bgcolor'],
    TD: ['colspan', 'rowspan', 'width', 'height', 'align', 'valign', 'bgcolor'],
    TH: ['colspan', 'rowspan', 'width', 'height', 'align', 'valign', 'bgcolor'],
    OL: ['start', 'type'], UL: ['type'], LI: ['value'],
    P: ['align'], DIV: ['align'],
    H1: ['align'], H2: ['align'], H3: ['align'], H4: ['align'], H5: ['align'], H6: ['align'],
    COL: ['span', 'width'], COLGROUP: ['span', 'width']
  };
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

  function safeUrl(value, allowBlob) {
    if (!value) return null;
    if (value.startsWith('//')) value = 'https:' + value;
    try {
      const url = new URL(value, location.origin);
      // 粘贴时先以 blob: 本地占位显示图片，上传成功后由调用方替换为服务器地址。
      if (allowBlob && url.protocol === 'blob:') return value;
      if (url.protocol !== 'https:' && url.protocol !== 'http:') return null;
      return value;
    } catch (_) { return null; }
  }

  function cleanStyle(value) {
    return String(value || '').split(';').map(function (part) {
      const index = part.indexOf(':');
      if (index <= 0) return '';
      const property = part.slice(0, index).trim().toLowerCase();
      const styleValue = part.slice(index + 1).trim();
      if (!stylePropRe.test(property) || !styleValue || styleValue.length > 200) return '';
      if (/url\s*\(|expression|javascript:|@import|behavior\s*:|-moz-binding|[\\<>]/i.test(styleValue)) return '';
      return property + ':' + styleValue;
    }).filter(Boolean).join(';');
  }

  function fontStyle(node) {
    const parts = [];
    const color = node.getAttribute('color');
    const face = node.getAttribute('face');
    const size = node.getAttribute('size');
    if (color) parts.push('color:' + color);
    if (face) parts.push('font-family:' + face);
    if (size) {
      const px = { 1: '12px', 2: '13px', 3: '16px', 4: '18px', 5: '24px', 6: '32px', 7: '48px' }[size];
      if (px) parts.push('font-size:' + px);
    }
    return cleanStyle(parts.join(';'));
  }

  function cleanNode(node, output, options) {
    const opts = options || {};
    if (node.nodeType === Node.TEXT_NODE) { output.appendChild(document.createTextNode(node.textContent)); return; }
    if (node.nodeType !== Node.ELEMENT_NODE) return;
    const tag = node.tagName;
    if (ignored.has(tag)) return;

    // 浏览器加粗/变色可能生成 font 标签，统一转成带内联样式的 span。
    if (tag === 'FONT') {
      const span = document.createElement('span');
      const style = fontStyle(node);
      if (style) span.setAttribute('style', style);
      for (const child of Array.from(node.childNodes)) cleanNode(child, span, opts);
      output.appendChild(span);
      return;
    }

    const element = allowed.has(tag) ? document.createElement(tag.toLowerCase()) : null;
    const target = element || document.createDocumentFragment();

    if (element) {
      const style = cleanStyle(node.getAttribute('style') || '');
      if (style) element.setAttribute('style', style);
      (copyAttrs[tag] || []).forEach(function (name) {
        const value = node.getAttribute(name);
        if (value !== null && value !== '') element.setAttribute(name, value);
      });
    }
    if (tag === 'A' && element) {
      const href = safeUrl(node.getAttribute('href') || '');
      if (href) { element.setAttribute('href', href); element.setAttribute('target', '_blank'); element.setAttribute('rel', 'noopener noreferrer'); }
    }
    if (tag === 'IMG') {
      if (!element) return;
      const raw = node.getAttribute('data-src') || node.getAttribute('data-original') || node.getAttribute('src') || '';
      const src = safeUrl(raw, opts.allowBlob);
      if (!src) return;
      element.setAttribute('src', src);
      element.setAttribute('alt', node.getAttribute('alt') || '');
      element.className = 'article-img';
    }
    for (const child of Array.from(node.childNodes)) cleanNode(child, target, opts);
    output.appendChild(target);
  }

  function sanitize(html, options) {
    const source = new DOMParser().parseFromString(html || '', 'text/html');
    const result = document.createElement('div');
    for (const child of Array.from(source.body.childNodes)) cleanNode(child, result, options);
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
      const style = fontStyle(font);
      if (style) span.setAttribute('style', style);
      while (font.firstChild) span.appendChild(font.firstChild);
      font.replaceWith(span);
    });
    root.querySelectorAll('*').forEach(function (element) {
      const tag = element.tagName;
      if (tag === 'IMG') {
        const keepLayout = element.hasAttribute('style') || element.hasAttribute('width') || element.hasAttribute('height');
        mergeStyle(element, keepLayout ? 'max-width:100%;height:auto;' : imageStyle);
        return;
      }
      if (tag === 'P') {
        mergeStyle(element, onlyImage(element) ? 'margin:0;text-align:center;' : wechatStyles.P);
        return;
      }
      if ((tag === 'OL' || tag === 'UL') && element.hasAttribute('type')) {
        mergeStyle(element, 'margin:0 0 18px;padding-left:22px;');
        return;
      }
      mergeStyle(element, wechatStyles[tag] || '');
    });
    return '<section style="' + wrapStyle + '">' + root.innerHTML + '</section>';
  }

  window.RichText = { sanitize, toWeChat, marker: '<!-- RICH -->' };
})();
