/* Loaded in <head>, BEFORE the app's own scripts.
   Inside the Android app it swaps the browser's GPS and voice for the native ones,
   so the original app code runs unchanged but keeps working in the background.
   In a normal browser (no Cordova) it does nothing. */
(function () {
  if (!window.cordova) return;

  /* ---------- GPS ---------- */
  var ready = false, queue = [];
  document.addEventListener('deviceready', function () {
    ready = true; queue.splice(0).forEach(function (f) { f(); });
  }, false);
  var run = function (f) { ready ? f() : queue.push(f); };

  var perr = function (c) {
    c = typeof c === 'number' ? c : 2;
    return { code: c, message: c === 1 ? 'Permission denied' : c === 3 ? 'Timeout' : 'Position unavailable',
             PERMISSION_DENIED: 1, POSITION_UNAVAILABLE: 2, TIMEOUT: 3 };
  };
  var toPos = function (o) {
    return { coords: { latitude: o.lat, longitude: o.lng, accuracy: o.acc, altitude: null, altitudeAccuracy: null,
                       heading: o.hd >= 0 ? o.hd : null, speed: o.spd >= 0 ? o.spd : null },
             timestamp: o.t || Date.now() };
  };
  var watchers = {}, wn = 0, watching = false;

  var geo = {
    getCurrentPosition: function (ok, err) {
      run(function () {
        TripNative.once(function (p) { ok(toPos(p)); }, function (e) { err && err(perr(e)); });
      });
    },
    watchPosition: function (ok, err) {
      var id = ++wn; watchers[id] = { ok: ok, err: err };
      run(function () {
        if (watching) return;
        watching = true;
        TripNative.watch(function (p) {
          var pos = toPos(p);
          Object.keys(watchers).forEach(function (k) { watchers[k].ok(pos); });
        }, function (e) {
          watching = false;
          Object.keys(watchers).forEach(function (k) { watchers[k].err && watchers[k].err(perr(e)); });
        });
      });
      return id;
    },
    clearWatch: function (id) {
      delete watchers[id];
      if (!Object.keys(watchers).length && watching) { watching = false; run(function () { TripNative.unwatch(); }); }
    }
  };
  try { Object.defineProperty(navigator, 'geolocation', { value: geo, configurable: true }); } catch (e) {}

  /* ---------- Text to speech ---------- */
  var orig = window.speechSynthesis;
  var tts = {
    speak: function (u) {
      if (window.TripNative) TripNative.speak(u && u.text);
      else if (orig) orig.speak(u);
    },
    cancel: function () {
      if (window.TripNative) TripNative.stopSpeak();
      else if (orig) orig.cancel();
    },
    getVoices: function () { return []; },
    speaking: false, pending: false, paused: false
  };
  try { Object.defineProperty(window, 'speechSynthesis', { value: tts, configurable: true }); } catch (e) {}
})();
