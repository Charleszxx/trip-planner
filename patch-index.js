// Usage: node patch-index.js
// Adds the 3 lines the Android app needs to www/index.html. Safe to run more than once.
const fs = require('fs');
const f = 'www/index.html';
if (!fs.existsSync(f)) { console.error('Put your HTML file at ' + f + ' first.'); process.exit(1); }
let h = fs.readFileSync(f, 'utf8');
if (h.includes('js/native-shim.js')) { console.log('Already patched.'); process.exit(0); }
const head = '<script src="cordova.js"></script>\n<script src="js/native-shim.js"></script>\n';
const tail = '<script src="js/native-bridge.js"></script>\n';
if (!/<\/head>/i.test(h) || !/<\/body>/i.test(h)) { console.error('Could not find </head> or </body>.'); process.exit(1); }
h = h.replace(/<\/head>/i, head + '</head>').replace(/<\/body>/i, tail + '</body>');
fs.writeFileSync(f, h);
console.log('Patched ' + f);
