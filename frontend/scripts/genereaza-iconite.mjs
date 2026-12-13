// Generează iconițele PNG ale PWA din geometria lui public/icon.svg, fără dependențe externe
// (doar node:zlib și node:fs). Rulare: `node scripts/genereaza-iconite.mjs` din frontend/.
// - icon-<n>.png: purpose "any" (colțuri rotunjite, fundal transparent)
// - icon-maskable-<n>.png: purpose "maskable" (fundal plin, crucea în zona sigură de 80%)
// - apple-touch-icon.png: 180x180, fundal plin (iOS rotunjește singur colțurile)
import { deflateSync } from 'node:zlib';
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const ROSU = [0xb9, 0x1c, 0x1c];
const ALB = [0xff, 0xff, 0xff];
const DIR_PUBLIC = join(dirname(fileURLToPath(import.meta.url)), '..', 'public');

const TABEL_CRC = new Uint32Array(256).map((_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});

function crc32(buf) {
  let c = 0xffffffff;
  for (const b of buf) c = TABEL_CRC[(c ^ b) & 0xff] ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function chunk(tip, date) {
  const lungime = Buffer.alloc(4);
  lungime.writeUInt32BE(date.length);
  const tipSiDate = Buffer.concat([Buffer.from(tip, 'ascii'), date]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(tipSiDate));
  return Buffer.concat([lungime, tipSiDate, crc]);
}

function png(latime, inaltime, rgba) {
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(latime, 0);
  ihdr.writeUInt32BE(inaltime, 4);
  ihdr[8] = 8; // bit depth
  ihdr[9] = 6; // RGBA
  const brut = Buffer.alloc((latime * 4 + 1) * inaltime);
  for (let y = 0; y < inaltime; y++) {
    brut[y * (latime * 4 + 1)] = 0; // filtru None
    rgba.copy(brut, y * (latime * 4 + 1) + 1, y * latime * 4, (y + 1) * latime * 4);
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(brut, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

/** true dacă punctul (x, y) e în dreptunghiul rotunjit (coordonate în spațiul 128x128 al SVG-ului). */
function inDreptunghiRotunjit(x, y, rx0, ry0, w, h, r) {
  if (x < rx0 || x > rx0 + w || y < ry0 || y > ry0 + h) return false;
  const cx = Math.min(Math.max(x, rx0 + r), rx0 + w - r);
  const cy = Math.min(Math.max(y, ry0 + r), ry0 + h - r);
  return (x - cx) ** 2 + (y - cy) ** 2 <= r * r;
}

function deseneaza(dimensiune, { fundalPlin, scalaCruce }) {
  const rgba = Buffer.alloc(dimensiune * dimensiune * 4);
  const SS = 4; // supersampling 4x4 pentru margini netede
  for (let py = 0; py < dimensiune; py++) {
    for (let px = 0; px < dimensiune; px++) {
      let acoperireFundal = 0;
      let acoperireCruce = 0;
      for (let sy = 0; sy < SS; sy++) {
        for (let sx = 0; sx < SS; sx++) {
          const x = ((px + (sx + 0.5) / SS) / dimensiune) * 128;
          const y = ((py + (sy + 0.5) / SS) / dimensiune) * 128;
          const inFundal = fundalPlin || inDreptunghiRotunjit(x, y, 0, 0, 128, 128, 28);
          if (!inFundal) continue;
          acoperireFundal++;
          // Crucea din SVG, scalată în jurul centrului (64, 64)
          const ux = 64 + (x - 64) / scalaCruce;
          const uy = 64 + (y - 64) / scalaCruce;
          if (inDreptunghiRotunjit(ux, uy, 52, 24, 24, 80, 6) || inDreptunghiRotunjit(ux, uy, 24, 52, 80, 24, 6)) {
            acoperireCruce++;
          }
        }
      }
      const total = SS * SS;
      const alfa = acoperireFundal / total;
      const amestec = acoperireFundal ? acoperireCruce / acoperireFundal : 0;
      const i = (py * dimensiune + px) * 4;
      for (let c = 0; c < 3; c++) {
        rgba[i + c] = Math.round(ROSU[c] * (1 - amestec) + ALB[c] * amestec);
      }
      rgba[i + 3] = Math.round(alfa * 255);
    }
  }
  return png(dimensiune, dimensiune, rgba);
}

const iesiri = [
  ['icon-192.png', 192, { fundalPlin: false, scalaCruce: 1 }],
  ['icon-512.png', 512, { fundalPlin: false, scalaCruce: 1 }],
  ['icon-maskable-192.png', 192, { fundalPlin: true, scalaCruce: 0.8 }],
  ['icon-maskable-512.png', 512, { fundalPlin: true, scalaCruce: 0.8 }],
  ['apple-touch-icon.png', 180, { fundalPlin: true, scalaCruce: 0.85 }],
];

for (const [nume, dimensiune, optiuni] of iesiri) {
  writeFileSync(join(DIR_PUBLIC, nume), deseneaza(dimensiune, optiuni));
  console.log(`scris public/${nume}`);
}
