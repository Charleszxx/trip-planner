// Usage: node patch-index.js
// Adds the lines the Android app needs to www/index.html. Safe to run more than once.
const fs = require('fs');
const f = 'www/index.html';
if (!fs.existsSync(f)) { console.error('Put your HTML file at ' + f + ' first.'); process.exit(1); }
let h = fs.readFileSync(f, 'utf8');
if (!/<\/head>/i.test(h) || !/<\/body>/i.test(h)) { console.error('Could not find </head> or </body>.'); process.exit(1); }
if (!h.includes('js/native-shim.js')) {
  h = h.replace(/<\/head>/i, '<script src="cordova.js"></script>\n<script src="js/native-shim.js"></script>\n</head>');
}
if (!h.includes('js/native-bridge.js')) {
  h = h.replace(/<\/body>/i, '<script src="js/native-bridge.js"></script>\n</body>');
}
if (!h.includes('js/native-fix.js')) {
  h = h.replace(/<\/body>/i, '<script src="js/native-fix.js"></script>\n</body>');
}
fs.writeFileSync(f, h);
console.log('Patched ' + f);
