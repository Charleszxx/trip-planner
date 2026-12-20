/* Loaded last. Makes map centering robust on phones + adds a diagnostics box (Settings > bottom). */
(function () {
  var dbg = { err: [] };
  function note(s) { dbg.err.push(String(s).slice(0, 90)); if (dbg.err.length > 4) dbg.err.shift(); upd(); }
  addEventListener('error', function (e) { note((e.message || 'error') + ' @' + (e.lineno || '?')); });
  addEventListener('unhandledrejection', function (e) { note('promise: ' + (e.reason && e.reason.message || e.reason)); });

  /* 1. a drawing error must never leave the canvas half-drawn */
  var draw0 = draw;
  draw = function () {
    try {
      if (!isFinite(view.lat) || !isFinite(view.lng) || !isFinite(view.z)) { view = { lat: 10.3157, lng: 123.8854, z: 12 }; note('view reset (NaN)'); }
      draw0();
    } catch (e) {
      note('draw: ' + e.message);
      try { cx.setTransform(DPR, 0, 0, DPR, 0, 0); } catch (_) {}
    }
  };

  /* 2. ignore garbage GPS fixes */
  var onPos0 = onPos;
  onPos = function (p) {
    if (!p || !isFinite(p.lat) || !isFinite(p.lng) || Math.abs(p.lat) > 90) return;
    if (!p.sim && p.acc > 3000) return;
    onPos0(p);
  };

  /* 3. re-measure the screen whenever it really changes (keyboard, rotation, system bars) */
  var lastW = 0, lastH = 0;
  function remeasure() {
    var w = cv.clientWidth, h = cv.clientHeight;
    if (w !== lastW || h !== lastH) { lastW = w; lastH = h; resize(); }
  }
  try { new ResizeObserver(remeasure).observe(cv); } catch (e) {}
  if (window.visualViewport) visualViewport.addEventListener('resize', remeasure);
  addEventListener('orientationchange', function () { setTimeout(remeasure, 250); });
  document.addEventListener('deviceready', function () { setTimeout(remeasure, 100); setTimeout(function () { resize(); }, 800); }, false);
  document.addEventListener('resume', function () { setTimeout(remeasure, 200); }, false);

  /* 4. after a route is set, fit it again once the layout has settled */
  var fitRoute0 = fitRoute;
  fitRoute = function () {
    fitRoute0();
    [250, 800, 1800].forEach(function (t) {
      setTimeout(function () { if (autoFit && !nav.on && cur()) fit(); }, t);
    });
  };

  /* 5. Start: lock the camera on my position */
  var startNav0 = startNav;
  startNav = async function () {
    await startNav0();
    if (nav.on && me) {
      view = { lat: me.lat, lng: me.lng, z: 17 };
      dp = { lat: me.lat, lng: me.lng };
      if (typeof calcNA === 'function') calcNA();
      draw();
    }
  };

  /* 6. diagnostics */
  var pre = document.createElement('pre');
  pre.style.cssText = 'font:11px/1.35 ui-monospace,monospace;white-space:pre-wrap;margin:14px 0 0;padding:8px;border:1px solid var(--bd);border-radius:10px;color:var(--mu);overflow-wrap:anywhere';
  $('dl').after(pre);
  function f(p) { return p ? p.lat.toFixed(4) + ',' + p.lng.toFixed(4) : 'none'; }
  function upd() {
    try {
      var a = anc();
      pre.textContent = ['Fix build 8',
        'screen ' + W + 'x' + H + ' dpr ' + DPR + ' inner ' + innerWidth + 'x' + innerHeight,
        'view ' + view.lat.toFixed(4) + ',' + view.lng.toFixed(4) + ' z' + view.z,
        'anchor ' + Math.round(a[0]) + ',' + Math.round(a[1]),
        'me ' + (me ? f(me) + ' acc ' + Math.round(me.acc) + 'm' : 'none'),
        'A ' + f(A) + '  dest ' + f(dest),
        'errors: ' + (dbg.err.join(' | ') || 'none')].join('\n');
    } catch (e) { pre.textContent = 'diag error ' + e.message; }
  }
  $('bset').addEventListener('click', function () { upd(); });
  setInterval(function () { if ($('drawer').classList.contains('open')) upd(); }, 1500);
  upd();
})();
