// A Chromium sandbox-kapcsolóit az indításkor, a háttérfolyamatok létrehozása előtt kell megkapnia.
// Ezért az indítófájlt egy kis burkoló szkripttel cseréljük le (AppImage-ben a chrome-sandbox nem kap SUID-jogot,
// az újabb Ubuntu/Mint rendszereken pedig a felhasználói névtér is korlátozott).
const fs = require('fs');
const path = require('path');

exports.default = async function afterPack(ctx) {
  if (ctx.electronPlatformName !== 'linux') return;
  const exe = path.join(ctx.appOutDir, 'android-radio');
  fs.renameSync(exe, exe + '.bin');
  fs.writeFileSync(exe, [
    '#!/bin/bash',
    'HERE="$(dirname "$(readlink -f "$0")")"',
    'exec "$HERE/android-radio.bin" --no-sandbox --disable-dev-shm-usage --class=android-radio "$@"',
    ''
  ].join('\n'), { mode: 0o755 });
};
