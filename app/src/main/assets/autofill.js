/**
 * VisaAutoFill JavaScript Injection Script
 * Target portal: https://bangladesh.nic.in/ (Visa Status Enquiry)
 *
 * Uses native HTMLInputElement value setter + input/change event dispatch
 * so values register with both classic HTML forms and JS-validated fields.
 * Communicates strictly with the local Android @JavascriptInterface "VisaBridge".
 */
(function () {
  'use strict';

  var nativeInputValueSetter = (function () {
    try {
      var desc = Object.getOwnPropertyDescriptor(window.HTMLInputElement.prototype, 'value');
      return desc && typeof desc.set === 'function' ? desc.set : null;
    } catch (e) {
      return null;
    }
  })();

  function normalizeText(value) {
    return (value || '').toString().toLowerCase().replace(/\s+/g, ' ').trim();
  }

  function isVisible(el) {
    if (!el || !el.getBoundingClientRect) return false;
    var style = window.getComputedStyle(el);
    if (style.display === 'none' || style.visibility === 'hidden' || style.opacity === '0') {
      return false;
    }
    var rect = el.getBoundingClientRect();
    return rect.width > 0 && rect.height > 0;
  }

  /**
   * Sets an input's value via the native prototype setter and dispatches
   * synthetic input/change/blur events.
   */
  function setNativeValue(element, value) {
    if (!element) return false;
    var strVal = value == null ? '' : String(value);
    try {
      element.focus();
    } catch (e) {}

    if (nativeInputValueSetter) {
      nativeInputValueSetter.call(element, strVal);
    } else {
      element.value = strVal;
    }

    // Also update attribute for portals that read DOM attributes directly
    try {
      element.setAttribute('value', strVal);
    } catch (e) {}

    ['input', 'change', 'keyup'].forEach(function (eventName) {
      try {
        var evt = new Event(eventName, { bubbles: true, cancelable: true });
        element.dispatchEvent(evt);
      } catch (e) {
        try {
          var legacy = document.createEvent('Event');
          legacy.initEvent(eventName, true, true);
          element.dispatchEvent(legacy);
        } catch (err) {}
      }
    });

    try {
      element.blur();
    } catch (e) {}

    return true;
  }

  /**
   * Gathers human-readable context text for an input element (attributes,
   * associated <label>, wrapping <label>, and preceding table cell / sibling).
   */
  function getFieldTextHints(input) {
    var parts = [
      input.id,
      input.name,
      input.placeholder,
      input.getAttribute('aria-label'),
      input.title,
      input.className
    ];

    if (input.id) {
      try {
        var label = document.querySelector('label[for="' + CSS.escape(input.id) + '"]');
        if (label) parts.push(label.textContent);
      } catch (e) {
        var allLabels = document.querySelectorAll('label');
        for (var i = 0; i < allLabels.length; i++) {
          if (allLabels[i].getAttribute('for') === input.id) {
            parts.push(allLabels[i].textContent);
          }
        }
      }
    }

    var parentLabel = input.closest && input.closest('label');
    if (parentLabel) parts.push(parentLabel.textContent);

    // Classic NIC table layout: <tr><td>Application Id*</td><td><input></td></tr>
    var td = input.closest && input.closest('td');
    if (td && td.previousElementSibling) {
      parts.push(td.previousElementSibling.textContent);
    }
    var tr = input.closest && input.closest('tr');
    if (tr) {
      var firstCell = tr.querySelector('td, th');
      if (firstCell && firstCell !== td) {
        parts.push(firstCell.textContent);
      }
    }

    // Immediate previous sibling (div/span/label layout)
    var prev = input.previousElementSibling;
    if (prev && prev.tagName !== 'IMG') {
      parts.push(prev.textContent);
    }

    return normalizeText(parts.join(' '));
  }

  function findInputByKeywords(directKeywords, labelKeywords, excludeKeywords) {
    var inputs = Array.prototype.slice.call(
      document.querySelectorAll('input:not([type="hidden"]):not([type="submit"]):not([type="button"]):not([type="checkbox"]):not([type="radio"]):not([type="reset"]):not([type="image"])')
    );

    var candidates = inputs.filter(isVisible);
    if (candidates.length === 0) candidates = inputs;

    // Pass 1: exact attribute match on id / name / placeholder
    for (var i = 0; i < candidates.length; i++) {
      var el = candidates[i];
      var attrText = normalizeText([el.id, el.name, el.placeholder, el.getAttribute('aria-label')].join(' '));
      if (hasAny(attrText, excludeKeywords)) continue;
      if (hasAny(attrText, directKeywords)) return el;
    }

    // Pass 2: label / table cell / sibling text match
    for (var j = 0; j < candidates.length; j++) {
      var el2 = candidates[j];
      var hintText = getFieldTextHints(el2);
      if (hasAny(hintText, excludeKeywords)) continue;
      if (hasAny(hintText, labelKeywords)) return el2;
    }

    return null;
  }

  function hasAny(haystack, keywords) {
    if (!keywords || !keywords.length) return false;
    for (var i = 0; i < keywords.length; i++) {
      if (haystack.indexOf(keywords[i]) !== -1) return true;
    }
    return false;
  }

  function findApplicationIdInput() {
    return findInputByKeywords(
      ['application_id', 'applicationid', 'appid', 'app_id', 'file_no', 'fileno', 'webfileno', 'web_file', 'ref_no'],
      ['application id', 'application no', 'web file', 'file no', 'app id'],
      ['passport', 'captcha', 'security', 'above text']
    );
  }

  function findPassportInput() {
    return findInputByKeywords(
      ['passport_no', 'passportno', 'passport_num', 'passportnum', 'passport', 'ppt_no', 'pptno'],
      ['passport no', 'passport number', 'passport'],
      ['application', 'captcha', 'security', 'above text']
    );
  }

  function findCaptchaInput() {
    return findInputByKeywords(
      ['captcha', 'txtcaptcha', 'verify_code', 'verifycode', 'security_code', 'securitycode', 'captchacode', 'seccode', 'ans'],
      ['enter above text', 'above text', 'captcha', 'verification code', 'security code', 'type the code', 'enter code', 'characters shown'],
      ['application', 'passport', 'web file']
    );
  }

  function findCaptchaImage() {
    var imgs = Array.prototype.slice.call(document.querySelectorAll('img'));
    var captchaKeywords = ['captcha', 'securimage', 'verify', 'security', 'kaptcha', 'imgcap', 'code.jsp', 'captchaimage', 'captcha.'];

    // Pass 1: attribute match on img
    for (var i = 0; i < imgs.length; i++) {
      var img = imgs[i];
      if (!isVisible(img)) continue;
      var meta = normalizeText([img.id, img.name, img.alt, img.title, img.className, img.getAttribute('src')].join(' '));
      // Ignore small refresh icons next to captcha
      var rect = img.getBoundingClientRect();
      if (rect.width < 60 || rect.height < 20) continue;
      if (hasAny(meta, captchaKeywords)) return img;
    }

    // Pass 2: image positioned immediately above/near the captcha text input
    var captchaInput = findCaptchaInput();
    if (captchaInput) {
      var inputRect = captchaInput.getBoundingClientRect();
      var bestImg = null;
      var bestScore = Number.MAX_VALUE;
      for (var j = 0; j < imgs.length; j++) {
        var candidate = imgs[j];
        if (!isVisible(candidate)) continue;
        var r = candidate.getBoundingClientRect();
        // Captcha images are typically landscape rectangles (width 80..420, height 25..150)
        if (r.width < 70 || r.width > 450 || r.height < 24 || r.height > 160) continue;
        var verticalGap = inputRect.top - r.bottom;
        var horizontalDelta = Math.abs(inputRect.left - r.left);
        if (verticalGap >= -20 && verticalGap < 220 && horizontalDelta < 220) {
          var score = Math.abs(verticalGap) + horizontalDelta * 0.5;
          if (score < bestScore) {
            bestScore = score;
            bestImg = candidate;
          }
        }
      }
      if (bestImg) return bestImg;
    }

    return null;
  }

  function findRefreshControl(captchaImg) {
    var refreshKeywords = ['refresh', 'reload', 'new code', 'regenerate', 'change image', 'captcha_refresh', 'btnrefresh'];
    var controls = Array.prototype.slice.call(document.querySelectorAll('a, button, input[type="button"], input[type="image"], img, span, i'));

    for (var i = 0; i < controls.length; i++) {
      var el = controls[i];
      if (!isVisible(el)) continue;
      if (el === captchaImg) continue;
      var meta = normalizeText([
        el.id,
        el.name,
        el.className,
        el.title,
        el.alt,
        el.getAttribute('aria-label'),
        el.getAttribute('onclick'),
        el.getAttribute('src'),
        el.textContent
      ].join(' '));
      if (hasAny(meta, refreshKeywords)) {
        return el;
      }
    }

    // Fallback: small clickable icon directly below or beside the captcha image
    if (captchaImg) {
      var cr = captchaImg.getBoundingClientRect();
      for (var j = 0; j < controls.length; j++) {
        var c = controls[j];
        if (!isVisible(c) || c === captchaImg) continue;
        var r = c.getBoundingClientRect();
        var isSmallIcon = r.width >= 14 && r.width <= 48 && r.height >= 14 && r.height <= 48;
        var nearCaptcha =
          r.top >= cr.top - 10 &&
          r.top <= cr.bottom + 60 &&
          r.left >= cr.left - 20 &&
          r.left <= cr.right + 70;
        var clickable = c.tagName === 'A' || c.tagName === 'BUTTON' || c.getAttribute('onclick') || (c.parentElement && (c.parentElement.tagName === 'A' || c.parentElement.getAttribute('onclick')));
        if (isSmallIcon && nearCaptcha && clickable) {
          return c;
        }
      }
    }
    return null;
  }

  function findSubmitButton() {
    var preferred = ['check status', 'submit', 'search', 'verify', 'proceed', 'get status'];
    var controls = Array.prototype.slice.call(
      document.querySelectorAll('button, input[type="submit"], input[type="button"], a.btn')
    );

    // Avoid clicking "Advanced search" when "Check Status" is present
    var bestMatch = null;
    var bestPriority = 999;

    for (var i = 0; i < controls.length; i++) {
      var el = controls[i];
      if (!isVisible(el)) continue;
      var text = normalizeText(el.value || el.textContent || el.getAttribute('aria-label') || el.id || el.name);
      if (!text) continue;
      if (text.indexOf('advanced') !== -1 || text.indexOf('reset') !== -1 || text.indexOf('clear') !== -1 || text.indexOf('cancel') !== -1) {
        continue;
      }
      for (var p = 0; p < preferred.length; p++) {
        if (text.indexOf(preferred[p]) !== -1 && p < bestPriority) {
          bestPriority = p;
          bestMatch = el;
          break;
        }
      }
    }
    if (bestMatch) return bestMatch;

    // Fallback to native submit button inside the form containing passport input
    var passportInput = findPassportInput() || findCaptchaInput();
    if (passportInput && passportInput.form) {
      return passportInput.form.querySelector('input[type="submit"], button[type="submit"], button:not([type])');
    }
    return document.querySelector('input[type="submit"], button[type="submit"]');
  }

  function captureCaptchaDataUrl(img) {
    if (!img || !img.complete || img.naturalWidth === 0) return '';
    try {
      var scale = 2; // Upscale slightly for sharp zoomed display
      var width = img.naturalWidth || img.width;
      var height = img.naturalHeight || img.height;
      var canvas = document.createElement('canvas');
      canvas.width = Math.max(1, width * scale);
      canvas.height = Math.max(1, height * scale);
      var ctx = canvas.getContext('2d');
      ctx.fillStyle = '#FFFFFF';
      ctx.fillRect(0, 0, canvas.width, canvas.height);
      ctx.imageSmoothingEnabled = false;
      ctx.drawImage(img, 0, 0, canvas.width, canvas.height);
      return canvas.toDataURL('image/png');
    } catch (e) {
      // Cross-origin tainted canvas: return empty so Android crops WebView bitmap via rect
      return '';
    }
  }

  function notifyBridge(method, payload) {
    try {
      if (window.VisaBridge && typeof window.VisaBridge[method] === 'function') {
        window.VisaBridge[method](JSON.stringify(payload));
      }
    } catch (e) {}
  }

  function detectCaptcha(shouldScroll) {
    var img = findCaptchaImage();
    if (!img) {
      notifyBridge('onCaptchaFound', {
        found: false,
        dataUrl: '',
        rect: null,
        hasRefreshControl: false,
        hasSubmitButton: !!findSubmitButton()
      });
      return false;
    }

    if (shouldScroll) {
      try {
        img.scrollIntoView({ block: 'center', behavior: 'instant' });
      } catch (e) {
        try {
          img.scrollIntoView(true);
        } catch (err) {}
      }
    }

    var sendPayload = function () {
      var rect = img.getBoundingClientRect();
      var dataUrl = captureCaptchaDataUrl(img);
      notifyBridge('onCaptchaFound', {
        found: true,
        dataUrl: dataUrl,
        rect: {
          left: rect.left,
          top: rect.top,
          right: rect.right,
          bottom: rect.bottom,
          width: rect.width,
          height: rect.height
        },
        devicePixelRatio: window.devicePixelRatio || 1,
        viewportWidth: window.innerWidth || document.documentElement.clientWidth || 1,
        viewportHeight: window.innerHeight || document.documentElement.clientHeight || 1,
        hasRefreshControl: !!findRefreshControl(img),
        hasSubmitButton: !!findSubmitButton()
      });
    };

    if (img.complete && img.naturalWidth > 0) {
      setTimeout(sendPayload, shouldScroll ? 180 : 40);
    } else {
      img.addEventListener('load', function onLoad() {
        img.removeEventListener('load', onLoad);
        sendPayload();
      });
      setTimeout(sendPayload, 800);
    }
    return true;
  }

  function fillForm(applicationId, passportNo, autoDetectCaptcha) {
    var appInput = findApplicationIdInput();
    var passportInput = findPassportInput();

    var appFilled = appInput ? setNativeValue(appInput, applicationId) : false;
    var passportFilled = passportInput ? setNativeValue(passportInput, passportNo) : false;

    var captchaImg = findCaptchaImage();
    notifyBridge('onAutofillResult', {
      appIdFilled: appFilled,
      passportFilled: passportFilled,
      captchaFound: !!captchaImg,
      pageUrl: window.location.href
    });

    if (autoDetectCaptcha && (appFilled || passportFilled || captchaImg)) {
      setTimeout(function () {
        detectCaptcha(true);
      }, 300);
    }

    return {
      appIdFilled: appFilled,
      passportFilled: passportFilled,
      captchaFound: !!captchaImg
    };
  }

  function refreshCaptcha() {
    var img = findCaptchaImage();
    var btn = findRefreshControl(img);
    if (btn) {
      try {
        btn.click();
      } catch (e) {}
      setTimeout(function () {
        detectCaptcha(false);
      }, 900);
      return true;
    }

    if (img && img.src) {
      try {
        var url = new URL(img.src, window.location.href);
        url.searchParams.set('_vf_t', String(Date.now()));
        img.src = url.toString();
        setTimeout(function () {
          detectCaptcha(false);
        }, 900);
        return true;
      } catch (e) {
        var sep = img.src.indexOf('?') === -1 ? '?' : '&';
        img.src = img.src + sep + '_vf_t=' + Date.now();
        setTimeout(function () {
          detectCaptcha(false);
        }, 900);
        return true;
      }
    }
    return false;
  }

  function fillCaptchaAndSubmit(captchaText, autoSubmit) {
    var captchaInput = findCaptchaInput();
    var filled = captchaInput ? setNativeValue(captchaInput, captchaText) : false;
    var clicked = false;

    if (filled && autoSubmit) {
      var submitBtn = findSubmitButton();
      if (submitBtn) {
        setTimeout(function () {
          try {
            submitBtn.click();
          } catch (e) {}
        }, 120);
        clicked = true;
      } else if (captchaInput && captchaInput.form) {
        try {
          captchaInput.form.submit();
          clicked = true;
        } catch (e) {}
      }
    }

    notifyBridge('onCaptchaSubmitResult', {
      captchaFilled: filled,
      submitClicked: clicked
    });
    return {
      captchaFilled: filled,
      submitClicked: clicked
    };
  }

  // Expose safe API namespace for evaluateJavascript() calls
  window.VisaAutoFill = {
    version: '1.0',
    fillForm: fillForm,
    detectCaptcha: detectCaptcha,
    refreshCaptcha: refreshCaptcha,
    fillCaptchaAndSubmit: fillCaptchaAndSubmit
  };
})();
