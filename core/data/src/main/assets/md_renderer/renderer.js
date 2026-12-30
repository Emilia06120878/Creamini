(function () {
  'use strict';

  const root = document.getElementById('md-root');
  let currentThemeDark = false;
  let findMatches = [];
  let currentFindIdx = -1;
  let scrollThrottleTimer = null;
  let tocItems = [];
  let cachedAnnotations = [];
  let lastRenderedMarkdown = '';
  let renderOptions = {
    highlightQuotedText: true,
    codeWrapLines: false,
    showCodeLineNumbers: false,
    enableLatex: true,
    enableMermaid: true,
    defaultFoldThinking: true,
    lang: 'zh'
  };

  function uiText(zh, en) {
    return renderOptions.lang === 'en' ? en : zh;
  }

  const md = window.markdownit({
    html: true,
    linkify: true,
    typographer: false,
    breaks: false
  });

  // Wrap tables in horizontal scrolling containers
  const defaultTableOpen = md.renderer.rules.table_open || function (tokens, idx, options, env, self) {
    return self.renderToken(tokens, idx, options);
  };
  const defaultTableClose = md.renderer.rules.table_close || function (tokens, idx, options, env, self) {
    return self.renderToken(tokens, idx, options);
  };
  md.renderer.rules.table_open = function (tokens, idx, options, env, self) {
    return '<div class="table-wrap">' + defaultTableOpen(tokens, idx, options, env, self);
  };
  md.renderer.rules.table_close = function (tokens, idx, options, env, self) {
    return defaultTableClose(tokens, idx, options, env, self) + '</div>';
  };

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;');
  }

  function utf8ToBase64(str) {
    try {
      const bytes = new TextEncoder().encode(str);
      let bin = '';
      for (let i = 0; i < bytes.length; i++) bin += String.fromCharCode(bytes[i]);
      return btoa(bin);
    } catch (e) {
      return '';
    }
  }

  function base64ToUtf8(b64) {
    try {
      const bin = atob(b64);
      const bytes = new Uint8Array(bin.length);
      for (let i = 0; i < bin.length; i++) bytes[i] = bin.charCodeAt(i);
      return new TextDecoder().decode(bytes);
    } catch (e) {
      return '';
    }
  }

  /**
   * Splits highlight.js HTML into safe per-line HTML strings while preserving open <span> tags
   * across multi-line tokens (comments, template strings, etc.).
   */
  function splitHighlightedHtmlIntoLines(html) {
    const rawLines = html.replace(/\r\n/g, '\n').split('\n');
    // Remove single trailing empty line produced by fenced blocks ending with \n
    if (rawLines.length > 1 && rawLines[rawLines.length - 1] === '') {
      rawLines.pop();
    }
    const openTags = [];
    return rawLines.map(function (line) {
      const prefix = openTags.join('');
      const tagRegex = /<\/?span\b[^>]*>/gi;
      let match;
      while ((match = tagRegex.exec(line)) !== null) {
        const tag = match[0];
        if (tag.startsWith('</')) {
          openTags.pop();
        } else {
          openTags.push(tag);
        }
      }
      const suffix = '</span>'.repeat(openTags.length);
      return prefix + (line.length > 0 ? line : ' ') + suffix;
    });
  }

  // Custom fenced code & Mermaid renderer
  let mermaidCounter = 0;
  md.renderer.rules.fence = function (tokens, idx) {
    const token = tokens[idx];
    const info = (token.info || '').trim();
    const lang = info.split(/\s+/)[0].toLowerCase();
    const rawCode = token.content;

    if (lang === 'mermaid' && renderOptions.enableMermaid) {
      const mid = 'mermaid-box-' + (++mermaidCounter);
      const encoded = encodeURIComponent(rawCode);
      return `<div class="mermaid-card" data-mermaid-id="${mid}" data-mermaid-src="${encoded}"><div class="mermaid-placeholder">${escapeHtml(uiText('正在渲染图表…', 'Rendering diagram...'))}</div></div>`;
    }

    let highlighted = escapeHtml(rawCode);
    try {
      if (window.hljs) {
        if (lang && window.hljs.getLanguage(lang)) {
          highlighted = window.hljs.highlight(rawCode, { language: lang, ignoreIllegals: true }).value;
        } else {
          highlighted = window.hljs.highlightAuto(rawCode).value;
        }
      }
    } catch (e) {
      highlighted = escapeHtml(rawCode);
    }

    const displayLang = lang || 'text';
    const b64 = utf8ToBase64(rawCode);
    const copyLabel = escapeHtml(uiText('复制', 'Copy'));

    let codeBodyHtml;
    let preClasses = '';
    if (renderOptions.showCodeLineNumbers) {
      preClasses = 'has-line-numbers';
      const lines = splitHighlightedHtmlIntoLines(highlighted);
      codeBodyHtml = lines.map(function (lineHtml, i) {
        return `<span class="code-line"><span class="code-ln" aria-hidden="true">${i + 1}</span><span class="code-line-text">${lineHtml}</span></span>`;
      }).join('');
    } else {
      codeBodyHtml = highlighted;
    }

    return `
      <div class="code-card">
        <div class="code-header">
          <span class="code-lang">${escapeHtml(displayLang)}</span>
          <button class="code-copy-btn" type="button" data-copy-b64="${b64}">${copyLabel}</button>
        </div>
        <pre class="${preClasses}"><code class="hljs language-${escapeHtml(displayLang)}">${codeBodyHtml}</code></pre>
      </div>
    `;
  };

  // Preprocess <think>...</think> and <details> blocks + optional math extraction before markdown-it
  function preprocessMarkdown(raw) {
    const mathPlaceholders = [];
    const codePlaceholders = [];
    const detailsPlaceholders = [];

    // Normalize line endings first
    let text = (raw || '').replace(/\r\n/g, '\n');

    // 1. Temporarily protect fenced code blocks so math/think/details regexes never corrupt code samples
    text = text.replace(/(^|\n)(```[\s\S]*?\n```|~~~[\s\S]*?\n~~~)/g, function (m, lead, block) {
      const id = `@@CODEBLOCK_${codePlaceholders.length}@@`;
      codePlaceholders.push(block);
      return lead + id;
    });

    // 2. Convert <think>...</think> and <thinking>...</thinking> into reliable collapsible cards
    const openAttr = renderOptions.defaultFoldThinking ? '' : ' open';
    text = text.replace(/<(?:think|thinking)>([\s\S]*?)<\/(?:think|thinking)>/gi, function (_, inner) {
      const trimmed = inner.trim();
      const charCount = trimmed.length;
      const summaryLabel = uiText(`思考过程 · ${charCount} 字`, `Thinking · ${charCount} chars`);
      const renderedInner = renderInnerRichMarkdown(trimmed);
      const html = `<details class="thinking-card"${openAttr}><summary>${escapeHtml(summaryLabel)}</summary><div class="thinking-body">${renderedInner}</div></details>`;
      const id = `@@DETAILSCARD_${detailsPlaceholders.length}@@`;
      detailsPlaceholders.push(html);
      return `\n\n${id}\n\n`;
    });

    // 3. Normalize existing <details>...</details> blocks so inner markdown renders and summary always works
    text = text.replace(/<details(\s[^>]*)?>([\s\S]*?)<\/details>/gi, function (_, attrs, inner) {
      const attrStr = attrs || '';
      const hasOpen = /\bopen\b/i.test(attrStr);
      let summaryText = uiText('展开详细内容', 'Details');
      let bodyMd = inner || '';
      const summaryMatch = bodyMd.match(/<summary\b[^>]*>([\s\S]*?)<\/summary>/i);
      if (summaryMatch) {
        const cleanedSummary = summaryMatch[1].replace(/<[^>]+>/g, '').trim();
        if (cleanedSummary) summaryText = cleanedSummary;
        bodyMd = bodyMd.replace(summaryMatch[0], '');
      }
      const renderedInner = renderInnerRichMarkdown(bodyMd.trim());
      const keepOpen = hasOpen ? ' open' : '';
      const html = `<details class="thinking-card"${keepOpen}><summary>${escapeHtml(summaryText)}</summary><div class="thinking-body">${renderedInner}</div></details>`;
      const id = `@@DETAILSCARD_${detailsPlaceholders.length}@@`;
      detailsPlaceholders.push(html);
      return `\n\n${id}\n\n`;
    });

    // 4. Extract LaTeX math only when enabled
    if (renderOptions.enableLatex) {
      text = text.replace(/\$\$([\s\S]+?)\$\$|\\\[([\s\S]+?)\\\]/g, function (_, g1, g2) {
        const expr = (g1 !== undefined ? g1 : g2).trim();
        const id = `@@MATHBLOCK_${mathPlaceholders.length}@@`;
        mathPlaceholders.push({ display: true, expr });
        return `\n\n${id}\n\n`;
      });

      text = text.replace(/(?<!\\)\$(?!\s)([^$\n]+?)(?<!\s)(?<!\\)\$|\\\((.+?)\\\)/g, function (full, g1, g2) {
        const expr = (g1 !== undefined ? g1 : g2).trim();
        if (/^\d+([.,]\d+)?$/.test(expr)) return full;
        const id = `@@MATHINLINE_${mathPlaceholders.length}@@`;
        mathPlaceholders.push({ display: false, expr });
        return id;
      });
    }

    // Restore code blocks
    text = text.replace(/@@CODEBLOCK_(\d+)@@/g, function (_, idx) {
      return codePlaceholders[Number(idx)] || '';
    });

    return { text, mathPlaceholders, detailsPlaceholders };
  }

  function renderInnerRichMarkdown(rawInner) {
    if (!rawInner) return '';
    // Restore code blocks if placeholder slipped inside, or render directly with math
    const innerMath = [];
    let t = rawInner;
    if (renderOptions.enableLatex) {
      t = t.replace(/\$\$([\s\S]+?)\$\$|\\\[([\s\S]+?)\\\]/g, function (_, g1, g2) {
        const expr = (g1 !== undefined ? g1 : g2).trim();
        const id = `@@IMATHB_${innerMath.length}@@`;
        innerMath.push({ display: true, expr });
        return `\n\n${id}\n\n`;
      });
      t = t.replace(/(?<!\\)\$(?!\s)([^$\n]+?)(?<!\s)(?<!\\)\$|\\\((.+?)\\\)/g, function (full, g1, g2) {
        const expr = (g1 !== undefined ? g1 : g2).trim();
        if (/^\d+([.,]\d+)?$/.test(expr)) return full;
        const id = `@@IMATHI_${innerMath.length}@@`;
        innerMath.push({ display: false, expr });
        return id;
      });
    }
    let rendered = md.render(t);
    if (innerMath.length > 0) {
      rendered = rendered.replace(/@@IMATH([BI])_(\d+)@@/g, function (_, kind, idxStr) {
        const item = innerMath[Number(idxStr)];
        if (!item) return '';
        return renderKatexSafe(item.expr, item.display);
      });
    }
    return rendered;
  }

  function renderKatexSafe(expr, display) {
    try {
      if (window.katex) {
        return window.katex.renderToString(expr, {
          displayMode: display,
          throwOnError: false,
          strict: false
        });
      }
    } catch (e) {
      // graceful fallback
    }
    return display
      ? `<pre><code>${escapeHtml(expr)}</code></pre>`
      : `<code>${escapeHtml(expr)}</code>`;
  }

  function hydratePlaceholders(html, mathPlaceholders, detailsPlaceholders) {
    let out = html;
    // Replace details placeholders (strip wrapping <p>...</p> that markdown-it adds around standalone placeholder lines)
    out = out.replace(/<p>\s*@@DETAILSCARD_(\d+)@@\s*<\/p>|@@DETAILSCARD_(\d+)@@/g, function (_, i1, i2) {
      const idx = Number(i1 !== undefined ? i1 : i2);
      return detailsPlaceholders[idx] || '';
    });

    if (renderOptions.enableLatex && mathPlaceholders.length > 0) {
      out = out.replace(/@@MATH(BLOCK|INLINE)_(\d+)@@/g, function (_, kind, idxStr) {
        const item = mathPlaceholders[Number(idxStr)];
        if (!item) return '';
        return renderKatexSafe(item.expr, item.display);
      });
    }
    return out;
  }

  function detectRole(headingText) {
    const clean = headingText.trim().toLowerCase();
    if (/^(user|you|human|me|prompt|question|我|用户|提问)(\b|[:：\s\d]|$)/.test(clean)) {
      return 'user';
    }
    if (/^(assistant|ai|chatgpt|claude|gemini|deepseek|kimi|grok|model|bot|answer|response|助手|回答)(\b|[:：\s\d]|$)/.test(clean)) {
      return 'assistant';
    }
    return '';
  }

  /**
   * True hierarchical H1..H6 section nesting:
   * Clicking # H1 collapses all nested ## H2, ### H3, paragraphs, code, and tables under it
   * until the next # H1 — never collapsing just a blank whitespace line.
   */
  function structureSectionsAndToc() {
    tocItems = [];
    let hasRoles = false;
    const children = Array.from(root.childNodes);
    const fragment = document.createDocumentFragment();
    const stack = []; // { level, section, body, heading }
    let headingIdx = 0;

    for (const node of children) {
      const isHeading = node.nodeType === 1 && /^H[1-6]$/.test(node.tagName);
      if (isHeading) {
        const level = Number(node.tagName.substring(1));
        const rawTitle = (node.textContent || '').trim();
        const secId = 'sec-' + (headingIdx++);
        const role = detectRole(rawTitle);
        if (role) hasRoles = true;

        if (level <= 4) {
          tocItems.push({ id: secId, level, title: rawTitle, role });
        }

        while (stack.length > 0 && stack[stack.length - 1].level >= level) {
          stack.pop();
        }

        const section = document.createElement('section');
        section.className = 'md-section';
        section.id = secId;
        section.dataset.level = String(level);
        if (role) section.dataset.role = role;

        node.classList.add('section-heading');

        if (role) {
          const pill = document.createElement('span');
          pill.className = 'role-pill';
          pill.textContent = role === 'user' ? uiText('我', 'User') : 'AI';
          node.appendChild(pill);
        }

        const bodyDiv = document.createElement('div');
        bodyDiv.className = 'section-body';

        section.appendChild(node);
        section.appendChild(bodyDiv);

        if (stack.length > 0) {
          stack[stack.length - 1].body.appendChild(section);
        } else {
          fragment.appendChild(section);
        }

        stack.push({ level, section, body: bodyDiv, heading: node });
      } else {
        if (stack.length > 0) {
          stack[stack.length - 1].body.appendChild(node);
        } else {
          fragment.appendChild(node);
        }
      }
    }

    root.innerHTML = '';
    root.appendChild(fragment);

    // Wire fold toggles ONLY on sections that actually contain meaningful content (ignoring whitespace-only text)
    root.querySelectorAll('.md-section').forEach(function (section) {
      const heading = section.querySelector(':scope > .section-heading');
      const body = section.querySelector(':scope > .section-body');
      if (!heading || !body) return;

      const hasContent = Array.from(body.childNodes).some(function (child) {
        if (child.nodeType === 1) return true;
        if (child.nodeType === 3 && child.nodeValue && child.nodeValue.trim().length > 0) return true;
        return false;
      });

      if (!hasContent) {
        body.remove();
        heading.classList.add('non-foldable');
        return;
      }

      const toggle = document.createElement('span');
      toggle.className = 'fold-toggle';
      toggle.textContent = '▾';
      toggle.setAttribute('aria-hidden', 'true');
      heading.insertBefore(toggle, heading.firstChild);
      heading.classList.add('is-foldable');

      heading.addEventListener('click', function (ev) {
        ev.stopPropagation();
        // Do not collapse if the user is dragging a text selection
        const sel = window.getSelection();
        if (sel && sel.toString().trim().length > 0) return;
        section.classList.toggle('collapsed');
      });
    });

    // Ensure <details> summary clicks never accidentally bubble to parent foldable headings
    root.querySelectorAll('details.thinking-card').forEach(function (detailsEl) {
      detailsEl.addEventListener('click', function (ev) {
        ev.stopPropagation();
      });
    });

    if (window.AndroidBridge && window.AndroidBridge.onTocReady) {
      window.AndroidBridge.onTocReady(JSON.stringify(tocItems), hasRoles);
    }
  }

  /**
   * Highlights quoted prose ("...", “...”, 「...」, 『...』) using the user's chosen highlight color.
   */
  function applyQuoteHighlighting() {
    if (!renderOptions.highlightQuotedText) return;
    const quoteRegex = /“[^”\n]{1,320}”|「[^」\n]{1,320}」|『[^』\n]{1,320}』|"[^"\n]{1,240}"/g;
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
      acceptNode: function (node) {
        if (!node.nodeValue || node.nodeValue.length < 3) return NodeFilter.FILTER_SKIP;
        if (!/[“「『"]/.test(node.nodeValue)) return NodeFilter.FILTER_SKIP;
        if (
          node.parentElement &&
          node.parentElement.closest('pre, code, script, style, .katex, .mermaid-card, mark, .code-header, .fold-toggle, .role-pill, button, a, summary')
        ) {
          return NodeFilter.FILTER_REJECT;
        }
        return NodeFilter.FILTER_ACCEPT;
      }
    });

    const candidates = [];
    let n;
    while ((n = walker.nextNode())) candidates.push(n);

    for (const tn of candidates) {
      const val = tn.nodeValue;
      quoteRegex.lastIndex = 0;
      let match;
      let lastIdx = 0;
      let found = false;
      const frag = document.createDocumentFragment();
      while ((match = quoteRegex.exec(val)) !== null) {
        found = true;
        if (match.index > lastIdx) {
          frag.appendChild(document.createTextNode(val.slice(lastIdx, match.index)));
        }
        const span = document.createElement('span');
        span.className = 'md-quote-hl';
        span.textContent = match[0];
        frag.appendChild(span);
        lastIdx = match.index + match[0].length;
      }
      if (found) {
        if (lastIdx < val.length) {
          frag.appendChild(document.createTextNode(val.slice(lastIdx)));
        }
        if (tn.parentNode) tn.parentNode.replaceChild(frag, tn);
      }
    }
  }

  async function renderMermaidDiagrams() {
    if (!renderOptions.enableMermaid || !window.mermaid) return;
    try {
      window.mermaid.initialize({
        startOnLoad: false,
        securityLevel: 'strict',
        theme: currentThemeDark ? 'dark' : 'neutral'
      });
    } catch (e) {
      return;
    }

    const cards = root.querySelectorAll('.mermaid-card');
    for (const card of cards) {
      const id = card.getAttribute('data-mermaid-id');
      const src = decodeURIComponent(card.getAttribute('data-mermaid-src') || '');
      try {
        const res = await window.mermaid.render(id + '-svg', src);
        card.innerHTML = res.svg;
        card.addEventListener('click', function (ev) {
          ev.stopPropagation();
          if (window.AndroidBridge && window.AndroidBridge.openMermaidZoom) {
            window.AndroidBridge.openMermaidZoom(res.svg);
          }
        });
      } catch (err) {
        card.className = 'code-card';
        card.innerHTML = `<div class="code-header"><span class="code-lang">MERMAID (FALLBACK)</span></div><pre><code>${escapeHtml(src)}</code></pre>`;
      }
    }
  }

  function applyAnnotations(annotations) {
    if (!Array.isArray(annotations) || annotations.length === 0) return;
    for (const ann of annotations) {
      if (!ann.quoteText) continue;
      highlightFirstMatch(root, ann.quoteText, ann.highlightColorKey || 'yellow', ann.id, !!ann.comment);
    }
  }

  function highlightFirstMatch(container, needle, colorKey, annId, hasComment) {
    const walker = document.createTreeWalker(container, NodeFilter.SHOW_TEXT, {
      acceptNode: function (node) {
        if (!node.nodeValue || !node.nodeValue.includes(needle)) return NodeFilter.FILTER_SKIP;
        if (node.parentElement && node.parentElement.closest('pre, code, script, style, .katex, .mermaid-card')) {
          return NodeFilter.FILTER_REJECT;
        }
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    const textNode = walker.nextNode();
    if (!textNode) return;

    const idx = textNode.nodeValue.indexOf(needle);
    if (idx < 0) return;

    const range = document.createRange();
    range.setStart(textNode, idx);
    range.setEnd(textNode, idx + needle.length);

    const mark = document.createElement('mark');
    mark.className = `ai-hl hl-${colorKey}${hasComment ? ' has-comment' : ''}`;
    mark.dataset.annId = annId;
    mark.addEventListener('click', function (ev) {
      ev.stopPropagation();
      if (window.AndroidBridge && window.AndroidBridge.onAnnotationClicked) {
        window.AndroidBridge.onAnnotationClicked(annId);
      }
    });
    try {
      range.surroundContents(mark);
    } catch (e) {
      // Ignore cross-element boundary edge cases cleanly
    }
  }

  function bindCopyButtons() {
    root.querySelectorAll('.code-copy-btn').forEach(function (btn) {
      btn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        const code = base64ToUtf8(btn.getAttribute('data-copy-b64') || '');
        if (window.AndroidBridge && window.AndroidBridge.copyCode) {
          window.AndroidBridge.copyCode(code);
        }
        const orig = btn.textContent;
        btn.textContent = uiText('已复制', 'Copied');
        setTimeout(function () { btn.textContent = orig; }, 1200);
      });
    });
  }

  // Selection watcher for highlight / annotate / excerpt
  let selTimer = null;
  document.addEventListener('selectionchange', function () {
    clearTimeout(selTimer);
    selTimer = setTimeout(function () {
      const sel = window.getSelection();
      const text = sel ? sel.toString().trim() : '';
      if (!window.AndroidBridge || !window.AndroidBridge.onSelectionChanged) return;
      if (!text) {
        window.AndroidBridge.onSelectionChanged('', '', '', 0);
        return;
      }
      const fullText = root.innerText || '';
      const offset = Math.max(0, fullText.indexOf(text));
      const prefix = fullText.slice(Math.max(0, offset - 24), offset);
      const suffix = fullText.slice(offset + text.length, offset + text.length + 24);
      window.AndroidBridge.onSelectionChanged(text, prefix, suffix, offset);
    }, 180);
  });

  // Scroll progress reporter
  window.addEventListener('scroll', function () {
    clearTimeout(scrollThrottleTimer);
    scrollThrottleTimer = setTimeout(function () {
      const maxScroll = Math.max(1, document.documentElement.scrollHeight - window.innerHeight);
      const progress = Math.min(1, Math.max(0, window.scrollY / maxScroll));
      let activeId = '';
      for (const item of tocItems) {
        const el = document.getElementById(item.id);
        if (el && el.getBoundingClientRect().top <= 120) {
          activeId = item.id;
        }
      }
      if (window.AndroidBridge && window.AndroidBridge.onScrollProgress) {
        window.AndroidBridge.onScrollProgress(progress, activeId);
      }
    }, 220);
  }, { passive: true });

  function clearFindHighlights() {
    root.querySelectorAll('mark.find-match, mark.find-current').forEach(function (mark) {
      const parent = mark.parentNode;
      if (parent) {
        parent.replaceChild(document.createTextNode(mark.textContent || ''), mark);
        parent.normalize();
      }
    });
    findMatches = [];
    currentFindIdx = -1;
  }

  function focusFindIndex(index) {
    if (findMatches.length === 0) return;
    if (currentFindIdx >= 0 && findMatches[currentFindIdx]) {
      findMatches[currentFindIdx].className = 'find-match';
    }
    currentFindIdx = (index + findMatches.length) % findMatches.length;
    const target = findMatches[currentFindIdx];
    // Expand any collapsed ancestor section so the matched highlight is always visible
    let ancestor = target.closest('.md-section');
    while (ancestor) {
      ancestor.classList.remove('collapsed');
      ancestor = ancestor.parentElement ? ancestor.parentElement.closest('.md-section') : null;
    }
    target.className = 'find-current';
    target.scrollIntoView({ behavior: 'smooth', block: 'center' });
    if (window.AndroidBridge && window.AndroidBridge.onFindResult) {
      window.AndroidBridge.onFindResult(currentFindIdx + 1, findMatches.length);
    }
  }

  window.CreaminiRenderer = {
    applyTheme: function (cssVarsJson) {
      try {
        const vars = typeof cssVarsJson === 'string' ? JSON.parse(cssVarsJson) : cssVarsJson;
        const style = document.documentElement.style;
        Object.keys(vars).forEach(function (k) {
          if (k === 'isDark') {
            currentThemeDark = !!vars[k];
            document.body.classList.toggle('dark-theme', currentThemeDark);
          } else {
            style.setProperty(k, vars[k]);
          }
        });
      } catch (e) {
        // ignore invalid theme payload
      }
    },

    applyOptions: function (optionsJson) {
      try {
        const next = typeof optionsJson === 'string' ? JSON.parse(optionsJson) : optionsJson;
        renderOptions = Object.assign({}, renderOptions, next || {});
        document.body.classList.toggle('code-wrap-lines', !!renderOptions.codeWrapLines);
      } catch (e) {
        // ignore invalid options payload
      }
    },

    render: function (markdownText, annotationsJson, initialProgress) {
      mermaidCounter = 0;
      lastRenderedMarkdown = markdownText || '';
      try {
        cachedAnnotations = annotationsJson ? JSON.parse(annotationsJson) : [];
      } catch (e) {
        cachedAnnotations = [];
      }

      document.body.classList.toggle('code-wrap-lines', !!renderOptions.codeWrapLines);

      const pre = preprocessMarkdown(lastRenderedMarkdown);
      const rawHtml = md.render(pre.text);
      root.innerHTML = hydratePlaceholders(rawHtml, pre.mathPlaceholders, pre.detailsPlaceholders);
      structureSectionsAndToc();
      applyQuoteHighlighting();
      bindCopyButtons();
      applyAnnotations(cachedAnnotations);
      renderMermaidDiagrams();

      if (typeof initialProgress === 'number' && initialProgress > 0.01) {
        setTimeout(function () {
          const maxScroll = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
          window.scrollTo(0, Math.round(maxScroll * initialProgress));
        }, 120);
      }
    },

    refreshAnnotations: function (annotationsJson) {
      this.render(lastRenderedMarkdown, annotationsJson, null);
    },

    scrollToHeading: function (secId) {
      const el = document.getElementById(secId);
      if (el) {
        let cur = el;
        while (cur) {
          cur.classList.remove('collapsed');
          cur = cur.parentElement ? cur.parentElement.closest('.md-section') : null;
        }
        el.scrollIntoView({ behavior: 'smooth', block: 'start' });
      }
    },

    setRoleFilter: function (mode) {
      root.querySelectorAll('.md-section').forEach(function (sec) {
        const role = sec.dataset.role || '';
        if (mode === 'all' || !role) {
          sec.classList.remove('role-hidden');
        } else {
          sec.classList.toggle('role-hidden', role !== mode);
        }
      });
    },

    findInPage: function (query) {
      clearFindHighlights();
      const q = (query || '').trim();
      if (!q) {
        if (window.AndroidBridge && window.AndroidBridge.onFindResult) {
          window.AndroidBridge.onFindResult(0, 0);
        }
        return;
      }
      const lowerQ = q.toLowerCase();
      const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT, {
        acceptNode: function (node) {
          if (!node.nodeValue || !node.nodeValue.toLowerCase().includes(lowerQ)) return NodeFilter.FILTER_SKIP;
          if (node.parentElement && node.parentElement.closest('script, style')) return NodeFilter.FILTER_REJECT;
          return NodeFilter.FILTER_ACCEPT;
        }
      });
      const textNodes = [];
      let n;
      while ((n = walker.nextNode())) textNodes.push(n);

      for (const tn of textNodes) {
        const val = tn.nodeValue;
        const lowerVal = val.toLowerCase();
        let pos = 0;
        let idx;
        const frag = document.createDocumentFragment();
        while ((idx = lowerVal.indexOf(lowerQ, pos)) !== -1) {
          if (idx > pos) frag.appendChild(document.createTextNode(val.slice(pos, idx)));
          const m = document.createElement('mark');
          m.className = 'find-match';
          m.textContent = val.slice(idx, idx + q.length);
          frag.appendChild(m);
          findMatches.push(m);
          pos = idx + q.length;
        }
        if (pos < val.length) frag.appendChild(document.createTextNode(val.slice(pos)));
        if (tn.parentNode) tn.parentNode.replaceChild(frag, tn);
      }

      if (findMatches.length > 0) {
        focusFindIndex(0);
      } else if (window.AndroidBridge && window.AndroidBridge.onFindResult) {
        window.AndroidBridge.onFindResult(0, 0);
      }
    },

    nextMatch: function () { focusFindIndex(currentFindIdx + 1); },
    prevMatch: function () { focusFindIndex(currentFindIdx - 1); },
    clearFind: function () { clearFindHighlights(); }
  };
})();
