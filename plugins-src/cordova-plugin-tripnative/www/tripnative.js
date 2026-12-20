var exec = require('cordova/exec');
var P = 'TripNative';
module.exports = {
  init:        function (ok, err) { exec(ok, err, P, 'init', []); },
  once:        function (ok, err) { exec(ok, err, P, 'once', []); },
  watch:       function (ok, err) { exec(ok, err, P, 'watch', []); },
  unwatch:     function ()        { exec(null, null, P, 'unwatch', []); },
  start:       function (o, ok, err) { exec(ok, err, P, 'start', [o || {}]); },
  stop:        function ()        { exec(null, null, P, 'stop', []); },
  update:      function (o)       { exec(null, null, P, 'update', [o || {}]); },
  speak:       function (t)       { exec(null, null, P, 'speak', [String(t || '')]); },
  stopSpeak:   function ()        { exec(null, null, P, 'stopSpeak', []); },
  keepAwake:   function (b)       { exec(null, null, P, 'keepAwake', [!!b]); },
  showOnLock:  function (b)       { exec(null, null, P, 'showOnLock', [!!b]); },
  ignoreBattery: function ()      { exec(null, null, P, 'ignoreBattery', []); },
  moveToBack:  function ()        { exec(null, null, P, 'moveToBack', []); }
};
