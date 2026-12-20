/* Loaded at the END of <body>. Connects the app to the Android service, notification and widget. */
(function () {
  if (!window.cordova) return;
  var N = function () { return window.TripNative; };
  var asked = false;

  document.addEventListener('deviceready', function () {
    N().init();                      // asks for location (+ notification on Android 13+)
    document.addEventListener('backbutton', function () {
      if ($('drawer').classList.contains('open')) { $('drawer').classList.remove('open'); return; }
      N().moveToBack();              // keep navigating in the background
    }, false);
  }, false);

  /* what the notification + widget should say */
  function payload() {
    var c = car(), fl = fuelNow(), pct = Math.round(fl / c.tank * 100), low = fl <= c.lRes + .01;
    var o = {
      low: low,
      wFuel: 'Fuel ' + f1(fl) + ' L · ' + pct + '%',
      wRange: 'Range ' + Math.round(fl * c.k) + ' km'
    };
    var r = nav.on ? cur() : null;
    if (r) {
      var rem = Math.max(0, r.km - nav.prog), min = r.km ? r.min * rem / r.km : 0;
      var eta = new Date(Date.now() + min * 60000).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' });
      var ban = document.querySelector('#banner b'), bt = document.querySelector('#banner>div:last-child>div'),
          nx = document.querySelector('#sbody .nxt');
      o.wLeft = 'Left ' + fd(rem);
      o.title = fd(rem) + ' left · ETA ' + eta;
      o.text = 'Fuel ' + f1(fl) + ' L (' + pct + '%) · Range ' + Math.round(fl * c.k) + ' km' + (low ? ' · LOW FUEL' : '');
      o.big = [ban && bt ? ban.textContent + ' ' + bt.textContent : '', nx ? nx.textContent.trim() : '']
              .filter(Boolean).join('\n');
    } else {
      o.wLeft = 'Full tank ' + Math.round(c.full) + ' km';
    }
    return o;
  }

  /* update while navigating (at most every 2 s) */
  var last = 0;
  var baseRN = renderNav;
  renderNav = function () {
    baseRN();
    var t = Date.now();
    if (N() && nav.on && t - last > 2000) { last = t; N().update(payload()); }
  };

  /* update the widget when idle */
  var idleT = 0, baseR = render;
  render = function () {
    baseR();
    if (!N() || nav.on) return;
    clearTimeout(idleT);
    idleT = setTimeout(function () { N() && N().update(payload()); }, 600);
  };

  /* start / stop the foreground service together with navigation */
  var baseStart = startNav;
  startNav = async function () {
    await baseStart();
    if (!N() || !nav.on) return;
    N().start(payload());
    N().keepAwake(true);
    N().showOnLock(true);
    if (!asked) {                    // ask once to be exempt from battery optimisation
      asked = true;
      try { if (!localStorage.getItem('tp-batt')) { localStorage.setItem('tp-batt', '1'); N().ignoreBattery(); } }
      catch (e) { N().ignoreBattery(); }
    }
  };
  var baseEnd = endNav;
  endNav = function () {
    if (N()) { N().stop(); N().keepAwake(false); N().showOnLock(false); }
    baseEnd();
  };
})();
