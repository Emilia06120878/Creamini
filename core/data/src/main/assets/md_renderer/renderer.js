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
  let currentCodeFontScale = 1.0;
  let isPinchingCode = false;
  let codeZoomToastEl = null;
  let codeZoomToastTimer = null;
  let currentReaderZoom = 1.0;
  let isPinchingReader = false;
  let readerPinchBound = false;
  let readerZoomResetBtnEl = null;
  let contentImages = [];
  let largeImageTokenSeq = 0;

  let renderOptions = {
    highlightQuotedText: true,
    codeWrapLines: false,
    showCodeLineNumbers: false,
    enableLatex: true,
    enableMermaid: true,
    defaultFoldThinking: true,
    treatBlockquoteAsThinking: true,
    codeFontScale: 1.0,
    lang: 'zh'
  };

  const CODE_SCALE_MIN = 0.65;
  const CODE_SCALE_MAX = 1.85;
  const READER_ZOOM_MIN = 0.70;
  const READER_ZOOM_MAX = 2.00;
  const DIRECT_IMAGE_BRIDGE_LIMIT = 120000;
  const LARGE_IMAGE_CHUNK_SIZE = 131072;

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

  function unescapeBasicEntities(str) {
    return String(str || '')
      .replace(/&quot;/g, '"')
      .replace(/&#39;|&apos;/g, "'")
      .replace(/&amp;/g, '&');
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

  function clampCodeScale(scale, livePinch) {
    const num = Number(scale);
    if (!Number.isFinite(num)) return 1.0;
    const clamped = Math.min(CODE_SCALE_MAX, Math.max(CODE_SCALE_MIN, num));
    if (livePinch) {
      return Math.round(clamped * 1000) / 1000;
    }
    const snapped = Math.round(clamped * 20) / 20;
    return Math.min(CODE_SCALE_MAX, Math.max(CODE_SCALE_MIN, snapped));
  }

  function updateCodeZoomButtons(scale) {
    const show = Math.abs(scale - 1.0) >= 0.03;
    const label = Math.round(scale * 100) + '% ↺';
    document.querySelectorAll('.code-zoom-btn').forEach(function (btn) {
      if (show) {
        btn.style.display = 'inline-flex';
        btn.textContent = label;
      } else {
        btn.style.display = 'none';
        btn.textContent = '100%';
      }
    });
  }

  function updateCodeScrollFade(card) {
    const wrap = card.querySelector('.code-scroll-wrap');
    const pre = card.querySelector('pre');
    if (!wrap || !pre) return;
    const hasOverflow = pre.scrollWidth > pre.clientWidth + 2;
    wrap.classList.toggle('no-overflow', !hasOverflow);
    wrap.classList.toggle('at-end', !hasOverflow || pre.scrollLeft + pre.clientWidth >= pre.scrollWidth - 2);
  }

  function applyCodeFontScale(scale, notifyAndroid, livePinch) {
    const finalScale = clampCodeScale(scale, !!livePinch);
    currentCodeFontScale = finalScale;
    renderOptions.codeFontScale = finalScale;
    document.documentElement.style.setProperty('--code-font-scale', String(finalScale));
    updateCodeZoomButtons(finalScale);
    requestAnimationFrame(function () {
      root.querySelectorAll('.code-card').forEach(updateCodeScrollFade);
    });
    if (notifyAndroid && window.AndroidBridge && window.AndroidBridge.onCodeFontScaleChanged) {
      window.AndroidBridge.onCodeFontScaleChanged(finalScale);
    }
  }

  function ensureCodeZoomToast() {
    if (codeZoomToastEl && document.body.contains(codeZoomToastEl)) return codeZoomToastEl;
    const el = document.createElement('div');
    el.className = 'code-zoom-toast';
    el.setAttribute('aria-live', 'polite');
    document.body.appendChild(el);
    codeZoomToastEl = el;
    return el;
  }

  function showCodeZoomToast(scale, autoHideMs) {
    const el = ensureCodeZoomToast();
    el.textContent = Math.round(scale * 100) + '%';
    el.classList.add('visible');
    clearTimeout(codeZoomToastTimer);
    if (typeof autoHideMs === 'number' && autoHideMs > 0) {
      codeZoomToastTimer = setTimeout(function () {
        el.classList.remove('visible');
      }, autoHideMs);
    }
  }

  function clampReaderZoom(scale, livePinch) {
    const num = Number(scale);
    if (!Number.isFinite(num)) return 1.0;
    const clamped = Math.min(READER_ZOOM_MAX, Math.max(READER_ZOOM_MIN, num));
    if (livePinch) {
      return Math.round(clamped * 1000) / 1000;
    }
    const snapped = Math.round(clamped * 20) / 20;
    return Math.min(READER_ZOOM_MAX, Math.max(READER_ZOOM_MIN, snapped));
  }

  function ensureReaderZoomResetBtn() {
    if (readerZoomResetBtnEl && document.body && document.body.contains(readerZoomResetBtnEl)) {
      return readerZoomResetBtnEl;
    }
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'reader-zoom-reset-btn';
    btn.setAttribute('aria-label', uiText('重置正文缩放', 'Reset zoom'));
    btn.addEventListener('click', function (ev) {
      ev.stopPropagation();
      applyReaderZoom(1.0, false);
      showCodeZoomToast(1.0, 900);
    });
    if (document.body) {
      document.body.appendChild(btn);
    }
    readerZoomResetBtnEl = btn;
    return btn;
  }

  function updateReaderZoomResetButton(scale) {
    const show = Math.abs(scale - 1.0) >= 0.03;
    if (!show && !readerZoomResetBtnEl) return;
    const btn = ensureReaderZoomResetBtn();
    if (show) {
      btn.textContent = Math.round(scale * 100) + '% ↺';
      btn.classList.add('visible');
    } else {
      btn.classList.remove('visible');
    }
  }

  function applyReaderZoom(scale, livePinch) {
    const finalScale = clampReaderZoom(scale, !!livePinch);
    currentReaderZoom = finalScale;
    document.documentElement.style.setProperty('--reader-zoom', String(finalScale));
    updateReaderZoomResetButton(finalScale);
    if (typeof requestAnimationFrame === 'function') {
      requestAnimationFrame(function () {
        if (root) {
          root.querySelectorAll('.code-card').forEach(updateCodeScrollFade);
        }
      });
    }
  }

  function isTouchTargetInsideCodePre(target) {
    return !!(target && typeof target.closest === 'function' && target.closest('.code-card pre'));
  }

  function bindReaderBodyPinchZoom() {
    if (readerPinchBound) return;
    readerPinchBound = true;

    let pinchActive = false;
    let startDist = 0;
    let startZoom = 1.0;

    document.addEventListener('touchstart', function (ev) {
      if (!ev.touches || ev.touches.length !== 2 || isPinchingCode) return;
      const t0 = ev.touches[0];
      const t1 = ev.touches[1];
      if (
        isTouchTargetInsideCodePre(ev.target) ||
        isTouchTargetInsideCodePre(t0 && t0.target) ||
        isTouchTargetInsideCodePre(t1 && t1.target)
      ) {
        return;
      }
      const dist = touchDistance(t0, t1);
      if (dist > 4) {
        pinchActive = true;
        isPinchingReader = true;
        startDist = dist;
        startZoom = currentReaderZoom;
        ev.preventDefault();
        showCodeZoomToast(startZoom, 0);
      }
    }, { passive: false });

    document.addEventListener('touchmove', function (ev) {
      if (!pinchActive || isPinchingCode || !ev.touches || ev.touches.length !== 2) return;
      ev.preventDefault();
      const dist = touchDistance(ev.touches[0], ev.touches[1]);
      if (startDist > 0) {
        const nextZoom = Math.min(READER_ZOOM_MAX, Math.max(READER_ZOOM_MIN, startZoom * (dist / startDist)));
        applyReaderZoom(nextZoom, true);
        showCodeZoomToast(nextZoom, 0);
      }
    }, { passive: false });

    function endReaderPinch(ev) {
      if (pinchActive && (!ev.touches || ev.touches.length < 2)) {
        pinchActive = false;
        isPinchingReader = false;
        const snapped = clampReaderZoom(currentReaderZoom, false);
        applyReaderZoom(snapped, false);
        showCodeZoomToast(snapped, 900);
      }
    }

    document.addEventListener('touchend', endReaderPinch, { passive: true });
    document.addEventListener('touchcancel', endReaderPinch, { passive: true });
  }

  function sendImageToAndroid(idx) {
    const i = Number(idx);
    if (!Number.isInteger(i) || i < 0 || i >= contentImages.length) return;
    const img = contentImages[i];
    if (!img) return;
    const rawSrc = String(img.getAttribute('src') || img.currentSrc || '').trim();
    if (!rawSrc) return;
    const alt = String(img.getAttribute('alt') || img.getAttribute('title') || '').trim();
    const total = contentImages.length;
    const bridge = window.AndroidBridge;
    if (!bridge) return;

    if (rawSrc.length <= DIRECT_IMAGE_BRIDGE_LIMIT) {
      if (typeof bridge.onImageClicked === 'function') {
        bridge.onImageClicked(i, total, alt, rawSrc);
      }
      return;
    }

    if (
      typeof bridge.beginLargeImage === 'function' &&
      typeof bridge.appendLargeImageChunk === 'function' &&
      typeof bridge.finishLargeImage === 'function'
    ) {
      const token = 'img_' + Date.now() + '_' + (++largeImageTokenSeq);
      bridge.beginLargeImage(token);
      for (let offset = 0; offset < rawSrc.length; offset += LARGE_IMAGE_CHUNK_SIZE) {
        bridge.appendLargeImageChunk(token, rawSrc.slice(offset, offset + LARGE_IMAGE_CHUNK_SIZE));
      }
      bridge.finishLargeImage(token, i, total, alt);
    } else if (typeof bridge.onImageClicked === 'function') {
      bridge.onImageClicked(i, total, alt, rawSrc);
    }
  }

  function bindImageInteractions() {
    contentImages = [];
    if (!root) return;
    const imgs = root.querySelectorAll('img');
    imgs.forEach(function (img) {
      if (img.closest && img.closest('.mermaid-card')) return;
      const rawSrc = String(img.getAttribute('src') || img.currentSrc || '').trim();
      if (!rawSrc) return;

      const idx = contentImages.length;
      contentImages.push(img);

      img.dataset.imgIdx = String(idx);
      img.classList.add('md-zoomable-img');
      if (!/^data:/i.test(rawSrc)) {
        img.setAttribute('loading', 'lazy');
      }

      if (!img.dataset.imgBound) {
        img.dataset.imgBound = '1';

        img.addEventListener('error', function () {
          img.classList.add('md-img-error');
          if (!img.dataset.errorBadgeAdded && img.parentNode) {
            img.dataset.errorBadgeAdded = '1';
            const badge = document.createElement('span');
            badge.className = 'md-img-error-badge';
            badge.textContent = uiText('图片加载失败 · 点击查看详情', 'Image failed to load · Tap to inspect');
            badge.addEventListener('click', function (ev) {
              const sel = window.getSelection();
              if (sel && sel.toString().trim().length > 0) return;
              ev.stopPropagation();
              ev.preventDefault();
              sendImageToAndroid(idx);
            });
            img.parentNode.insertBefore(badge, img.nextSibling);
          }
        });

        img.addEventListener('load', function () {
          img.classList.remove('md-img-error');
          const next = img.nextSibling;
          if (next && next.nodeType === 1 && next.classList && next.classList.contains('md-img-error-badge')) {
            next.remove();
            delete img.dataset.errorBadgeAdded;
          }
        });

        img.addEventListener('click', function (ev) {
          const sel = window.getSelection();
          if (sel && sel.toString().trim().length > 0) return;
          ev.stopPropagation();
          ev.preventDefault();
          sendImageToAndroid(idx);
        });
      }
    });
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
      if (window.hljs && rawCode.length <= 120000) {
        if (lang && window.hljs.getLanguage(lang)) {
          highlighted = window.hljs.highlight(rawCode, { language: lang, ignoreIllegals: true }).value;
        } else if (rawCode.length <= 40000) {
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

    return (
      `<div class="code-card">` +
        `<div class="code-header">` +
          `<span class="code-lang">${escapeHtml(displayLang)}</span>` +
          `<div class="code-actions">` +
            `<button class="code-zoom-btn" type="button" style="display:none">100%</button>` +
            `<button class="code-copy-btn" type="button" data-copy-b64="${b64}">${copyLabel}</button>` +
          `</div>` +
        `</div>` +
        `<div class="code-scroll-wrap">` +
          `<pre class="${preClasses}"><code class="hljs language-${escapeHtml(displayLang)}">${codeBodyHtml}</code></pre>` +
        `</div>` +
      `</div>`
    );
  };

  // ---------------------------------------------------------------------------
  // Universal AI Thinking Content Recognition & Preprocessing
  // ---------------------------------------------------------------------------

  function isThinkingSummaryText(text) {
    const clean = String(text || '').trim();
    if (!clean) return false;
    return /(?:已深度思考|深度思考|思考过程|思维链|推理过程|思考中|思考了|思考用时|思考耗时|深度推理|内部思考|推理链路|模型思考)/i.test(clean) ||
      /\b(?:thinking(?:\s+process)?|thought(?:\s+for|\s+process)?|reasoning(?:\s+process)?|chain\s+of\s+thought|internal\s+monologue|deep\s+thinking)\b/i.test(clean);
  }

  function extractAttrMetadata(attrStr) {
    const raw = unescapeBasicEntities(attrStr || '');
    let duration = '';
    let label = '';

    const durMatch = raw.match(/\b(?:duration|time|elapsed|cost)\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s"'=<>`]+))/i);
    if (durMatch) {
      duration = (durMatch[1] || durMatch[2] || durMatch[3] || '').trim();
    } else {
      const secMatch = raw.match(/\b(?:seconds|secs|sec)\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s"'=<>`]+))/i);
      if (secMatch) {
        const val = (secMatch[1] || secMatch[2] || secMatch[3] || '').trim();
        if (val) {
          duration = /^\d+(?:\.\d+)?$/.test(val) ? uiText(`${val} 秒`, `${val}s`) : val;
        }
      }
    }

    const titleMatch = raw.match(/\b(?:title|label|summary)\s*=\s*(?:"([^"]+)"|'([^']+)'|([^\s"'=<>`]+))/i);
    if (titleMatch) {
      label = (titleMatch[1] || titleMatch[2] || titleMatch[3] || '').trim();
    }

    return { duration, label };
  }

  function stripOuterDecoration(line) {
    let s = String(line || '').trim();
    // Strip leading decorative thinking emojis
    s = s.replace(/^(?:[💭🧠🤔💡✨✦⚡🔍📝🤖]+\s*)+/, '').trim();
    // Iteratively peel outer balanced wrappers: **...**, __...__, *...*, _..._, 【...】
    let changed = true;
    while (changed && s.length > 0) {
      changed = false;
      if (/^\*\*[\s\S]+\*\*$/.test(s) && s.indexOf('**', 2) === s.length - 2) {
        s = s.slice(2, -2).trim();
        changed = true;
      } else if (/^__[\s\S]+__$/.test(s) && s.indexOf('__', 2) === s.length - 2) {
        s = s.slice(2, -2).trim();
        changed = true;
      } else if (/^\*[^*]+\*$/.test(s)) {
        s = s.slice(1, -1).trim();
        changed = true;
      } else if (/^_[^_]+_$/.test(s)) {
        s = s.slice(1, -1).trim();
        changed = true;
      } else if (/^【[^】]+】$/.test(s)) {
        s = s.slice(1, -1).trim();
        changed = true;
      }
    }
    return s;
  }

  /**
   * Parses a candidate thinking header line (from blockquote, heading, or standalone bold label).
   * Returns { label, duration, inlineBody } or null if not a thinking header.
   * Strict about trailing text without a colon so ordinary prose sentences are never falsely matched.
   */
  function parseThinkingHeaderLine(rawLine, allowInlineBody) {
    const trimmed = String(rawLine || '').trim();
    if (!trimmed) return null;

    // Peel leading emoji and optional outer bold/italic before matching
    let work = trimmed.replace(/^(?:[💭🧠🤔💡✨✦⚡🔍📝🤖]+\s*)+/, '').trim();
    // Handle bold wrapping around just the label before a colon: **思考过程：** content
    // or around the whole line: **已深度思考（用时 14 秒）**
    let stripped = work;
    let inlineBody = '';

    // Check if there is a colon separating header from inline body
    const colonMatch = stripped.match(/^([^:：\n]{1,64})[:：]\s*(.*)$/);
    let headerCandidate = stripped;
    let hasColon = false;
    if (colonMatch) {
      const leftRaw = colonMatch[1].trim();
      const leftClean = stripOuterDecoration(leftRaw);
      let rightRaw = (colonMatch[2] || '').trim();
      // If bold/italic opened before the colon and closed right after it (e.g. "**思考过程：**正文"), strip closing marker
      if (/^(?:\*\*|__)/.test(leftRaw) && !/(?:\*\*|__)$/.test(leftRaw)) {
        rightRaw = rightRaw.replace(/^(?:\*\*|__)\s*/, '').trim();
      } else if (/^[*_]/.test(leftRaw) && !/[*_]$/.test(leftRaw)) {
        rightRaw = rightRaw.replace(/^[*_]\s*/, '').trim();
      } else {
        rightRaw = rightRaw.replace(/^[*_]+(?=\s|$)/, '').trim();
      }
      if (leftClean) {
        headerCandidate = leftClean;
        hasColon = true;
        if (allowInlineBody && rightRaw.length > 0) {
          inlineBody = rightRaw;
        }
      }
    } else {
      headerCandidate = stripOuterDecoration(stripped);
    }

    // Remove stray markdown emphasis left inside e.g. **思考过程**: -> clean
    const clean = headerCandidate
      .replace(/^(?:[💭🧠🤔💡✨✦⚡🔍📝🤖]+\s*)+/, '')
      .replace(/^[*_]+|[*_]+$/g, '')
      .replace(/[:：]\s*$/, '')
      .trim();

    if (!clean || clean.length > 72) return null;

    const zhHeaderRe = /^(已深度思考|深度思考|思考过程|思维链|推理过程|思考中|思考了|思考用时|思考耗时|深度推理|内部思考|推理链路|模型思考)(?:\s*[（(]([^）)\n]{1,40})[）)]|\s*(?:用时|耗时|了)?\s*\d+(?:\.\d+)?\s*(?:秒|s|sec|secs|seconds?|分|分钟|min|mins|m|ms)(?:\s*\d+\s*(?:秒|s))?|\s*\.{2,3}|\s*…)*$/i;
    const enHeaderRe = /^(thinking\s+process|chain\s+of\s+thought|reasoning\s+process|internal\s+monologue|thought\s+process|deep\s+thinking|thought\s+for\s+\d+(?:\.\d+)?\s*(?:s|sec|secs|second|seconds|m|min|mins|minute|minutes|ms)(?:\s+(?:and\s+)?\d+(?:\.\d+)?\s*(?:s|sec|secs|second|seconds?))?|thought\s+for\s+(?:a\s+few\s+seconds|less\s+than\s+a\s+second|a\s+moment|a\s+second)|thinking|reasoning)(?:\s*\(([^)\n]{1,40})\)|\s+for\s+(\d+(?:\.\d+)?\s*(?:s|sec|secs|second|seconds|m|min|mins|minute|minutes|ms))|\s+(\d+(?:\.\d+)?\s*(?:s|sec|secs|seconds?|m|min))|\s*\.{2,3}|\s*…)*$/i;

    const zhMatch = clean.match(zhHeaderRe);
    const enMatch = zhMatch ? null : clean.match(enHeaderRe);

    if (!zhMatch && !enMatch) {
      return null;
    }

    // If there was a colon, ensure any non-empty remainder is allowed; if not allowed and non-empty, reject
    if (hasColon && !allowInlineBody && colonMatch) {
      let rem = (colonMatch[2] || '').trim();
      rem = rem.replace(/^[*_]+/, '').trim();
      if (rem.length > 0) return null;
    }

    // Clean trailing ellipsis from label for crisp presentation
    let displayLabel = clean.replace(/\s*(?:\.{2,3}|…)+$/, '').trim();
    // Extract concise duration if present inside parentheses or directly
    let duration = '';
    const durInner = displayLabel.match(/(?:用时|耗时|for)\s*(\d+(?:\.\d+)?\s*(?:秒|s|sec|secs|second|seconds|分|分钟|min|mins|minute|minutes|ms)(?:\s*\d+\s*(?:秒|s))?)/i) ||
      displayLabel.match(/\b(\d+(?:\.\d+)?\s*(?:秒|s|sec|secs|second|seconds|分|分钟|min|mins|minute|minutes|ms))\b/i);
    if (durInner) {
      duration = durInner[1].trim();
    }

    return {
      label: displayLabel,
      duration: duration,
      inlineBody: inlineBody
    };
  }

  function isDividerLine(line) {
    return /^[ \t]{0,3}(?:---+|\*\*\*+|___+)[ \t]*$/.test(line);
  }

  function isExplicitAnswerMarker(line) {
    const trimmed = String(line || '').trim();
    if (!trimmed) return false;
    return /^(?:#{1,6}\s+)?(?:[💬✨📝🤖]+\s*)?(?:\*\*|__|【)?(?:最终)?(?:正式回答|回答|回复|答案|结论|Answer|Final\s+Answer|Response|Reply|Output)(?:\*\*|__|】)?[:：]?\s*$/i.test(trimmed);
  }

  function formatThinkingTitle(customLabel, durationText, charCount, preserveExactSummary) {
    if (preserveExactSummary && customLabel) {
      return customLabel;
    }
    const unit = uiText('字', 'chars');
    const countSuffix = charCount > 0 ? ` · ${charCount} ${unit}` : '';
    const cleanLabel = (customLabel || '').trim();
    const cleanDur = (durationText || '').trim();

    if (cleanLabel) {
      // Avoid duplicating duration if customLabel already contains it
      if (cleanDur && !cleanLabel.toLowerCase().includes(cleanDur.toLowerCase())) {
        return `${cleanLabel} · ${cleanDur}${countSuffix}`;
      }
      return `${cleanLabel}${countSuffix}`;
    }

    const base = uiText('思考过程', 'Thinking');
    if (cleanDur) {
      return `${base} · ${cleanDur}${countSuffix}`;
    }
    return `${base}${countSuffix}`;
  }

  function buildThinkingCardHtml(bodyMd, opts, placeholders) {
    const options = opts || {};
    const restoredBody = restoreCodePlaceholders(bodyMd || '', placeholders.codePlaceholders, placeholders.inlineCodePlaceholders);
    const trimmed = restoredBody.trim();
    const charCount = trimmed.length;
    const title = formatThinkingTitle(
      options.label || '',
      options.duration || '',
      charCount,
      !!options.preserveExactSummary
    );
    const collapsed = typeof options.collapsed === 'boolean'
      ? options.collapsed
      : !!renderOptions.defaultFoldThinking;
    const cardClass = collapsed ? 'thinking-card collapsed' : 'thinking-card';
    const ariaExpanded = collapsed ? 'false' : 'true';
    const hintText = collapsed ? uiText('展开', 'Show') : uiText('收起', 'Hide');
    const renderedInner = renderInnerRichMarkdown(trimmed, placeholders);

    return (
      `<div class="${cardClass}" data-thinking-card="1">` +
        `<button type="button" class="thinking-header" aria-expanded="${ariaExpanded}">` +
          `<span class="thinking-chevron" aria-hidden="true">▸</span>` +
          `<span class="thinking-icon" aria-hidden="true">✦</span>` +
          `<span class="thinking-title">${escapeHtml(title)}</span>` +
          `<span class="thinking-hint">${escapeHtml(hintText)}</span>` +
        `</button>` +
        `<div class="thinking-body-wrap">` +
          `<div class="thinking-body">` +
            `<div class="thinking-body-inner">${renderedInner}</div>` +
          `</div>` +
        `</div>` +
      `</div>`
    );
  }

  function pushDetailsCard(html, detailsPlaceholders) {
    const id = `@@DETAILSCARD_${detailsPlaceholders.length}@@`;
    detailsPlaceholders.push(html);
    return `\n\n${id}\n\n`;
  }

  function restoreCodePlaceholders(str, codePlaceholders, inlineCodePlaceholders) {
    let out = String(str || '');
    if (inlineCodePlaceholders && inlineCodePlaceholders.length > 0) {
      out = out.replace(/@@INLINECODE_(\d+)@@/g, function (_, idx) {
        return inlineCodePlaceholders[Number(idx)] || '';
      });
    }
    if (codePlaceholders && codePlaceholders.length > 0) {
      out = out.replace(/@@CODEBLOCK_(\d+)@@/g, function (_, idx) {
        return codePlaceholders[Number(idx)] || '';
      });
    }
    return out;
  }

  /**
   * Line-based fenced block scanner:
   * - Normal fenced code blocks (``` / ~~~) are protected as @@CODEBLOCK_n@@
   * - Fenced thinking blocks (```thinking / ```thought / ```reasoning / ```think, or ~~~ variants)
   *   are converted directly into smooth collapsible thinking cards.
   */
  function processFencedBlocks(text, placeholders) {
    const lines = text.split('\n');
    const out = [];
    const openRe = /^([ \t]{0,3})(`{3,}|~{3,})([^\n]*)$/;

    for (let i = 0; i < lines.length; i++) {
      const m = lines[i].match(openRe);
      if (!m) {
        out.push(lines[i]);
        continue;
      }

      const fenceSeq = m[2];
      const fenceChar = fenceSeq[0];
      const fenceLen = fenceSeq.length;
      const info = (m[3] || '').trim();

      // CommonMark rule: backtick fence info strings cannot contain backticks
      if (fenceChar === '`' && info.indexOf('`') !== -1) {
        out.push(lines[i]);
        continue;
      }

      const closeRe = new RegExp(`^[ \\t]{0,3}${fenceChar}{${fenceLen},}[ \\t]*$`);
      let closeIdx = -1;
      for (let j = i + 1; j < lines.length; j++) {
        if (closeRe.test(lines[j])) {
          closeIdx = j;
          break;
        }
      }

      const langToken = info.split(/\s+/)[0].toLowerCase();
      const isThinkingFence = /^(?:thinking|thought|reasoning|think)$/.test(langToken);

      if (closeIdx !== -1 && isThinkingFence) {
        const innerMd = lines.slice(i + 1, closeIdx).join('\n');
        const extraInfo = info.slice(langToken.length).trim();
        let duration = '';
        if (extraInfo) {
          const cleanedExtra = extraInfo.replace(/^[（(]|[）)]$/g, '').trim();
          if (cleanedExtra.length <= 32) duration = cleanedExtra;
        }
        const cardHtml = buildThinkingCardHtml(innerMd, { duration: duration }, placeholders);
        out.push(pushDetailsCard(cardHtml, placeholders.detailsPlaceholders).trim());
        i = closeIdx;
        continue;
      }

      // Protect normal fenced block (including unclosed fences to EOF)
      const endIdx = closeIdx !== -1 ? closeIdx : lines.length - 1;
      const block = lines.slice(i, endIdx + 1).join('\n');
      const id = `@@CODEBLOCK_${placeholders.codePlaceholders.length}@@`;
      placeholders.codePlaceholders.push(block);
      out.push(id);
      i = endIdx;
    }

    return out.join('\n');
  }

  /**
   * Protects inline backtick code spans on each line so inline references like `<think>`
   * or `$HOME` never trigger thinking-tag or LaTeX replacement.
   */
  function protectInlineCode(text, inlineCodePlaceholders) {
    return text.replace(/(`+)([^`\n]+?)\1/g, function (full) {
      const id = `@@INLINECODE_${inlineCodePlaceholders.length}@@`;
      inlineCodePlaceholders.push(full);
      return id;
    });
  }

  /**
   * Detects and converts Markdown blockquote (`>`) thinking blocks.
   * - When `renderOptions.treatBlockquoteAsThinking` is true (default), any contiguous leading `>` blockquote
   *   run with non-empty content is converted into a collapsible `.thinking-card` (preserving explicit header
   *   labels/durations when present, or using the default localized thinking header + char count otherwise).
   * - When `renderOptions.treatBlockquoteAsThinking` is false, only blockquote runs starting with an explicit
   *   thinking header (e.g. `> **思考过程**`, `> Thought for 12s`) are folded, leaving plain quotes as `<blockquote>`.
   */
  function processBlockquoteThinking(text, placeholders) {
    const lines = text.split('\n');
    const out = [];
    const bqLineRe = /^[ \t]{0,3}>[ \t]?(.*)$/;
    const treatAllBlockquotes = renderOptions.treatBlockquoteAsThinking !== false;

    let i = 0;
    while (i < lines.length) {
      if (!bqLineRe.test(lines[i])) {
        out.push(lines[i]);
        i++;
        continue;
      }

      // Collect contiguous blockquote run (stopping immediately at blank or non-">" line;
      // multi-paragraph thinking joined by bare ">" lines stays unified in one card).
      const runStart = i;
      const strippedLines = [];
      while (i < lines.length && bqLineRe.test(lines[i])) {
        const m = lines[i].match(bqLineRe);
        strippedLines.push(m[1]);
        i++;
      }

      // Find first non-empty line inside this blockquote run (skip completely empty ">" runs)
      let firstIdx = -1;
      for (let k = 0; k < strippedLines.length; k++) {
        if (strippedLines[k].trim().length > 0) {
          firstIdx = k;
          break;
        }
      }

      if (firstIdx === -1) {
        for (let k = runStart; k < i; k++) out.push(lines[k]);
        continue;
      }

      const headerInfo = parseThinkingHeaderLine(strippedLines[firstIdx], true);
      if (!headerInfo) {
        if (!treatAllBlockquotes) {
          for (let k = runStart; k < i; k++) out.push(lines[k]);
          continue;
        }

        const bodyMd = strippedLines.join('\n').trim();
        if (!bodyMd) {
          for (let k = runStart; k < i; k++) out.push(lines[k]);
          continue;
        }

        const cardHtml = buildThinkingCardHtml(bodyMd, {}, placeholders);
        out.push('');
        out.push(pushDetailsCard(cardHtml, placeholders.detailsPlaceholders).trim());
        out.push('');
        continue;
      }

      const bodyLines = [];
      if (headerInfo.inlineBody) {
        bodyLines.push(headerInfo.inlineBody);
      }
      for (let k = firstIdx + 1; k < strippedLines.length; k++) {
        bodyLines.push(strippedLines[k]);
      }

      // Handle exporters that insert a single blank line between a standalone "> **Thought for 12s**"
      // header line and the following "> ..." body blockquote.
      if (bodyLines.join('\n').trim().length === 0) {
        let look = i;
        let blankSkipped = 0;
        while (look < lines.length && lines[look].trim() === '' && blankSkipped < 2) {
          look++;
          blankSkipped++;
        }
        if (look < lines.length && bqLineRe.test(lines[look])) {
          while (look < lines.length && bqLineRe.test(lines[look])) {
            const m = lines[look].match(bqLineRe);
            bodyLines.push(m[1]);
            look++;
          }
          i = look;
        }
      }

      const bodyMd = bodyLines.join('\n').trim();
      if (!bodyMd) {
        // Empty thinking blockquote with no body — leave untouched
        for (let k = runStart; k < i; k++) out.push(lines[k]);
        continue;
      }

      const cardHtml = buildThinkingCardHtml(
        bodyMd,
        { label: headerInfo.label, duration: headerInfo.duration },
        placeholders
      );
      out.push('');
      out.push(pushDetailsCard(cardHtml, placeholders.detailsPlaceholders).trim());
      out.push('');
    }

    return out.join('\n');
  }

  /**
   * Detects heading-style and standalone bold/bracket-label thinking sections.
   */
  function processHeadingAndBoldThinking(text, placeholders) {
    const lines = text.split('\n');
    const out = [];
    const headingRe = /^(#{1,6})\s+(.+?)\s*$/;
    const standaloneBoldRe = /^(?:[💭🧠🤔💡✨✦]+\s*)?(?:\*\*|__|【)([^\n]+?)(?:\*\*|__|】)[:：]?\s*$/;

    let i = 0;
    while (i < lines.length) {
      const line = lines[i];

      // 1. Heading-style thinking section
      const hMatch = line.match(headingRe);
      if (hMatch) {
        const level = hMatch[1].length;
        const headingContent = hMatch[2].replace(/\s*#+\s*$/, '').trim();
        const headerInfo = parseThinkingHeaderLine(headingContent, false);
        if (headerInfo) {
          let j = i + 1;
          while (j < lines.length) {
            const nextLine = lines[j];
            const nextH = nextLine.match(headingRe);
            if (nextH && nextH[1].length <= level) break;
            if (isDividerLine(nextLine)) break;
            if (isExplicitAnswerMarker(nextLine)) break;
            j++;
          }
          const bodyMd = lines.slice(i + 1, j).join('\n').trim();
          if (bodyMd.length > 0) {
            const cardHtml = buildThinkingCardHtml(
              bodyMd,
              { label: headerInfo.label, duration: headerInfo.duration },
              placeholders
            );
            out.push('');
            out.push(pushDetailsCard(cardHtml, placeholders.detailsPlaceholders).trim());
            out.push('');
            i = j;
            continue;
          }
        }
      }

      // 2. Standalone bold / 【...】 thinking label (conservative: requires explicit boundary)
      if (standaloneBoldRe.test(line.trim())) {
        const headerInfo = parseThinkingHeaderLine(line.trim(), false);
        if (headerInfo) {
          let j = i + 1;
          let foundBoundary = false;
          while (j < lines.length) {
            const nextLine = lines[j];
            if (isDividerLine(nextLine) || isExplicitAnswerMarker(nextLine) || headingRe.test(nextLine)) {
              foundBoundary = true;
              break;
            }
            j++;
          }
          if (foundBoundary) {
            const bodyMd = lines.slice(i + 1, j).join('\n').trim();
            if (bodyMd.length > 0) {
              const cardHtml = buildThinkingCardHtml(
                bodyMd,
                { label: headerInfo.label, duration: headerInfo.duration },
                placeholders
              );
              out.push('');
              out.push(pushDetailsCard(cardHtml, placeholders.detailsPlaceholders).trim());
              out.push('');
              i = j;
              continue;
            }
          }
        }
      }

      out.push(line);
      i++;
    }

    return out.join('\n');
  }

  // Preprocess all thinking formats, <details>, and optional math extraction before markdown-it
  function preprocessMarkdown(raw) {
    const mathPlaceholders = [];
    const codePlaceholders = [];
    const inlineCodePlaceholders = [];
    const detailsPlaceholders = [];
    const placeholders = {
      codePlaceholders,
      inlineCodePlaceholders,
      detailsPlaceholders
    };

    // Normalize line endings first
    let text = (raw || '').replace(/\r\n/g, '\n').replace(/\r/g, '\n');

    // 1. Protect fenced code blocks (and convert fenced thinking blocks directly to thinking cards)
    text = processFencedBlocks(text, placeholders);

    // 1b. Protect inline backtick code spans so `<think>` or `$var` inside inline code is untouched
    text = protectInlineCode(text, inlineCodePlaceholders);

    // 2a. XML-like thinking tags (with or without attributes, case-insensitive, multiline)
    text = text.replace(
      /<(think|thinking|thought|reasoning|antThinking|reason)\b([^>]*)>([\s\S]*?)<\/\1\s*>/gi,
      function (full, tagName, attrs, inner) {
        if (/\/\s*$/.test(attrs || '')) return full; // self-closing empty tag
        const meta = extractAttrMetadata(attrs);
        const cardHtml = buildThinkingCardHtml(inner, { label: meta.label, duration: meta.duration }, placeholders);
        return pushDetailsCard(cardHtml, detailsPlaceholders);
      }
    );

    // 2b. HTML-entity escaped thinking tags (&lt;think&gt;...&lt;/think&gt;)
    text = text.replace(
      /&lt;(think|thinking|thought|reasoning|antThinking|reason)\b((?:(?!&gt;)[^<\n])*)&gt;([\s\S]*?)&lt;\/\1\s*&gt;/gi,
      function (full, tagName, attrs, inner) {
        if (/\/\s*$/.test(attrs || '')) return full;
        const meta = extractAttrMetadata(attrs);
        const cardHtml = buildThinkingCardHtml(inner, { label: meta.label, duration: meta.duration }, placeholders);
        return pushDetailsCard(cardHtml, detailsPlaceholders);
      }
    );

    // 2c. Gracefully handle unclosed <think>...</think> ONLY when clearly terminated by divider, heading, or answer header
    text = text.replace(
      /(^|\n)<(think|thinking|thought|reasoning|antThinking|reason)\b([^>]*)>\s*\n([\s\S]+?)(?=\n(?:[ \t]{0,3}(?:---+|\*\*\*+|___+)[ \t]*(?:\n|$)|#{1,6}\s|(?:\*\*|__|【)?(?:最终)?(?:正式回答|回答|回复|答案|Answer|Final\s+Answer|Response)(?:\*\*|__|】)?[:：]?\s*(?:\n|$)))/gi,
      function (full, lead, tagName, attrs, inner) {
        if (/\/\s*$/.test(attrs || '')) return full;
        if (/<\/(?:think|thinking|thought|reasoning|antThinking|reason)\s*>/i.test(inner)) return full;
        const meta = extractAttrMetadata(attrs);
        const cardHtml = buildThinkingCardHtml(inner, { label: meta.label, duration: meta.duration }, placeholders);
        return lead + pushDetailsCard(cardHtml, detailsPlaceholders);
      }
    );

    // 3. Existing <details ...>...</details> blocks (preserve <summary>, respect open or defaultFoldThinking)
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
      const isThinking = isThinkingSummaryText(summaryText);
      const collapsed = hasOpen ? false : (isThinking ? !!renderOptions.defaultFoldThinking : true);
      const cardHtml = buildThinkingCardHtml(
        bodyMd,
        { label: summaryText, collapsed: collapsed, preserveExactSummary: true },
        placeholders
      );
      return pushDetailsCard(cardHtml, detailsPlaceholders);
    });

    // 4. Markdown blockquote (`>`) thinking blocks
    text = processBlockquoteThinking(text, placeholders);

    // 5. Heading-style & standalone bold/bracket-label thinking sections
    text = processHeadingAndBoldThinking(text, placeholders);

    // 6. Extract LaTeX math only when enabled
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

    // 7. Restore inline code & fenced code blocks
    text = restoreCodePlaceholders(text, codePlaceholders, inlineCodePlaceholders);

    return { text, mathPlaceholders, detailsPlaceholders };
  }

  function renderInnerRichMarkdown(rawInner, outerPlaceholders) {
    if (!rawInner) return '';
    const innerMath = [];
    const innerFences = [];
    const innerInline = [];
    let t = rawInner;

    // Protect inner fenced blocks & inline code before inner LaTeX extraction
    t = t.replace(/(^|\n)([ \t]{0,3}(?:`{3,}|~{3,})[\s\S]*?\n[ \t]{0,3}(?:`{3,}|~{3,})[ \t]*)(?=\n|$)/g, function (m, lead, block) {
      const id = `@@IFENCE_${innerFences.length}@@`;
      innerFences.push(block);
      return lead + id;
    });
    t = t.replace(/(`+)([^`\n]+?)\1/g, function (full) {
      const id = `@@IINLINE_${innerInline.length}@@`;
      innerInline.push(full);
      return id;
    });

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

    t = t.replace(/@@IINLINE_(\d+)@@/g, function (_, idx) {
      return innerInline[Number(idx)] || '';
    });
    t = t.replace(/@@IFENCE_(\d+)@@/g, function (_, idx) {
      return innerFences[Number(idx)] || '';
    });

    let rendered = md.render(t);
    if (outerPlaceholders && outerPlaceholders.detailsPlaceholders && outerPlaceholders.detailsPlaceholders.length > 0) {
      rendered = rendered.replace(/<p>\s*@@DETAILSCARD_(\d+)@@\s*<\/p>|@@DETAILSCARD_(\d+)@@/g, function (_, i1, i2) {
        const idx = Number(i1 !== undefined ? i1 : i2);
        return outerPlaceholders.detailsPlaceholders[idx] || '';
      });
    }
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
    // Replace thinking/details placeholders (strip wrapping <p>...</p> added around standalone placeholder lines)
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
   * True hierarchical H1..H6 section nesting with smooth CSS-grid folding wrapper:
   * <div class="section-body-wrap"><div class="section-body">...</div></div>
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

        const bodyWrap = document.createElement('div');
        bodyWrap.className = 'section-body-wrap';
        const bodyDiv = document.createElement('div');
        bodyDiv.className = 'section-body';
        bodyWrap.appendChild(bodyDiv);

        section.appendChild(node);
        section.appendChild(bodyWrap);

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

    // Wire fold toggles ONLY on sections that actually contain meaningful content
    root.querySelectorAll('.md-section').forEach(function (section) {
      const heading = section.querySelector(':scope > .section-heading');
      const bodyWrap = section.querySelector(':scope > .section-body-wrap');
      const body = bodyWrap ? bodyWrap.querySelector(':scope > .section-body') : null;
      if (!heading || !bodyWrap || !body) return;

      const hasContent = Array.from(body.childNodes).some(function (child) {
        if (child.nodeType === 1) return true;
        if (child.nodeType === 3 && child.nodeValue && child.nodeValue.trim().length > 0) return true;
        return false;
      });

      if (!hasContent) {
        bodyWrap.remove();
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

    if (window.AndroidBridge && window.AndroidBridge.onTocReady) {
      window.AndroidBridge.onTocReady(JSON.stringify(tocItems), hasRoles);
    }
  }

  /**
   * Wire smooth collapsible thinking cards (.thinking-card > .thinking-header).
   */
  function bindThinkingCards() {
    root.querySelectorAll('.thinking-card[data-thinking-card="1"]').forEach(function (card) {
      const header = card.querySelector(':scope > .thinking-header');
      if (!header) return;
      header.addEventListener('click', function (ev) {
        ev.stopPropagation();
        const isCollapsed = card.classList.toggle('collapsed');
        header.setAttribute('aria-expanded', isCollapsed ? 'false' : 'true');
        const hint = header.querySelector('.thinking-hint');
        if (hint) {
          hint.textContent = isCollapsed ? uiText('展开', 'Show') : uiText('收起', 'Hide');
        }
      });
    });
  }

  /**
   * Converts Markdown task list items ("[ ] ", "[x] ", "[X] ") into refined styled checkboxes.
   */
  function enhanceTaskLists() {
    const taskRegex = /^(\s*)\[([ xX])\]([ \t]+|$)/;
    root.querySelectorAll('li').forEach(function (li) {
      if (li.closest('pre, code')) return;
      let targetContainer = li;
      let firstSignificant = null;
      for (let c = li.firstChild; c; c = c.nextSibling) {
        if (c.nodeType === 3 && !c.nodeValue.trim()) continue;
        firstSignificant = c;
        break;
      }
      if (!firstSignificant) return;
      if (firstSignificant.nodeType === 1 && firstSignificant.tagName === 'P') {
        targetContainer = firstSignificant;
        firstSignificant = null;
        for (let c = targetContainer.firstChild; c; c = c.nextSibling) {
          if (c.nodeType === 3 && !c.nodeValue.trim()) continue;
          firstSignificant = c;
          break;
        }
      }
      if (!firstSignificant || firstSignificant.nodeType !== 3) return;
      const match = firstSignificant.nodeValue.match(taskRegex);
      if (!match) return;

      const isChecked = match[2].toLowerCase() === 'x';
      firstSignificant.nodeValue = firstSignificant.nodeValue.slice(match[0].length);

      li.classList.add('task-list-item');
      if (isChecked) li.classList.add('is-checked');
      if (li.parentElement && (li.parentElement.tagName === 'UL' || li.parentElement.tagName === 'OL')) {
        li.parentElement.classList.add('contains-task-list');
      }

      const checkbox = document.createElement('span');
      checkbox.className = 'task-checkbox';
      checkbox.setAttribute('aria-hidden', 'true');
      targetContainer.insertBefore(checkbox, firstSignificant);
    });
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
          node.parentElement.closest('pre, code, script, style, .katex, .mermaid-card, mark, .code-header, .fold-toggle, .role-pill, .thinking-header, button, a, summary')
        ) {
          return NodeFilter.FILTER_REJECT;
        }
        return NodeFilter.FILTER_ACCEPT;
      }
    });

    const MAX_QUOTE_TEXT_NODES = 4000;
    const candidates = [];
    let n;
    while ((n = walker.nextNode())) {
      candidates.push(n);
      if (candidates.length >= MAX_QUOTE_TEXT_NODES) break;
    }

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

  function touchDistance(t0, t1) {
    const dx = t1.clientX - t0.clientX;
    const dy = t1.clientY - t0.clientY;
    return Math.sqrt(dx * dx + dy * dy);
  }

  function bindCodeZoomForCard(card) {
    const pre = card.querySelector('pre');
    if (pre && !pre.dataset.zoomBound) {
      pre.dataset.zoomBound = '1';
      let pinchActive = false;
      let startDist = 0;
      let startScale = 1.0;

      pre.addEventListener('touchstart', function (ev) {
        if (ev.touches.length === 2) {
          const dist = touchDistance(ev.touches[0], ev.touches[1]);
          if (dist > 4) {
            pinchActive = true;
            isPinchingCode = true;
            startDist = dist;
            startScale = currentCodeFontScale;
            ev.preventDefault();
            ev.stopPropagation();
            showCodeZoomToast(startScale, 0);
          }
        }
      }, { passive: false });

      pre.addEventListener('touchmove', function (ev) {
        if (pinchActive && ev.touches.length === 2) {
          ev.preventDefault();
          ev.stopPropagation();
          const dist = touchDistance(ev.touches[0], ev.touches[1]);
          if (startDist > 0) {
            const ratio = dist / startDist;
            const nextScale = Math.min(CODE_SCALE_MAX, Math.max(CODE_SCALE_MIN, startScale * ratio));
            applyCodeFontScale(nextScale, false, true);
            showCodeZoomToast(nextScale, 0);
          }
        }
      }, { passive: false });

      function endPinch(ev) {
        if (pinchActive && ev.touches.length < 2) {
          pinchActive = false;
          isPinchingCode = false;
          const snapped = clampCodeScale(currentCodeFontScale, false);
          applyCodeFontScale(snapped, true, false);
          showCodeZoomToast(snapped, 900);
        }
      }

      pre.addEventListener('touchend', endPinch, { passive: true });
      pre.addEventListener('touchcancel', endPinch, { passive: true });
      pre.addEventListener('scroll', function () { updateCodeScrollFade(card); }, { passive: true });
      requestAnimationFrame(function () { updateCodeScrollFade(card); });
    }

    const zoomBtn = card.querySelector('.code-zoom-btn');
    if (zoomBtn && !zoomBtn.dataset.zoomBound) {
      zoomBtn.dataset.zoomBound = '1';
      zoomBtn.addEventListener('click', function (ev) {
        ev.stopPropagation();
        applyCodeFontScale(1.0, true, false);
        showCodeZoomToast(1.0, 900);
      });
    }
  }

  function bindCodeBlockZoom() {
    root.querySelectorAll('.code-card').forEach(function (card) {
      bindCodeZoomForCard(card);
    });
  }

  async function renderMermaidDiagrams() {
    const cards = root.querySelectorAll('.mermaid-card');
    if (!renderOptions.enableMermaid || !window.mermaid || cards.length === 0) {
      window.__creaminiRenderReady = true;
      return;
    }
    try {
      window.mermaid.initialize({
        startOnLoad: false,
        securityLevel: 'strict',
        theme: currentThemeDark ? 'dark' : 'neutral'
      });
    } catch (e) {
      window.__creaminiRenderReady = true;
      return;
    }

    try {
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
          card.innerHTML =
            `<div class="code-header">` +
              `<span class="code-lang">MERMAID (FALLBACK)</span>` +
              `<div class="code-actions"><button class="code-zoom-btn" type="button" style="display:none">100%</button></div>` +
            `</div>` +
            `<div class="code-scroll-wrap"><pre><code>${escapeHtml(src)}</code></pre></div>`;
          bindCodeZoomForCard(card);
          updateCodeZoomButtons(currentCodeFontScale);
        }
      }
    } finally {
      window.__creaminiRenderReady = true;
    }
  }

  // ---------------------------------------------------------------------------
  // Cross-Node Text Indexer, Selection Reporter & Annotation Highlighter
  // ---------------------------------------------------------------------------

  const SKIP_HIGHLIGHT_SELECTOR =
    'script, style, svg, .mermaid-card, .code-header, .thinking-header, .fold-toggle, .role-pill, .katex-mathml, .code-ln, .code-zoom-toast, .reader-zoom-reset-btn, .md-img-error-badge';

  const BLOCK_BOUNDARY_SELECTOR =
    'p, li, div, h1, h2, h3, h4, h5, h6, blockquote, tr, td, th, pre, section, article, dt, dd';

  const ALLOWED_HL_COLORS = {
    yellow: true,
    pink: true,
    red: true,
    green: true,
    blue: true,
    purple: true
  };

  function sanitizeHighlightColorKey(rawKey) {
    const k = String(rawKey || 'yellow').trim().toLowerCase();
    return ALLOWED_HL_COLORS[k] ? k : 'yellow';
  }

  function normalizeWhitespace(str) {
    return String(str || '').trim().replace(/\s+/g, ' ');
  }

  function collectHighlightableTextNodes(container) {
    const nodes = [];
    const walker = document.createTreeWalker(container, NodeFilter.SHOW_TEXT, {
      acceptNode: function (node) {
        const parent = node.parentElement;
        if (parent && parent.closest(SKIP_HIGHLIGHT_SELECTOR)) {
          return NodeFilter.FILTER_REJECT;
        }
        if (!node.nodeValue || node.nodeValue.length === 0) {
          return NodeFilter.FILTER_SKIP;
        }
        return NodeFilter.FILTER_ACCEPT;
      }
    });
    let n;
    while ((n = walker.nextNode())) {
      nodes.push(n);
    }
    return nodes;
  }

  function closestBlockAncestor(node) {
    const el = node && node.parentElement;
    if (!el || !el.closest) return null;
    return el.closest(BLOCK_BOUNDARY_SELECTOR);
  }

  function buildTextIndex(container) {
    const textNodes = collectHighlightableTextNodes(container);
    const segments = [];
    const rawParts = [];
    let rawOffset = 0;
    let prevBlock = null;
    let prevEndsWithWs = true;

    for (let i = 0; i < textNodes.length; i++) {
      const node = textNodes[i];
      const val = node.nodeValue || '';
      if (val.length === 0) continue;

      const curBlock = closestBlockAncestor(node);
      const startsWithWs = /^\s/.test(val);
      if (
        rawOffset > 0 &&
        prevBlock &&
        curBlock &&
        prevBlock !== curBlock &&
        !prevEndsWithWs &&
        !startsWithWs
      ) {
        rawParts.push('\n');
        rawOffset += 1;
      }

      const start = rawOffset;
      const end = start + val.length;
      segments.push({ node: node, start: start, end: end });
      rawParts.push(val);
      rawOffset = end;
      prevBlock = curBlock;
      prevEndsWithWs = /\s$/.test(val);
    }

    const rawText = rawParts.join('');
    let normText = '';
    const normToRawStart = [];
    const normToRawEnd = [];
    let pendingWsStart = -1;

    for (let i = 0; i < rawText.length; i++) {
      const ch = rawText[i];
      if (/\s/.test(ch)) {
        if (normText.length > 0 && pendingWsStart === -1) {
          pendingWsStart = i;
        }
      } else {
        if (pendingWsStart !== -1) {
          normText += ' ';
          normToRawStart.push(pendingWsStart);
          normToRawEnd.push(i);
          pendingWsStart = -1;
        }
        normText += ch;
        normToRawStart.push(i);
        normToRawEnd.push(i + 1);
      }
    }

    return {
      rawText: rawText,
      segments: segments,
      normText: normText,
      normToRawStart: normToRawStart,
      normToRawEnd: normToRawEnd
    };
  }

  function commonSuffixScore(actual, expected) {
    const a = normalizeWhitespace(actual);
    const b = normalizeWhitespace(expected);
    if (!a || !b) return 0;
    let i = a.length - 1;
    let j = b.length - 1;
    let matched = 0;
    while (i >= 0 && j >= 0 && a[i] === b[j]) {
      matched++;
      i--;
      j--;
    }
    return matched;
  }

  function commonPrefixScore(actual, expected) {
    const a = normalizeWhitespace(actual);
    const b = normalizeWhitespace(expected);
    if (!a || !b) return 0;
    const len = Math.min(a.length, b.length);
    let matched = 0;
    while (matched < len && a[matched] === b[matched]) {
      matched++;
    }
    return matched;
  }

  function scoreAnnotationCandidate(rawText, rawStart, rawEnd, ann) {
    let score = 0;
    const expectedPrefix = ann.prefixContext || '';
    const expectedSuffix = ann.suffixContext || '';

    if (expectedPrefix) {
      const lookback = Math.max(48, expectedPrefix.length * 2);
      const actualPrefix = rawText.slice(Math.max(0, rawStart - lookback), rawStart);
      score += commonSuffixScore(actualPrefix, expectedPrefix) * 10;
    }

    if (expectedSuffix) {
      const lookahead = Math.max(48, expectedSuffix.length * 2);
      const actualSuffix = rawText.slice(rawEnd, Math.min(rawText.length, rawEnd + lookahead));
      score += commonPrefixScore(actualSuffix, expectedSuffix) * 10;
    }

    if (typeof ann.startOffset === 'number' && ann.startOffset >= 0) {
      const dist = Math.abs(rawStart - ann.startOffset);
      score += Math.max(0, 50 - dist * 0.25);
      if (dist === 0) score += 25;
    }

    return score;
  }

  function findBestAnnotationRange(index, ann) {
    const rawQuote = String(ann && ann.quoteText ? ann.quoteText : '');
    if (!rawQuote.trim()) return null;

    const candidates = [];

    // 1. Exact substring search across flattened rawText
    let searchPos = 0;
    while (searchPos <= index.rawText.length - rawQuote.length) {
      const idx = index.rawText.indexOf(rawQuote, searchPos);
      if (idx === -1) break;
      candidates.push({ rawStart: idx, rawEnd: idx + rawQuote.length });
      searchPos = idx + 1;
    }

    // 2. Fallback: whitespace-normalized search mapped back via normToRawStart / normToRawEnd
    if (candidates.length === 0) {
      const normQuote = normalizeWhitespace(rawQuote);
      if (normQuote && normQuote.length <= index.normText.length) {
        let nPos = 0;
        while (nPos <= index.normText.length - normQuote.length) {
          const nIdx = index.normText.indexOf(normQuote, nPos);
          if (nIdx === -1) break;
          const rawStart = index.normToRawStart[nIdx];
          const rawEnd = index.normToRawEnd[nIdx + normQuote.length - 1];
          if (typeof rawStart === 'number' && typeof rawEnd === 'number' && rawEnd > rawStart) {
            candidates.push({ rawStart: rawStart, rawEnd: rawEnd });
          }
          nPos = nIdx + 1;
        }
      }
    }

    if (candidates.length === 0) return null;
    if (candidates.length === 1) return candidates[0];

    let best = candidates[0];
    let bestScore = scoreAnnotationCandidate(index.rawText, best.rawStart, best.rawEnd, ann);
    for (let i = 1; i < candidates.length; i++) {
      const cand = candidates[i];
      const sc = scoreAnnotationCandidate(index.rawText, cand.rawStart, cand.rawEnd, ann);
      if (sc > bestScore) {
        best = cand;
        bestScore = sc;
      }
    }
    return best;
  }

  function wrapRangeAcrossTextNodes(segments, rawStart, rawEnd, colorKey, annId, hasComment) {
    const safeColor = sanitizeHighlightColorKey(colorKey);
    const intersecting = [];

    for (let i = 0; i < segments.length; i++) {
      const seg = segments[i];
      if (seg.end <= rawStart) continue;
      if (seg.start >= rawEnd) break;
      const nodeLen = seg.node && seg.node.nodeValue ? seg.node.nodeValue.length : 0;
      const sliceStart = Math.max(0, rawStart - seg.start);
      const sliceEnd = Math.min(nodeLen, rawEnd - seg.start);
      if (sliceEnd > sliceStart) {
        intersecting.push({ node: seg.node, sliceStart: sliceStart, sliceEnd: sliceEnd });
      }
    }

    if (intersecting.length === 0) return false;

    const safeAnnId = String(annId || '');
    // Mutate DOM in reverse document order so splitting never invalidates earlier segments
    for (let i = intersecting.length - 1; i >= 0; i--) {
      const item = intersecting[i];
      const node = item.node;
      if (!node || !node.parentNode) continue;

      let targetNode = node;
      if (item.sliceEnd < targetNode.nodeValue.length) {
        targetNode.splitText(item.sliceEnd);
      }
      if (item.sliceStart > 0) {
        targetNode = targetNode.splitText(item.sliceStart);
      }

      // Skip wrapping pure inter-block newline formatting nodes (preserve inline spaces!)
      if (
        intersecting.length > 1 &&
        /^[\r\n\s]+$/.test(targetNode.nodeValue) &&
        /[\r\n]/.test(targetNode.nodeValue)
      ) {
        continue;
      }

      const mark = document.createElement('mark');
      mark.className = `ai-hl hl-${safeColor}${hasComment ? ' has-comment' : ''}`;
      mark.dataset.annId = safeAnnId;
      mark.addEventListener('click', function (ev) {
        const sel = window.getSelection();
        if (sel && sel.toString().trim().length > 0) return;
        ev.stopPropagation();
        if (window.AndroidBridge && window.AndroidBridge.onAnnotationClicked) {
          window.AndroidBridge.onAnnotationClicked(safeAnnId);
        }
      });

      targetNode.parentNode.insertBefore(mark, targetNode);
      mark.appendChild(targetNode);
    }

    return true;
  }

  function clearAnnotationMarks() {
    const parentsToNormalize = new Set();
    let marks = root.querySelectorAll('mark.ai-hl');
    while (marks.length > 0) {
      for (const mark of marks) {
        const parent = mark.parentNode;
        if (!parent) continue;
        while (mark.firstChild) {
          parent.insertBefore(mark.firstChild, mark);
        }
        parent.removeChild(mark);
        parentsToNormalize.add(parent);
      }
      marks = root.querySelectorAll('mark.ai-hl');
    }
    parentsToNormalize.forEach(function (parent) {
      if (parent && parent.isConnected && parent.normalize) {
        parent.normalize();
      }
    });
  }

  function applyAnnotations(annotations) {
    if (!Array.isArray(annotations) || annotations.length === 0) return;
    for (let i = 0; i < annotations.length; i++) {
      const ann = annotations[i];
      if (!ann || !ann.quoteText || !String(ann.quoteText).trim()) continue;
      // Rebuild index per annotation so overlapping or adjacent annotations never see stale Text nodes
      const index = buildTextIndex(root);
      const best = findBestAnnotationRange(index, ann);
      if (!best) continue;
      wrapRangeAcrossTextNodes(
        index.segments,
        best.rawStart,
        best.rawEnd,
        ann.highlightColorKey || 'yellow',
        ann.id,
        !!(ann.comment && String(ann.comment).trim().length > 0)
      );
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
  let touchSelTimer = null;

  function resolveSelectionOffsets(range, index) {
    if (!range || !index || index.segments.length === 0) return null;
    let firstSeg = null;
    let lastSeg = null;

    for (let i = 0; i < index.segments.length; i++) {
      const seg = index.segments[i];
      let hits = false;
      try {
        hits = range.intersectsNode(seg.node);
      } catch (e) {
        hits = false;
      }
      if (!hits) continue;

      // Ignore edge-touched segments where selection ends at offset 0 or starts at node length
      if (seg.node === range.endContainer && range.endOffset === 0) continue;
      if (seg.node === range.startContainer && range.startOffset >= (seg.node.nodeValue || '').length) continue;

      if (!firstSeg) firstSeg = seg;
      lastSeg = seg;
    }

    if (!firstSeg || !lastSeg) return null;

    let rawStart = firstSeg.node === range.startContainer
      ? firstSeg.start + range.startOffset
      : firstSeg.start;
    let rawEnd = lastSeg.node === range.endContainer
      ? lastSeg.start + range.endOffset
      : lastSeg.end;

    rawStart = Math.max(0, Math.min(index.rawText.length, rawStart));
    rawEnd = Math.max(rawStart, Math.min(index.rawText.length, rawEnd));

    while (rawStart < rawEnd && /\s/.test(index.rawText[rawStart])) rawStart++;
    while (rawEnd > rawStart && /\s/.test(index.rawText[rawEnd - 1])) rawEnd--;

    if (rawEnd <= rawStart) return null;
    return { rawStart: rawStart, rawEnd: rawEnd };
  }

  function reportSelectionNow() {
    if (!window.AndroidBridge || !window.AndroidBridge.onSelectionChanged) return;
    const sel = window.getSelection();
    if (!sel || sel.rangeCount === 0 || sel.isCollapsed) {
      window.AndroidBridge.onSelectionChanged('', '', '', 0);
      return;
    }
    const text = sel.toString().trim();
    if (!text) {
      window.AndroidBridge.onSelectionChanged('', '', '', 0);
      return;
    }

    const range = sel.getRangeAt(0);
    const index = buildTextIndex(root);
    let offsets = resolveSelectionOffsets(range, index);
    if (!offsets) {
      offsets = findBestAnnotationRange(index, { quoteText: text, prefixContext: '', suffixContext: '', startOffset: 0 });
    }
    if (!offsets) {
      window.AndroidBridge.onSelectionChanged('', '', '', 0);
      return;
    }

    const prefix = index.rawText.slice(Math.max(0, offsets.rawStart - 32), offsets.rawStart);
    const suffix = index.rawText.slice(offsets.rawEnd, Math.min(index.rawText.length, offsets.rawEnd + 32));
    window.AndroidBridge.onSelectionChanged(text, prefix, suffix, offsets.rawStart);
  }

  document.addEventListener('selectionchange', function () {
    clearTimeout(selTimer);
    selTimer = setTimeout(reportSelectionNow, 120);
  });

  document.addEventListener('touchend', function () {
    if (isPinchingCode || isPinchingReader) return;
    clearTimeout(touchSelTimer);
    touchSelTimer = setTimeout(function () {
      const sel = window.getSelection();
      if (sel && !sel.isCollapsed && sel.toString().trim().length > 0) {
        reportSelectionNow();
      }
    }, 200);
  }, { passive: true });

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

    // Expand any collapsed ancestor thinking card when a search match is inside it
    let thinkingAncestor = target.closest('.thinking-card');
    while (thinkingAncestor) {
      if (thinkingAncestor.classList.contains('collapsed')) {
        thinkingAncestor.classList.remove('collapsed');
        const header = thinkingAncestor.querySelector(':scope > .thinking-header');
        if (header) {
          header.setAttribute('aria-expanded', 'true');
          const hint = header.querySelector('.thinking-hint');
          if (hint) {
            hint.textContent = uiText('收起', 'Hide');
          }
        }
      }
      thinkingAncestor = thinkingAncestor.parentElement
        ? thinkingAncestor.parentElement.closest('.thinking-card')
        : null;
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
        if (next && typeof next === 'object') {
          Object.keys(next).forEach(function (k) {
            if (next[k] !== undefined) {
              renderOptions[k] = next[k];
            }
          });
        }
        document.body.classList.toggle('code-wrap-lines', !!renderOptions.codeWrapLines);
        if (!isPinchingCode && next && typeof next.codeFontScale === 'number') {
          applyCodeFontScale(next.codeFontScale, false, false);
        }
      } catch (e) {
        // ignore invalid options payload
      }
    },

    setCodeFontScale: function (scale) {
      applyCodeFontScale(scale, false, false);
    },

    setReaderZoom: function (scale) {
      applyReaderZoom(scale, false);
    },

    resetReaderZoom: function () {
      applyReaderZoom(1.0, false);
    },

    requestImageAtIndex: function (idx) {
      sendImageToAndroid(idx);
    },

    renderFromBridge: function (annotationsJson, initialProgress) {
      let fullMarkdown = '';
      try {
        const bridge = window.AndroidBridge;
        if (bridge && typeof bridge.getPendingMarkdownLength === 'function' && typeof bridge.getPendingMarkdownSlice === 'function') {
          const totalLen = Number(bridge.getPendingMarkdownLength()) || 0;
          if (totalLen > 0) {
            const chunkSize = 131072;
            const parts = [];
            for (let offset = 0; offset < totalLen; offset += chunkSize) {
              const slice = bridge.getPendingMarkdownSlice(offset, chunkSize);
              if (typeof slice === 'string' && slice.length > 0) {
                parts.push(slice);
              } else {
                break;
              }
            }
            fullMarkdown = parts.join('');
          }
        } else if (bridge && typeof bridge.getPendingMarkdown === 'function') {
          fullMarkdown = String(bridge.getPendingMarkdown() || '');
        }
      } catch (e) {
        // fallback safely to whatever was read
      }
      this.render(fullMarkdown, annotationsJson, initialProgress);
    },

    render: function (markdownText, annotationsJson, initialProgress) {
      window.__creaminiRenderReady = false;
      mermaidCounter = 0;
      lastRenderedMarkdown = typeof markdownText === 'string' ? markdownText : String(markdownText || '');
      try {
        cachedAnnotations = annotationsJson ? JSON.parse(annotationsJson) : [];
      } catch (e) {
        cachedAnnotations = [];
      }

      document.body.classList.toggle('code-wrap-lines', !!renderOptions.codeWrapLines);

      let mermaidHandledReady = false;
      try {
        try {
          const pre = preprocessMarkdown(lastRenderedMarkdown);
          const rawHtml = md.render(pre.text);
          root.innerHTML = hydratePlaceholders(rawHtml, pre.mathPlaceholders, pre.detailsPlaceholders);
        } catch (renderErr) {
          root.innerHTML = '<pre style="white-space:pre-wrap;word-break:break-word;">' + escapeHtml(lastRenderedMarkdown) + '</pre>';
        }

        try { structureSectionsAndToc(); } catch (e) { /* ignore */ }
        try { enhanceTaskLists(); } catch (e) { /* ignore */ }
        try { bindThinkingCards(); } catch (e) { /* ignore */ }
        if (lastRenderedMarkdown.length <= 350000) {
          try { applyQuoteHighlighting(); } catch (e) { /* ignore */ }
        }
        try { bindCopyButtons(); } catch (e) { /* ignore */ }
        try { bindCodeBlockZoom(); } catch (e) { /* ignore */ }
        try { bindReaderBodyPinchZoom(); } catch (e) { /* ignore */ }
        try { bindImageInteractions(); } catch (e) { /* ignore */ }
        try { applyCodeFontScale(renderOptions.codeFontScale, false, false); } catch (e) { /* ignore */ }
        try { applyAnnotations(cachedAnnotations); } catch (e) { /* ignore */ }

        try {
          const maybePromise = renderMermaidDiagrams();
          mermaidHandledReady = true;
          if (maybePromise && typeof maybePromise.catch === 'function') {
            maybePromise.catch(function () {
              window.__creaminiRenderReady = true;
            });
          }
        } catch (e) {
          window.__creaminiRenderReady = true;
        }

        if (typeof initialProgress === 'number' && initialProgress > 0.01) {
          setTimeout(function () {
            const maxScroll = Math.max(0, document.documentElement.scrollHeight - window.innerHeight);
            window.scrollTo(0, Math.round(maxScroll * initialProgress));
          }, 120);
        }
      } catch (e) {
        window.__creaminiRenderReady = true;
      } finally {
        if (!mermaidHandledReady) {
          window.__creaminiRenderReady = true;
        }
      }
    },

    setAnnotations: function (annotationsJson) {
      try {
        cachedAnnotations = typeof annotationsJson === 'string'
          ? (annotationsJson ? JSON.parse(annotationsJson) : [])
          : (Array.isArray(annotationsJson) ? annotationsJson : []);
      } catch (e) {
        cachedAnnotations = [];
      }
      clearAnnotationMarks();
      applyAnnotations(cachedAnnotations);
    },

    refreshAnnotations: function (annotationsJson) {
      this.setAnnotations(annotationsJson);
    },

    clearSelection: function () {
      clearTimeout(selTimer);
      clearTimeout(touchSelTimer);
      try {
        const sel = window.getSelection();
        if (sel) sel.removeAllRanges();
      } catch (e) {
        // ignore
      }
    },

    scrollToAnnotation: function (annId) {
      if (!annId) return;
      const targetId = String(annId);
      const allMarks = Array.from(root.querySelectorAll('mark.ai-hl')).filter(function (m) {
        return m.dataset.annId === targetId;
      });
      if (allMarks.length === 0) return;
      const first = allMarks[0];

      // Expand any collapsed ancestor .md-section
      let sec = first.closest('.md-section');
      while (sec) {
        sec.classList.remove('collapsed');
        sec = sec.parentElement ? sec.parentElement.closest('.md-section') : null;
      }

      // Expand any collapsed ancestor .thinking-card
      let card = first.closest('.thinking-card');
      while (card) {
        if (card.classList.contains('collapsed')) {
          card.classList.remove('collapsed');
          const header = card.querySelector(':scope > .thinking-header');
          if (header) {
            header.setAttribute('aria-expanded', 'true');
            const hint = header.querySelector('.thinking-hint');
            if (hint) hint.textContent = uiText('收起', 'Hide');
          }
        }
        card = card.parentElement ? card.parentElement.closest('.thinking-card') : null;
      }

      first.scrollIntoView({ behavior: 'smooth', block: 'center' });
      allMarks.forEach(function (m) {
        m.classList.remove('ann-flash');
        void m.offsetWidth;
        m.classList.add('ann-flash');
      });
      setTimeout(function () {
        allMarks.forEach(function (m) {
          m.classList.remove('ann-flash');
        });
      }, 1400);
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
