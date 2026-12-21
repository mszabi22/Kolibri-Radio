// A VERSION fájl és a package.json verziója nem térhet el egymástól.
const assert = require('assert');
const fs = require('fs');
const path = require('path');
const v = fs.readFileSync(path.join(__dirname, '..', '..', 'VERSION'), 'utf8').trim();
const p = JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'package.json'), 'utf8')).version;
assert.strictEqual(p, v, `package.json (${p}) és VERSION (${v}) eltér: futtasd a scripts/set-version.sh-t`);
console.log('Verzió-teszt rendben:', v);
