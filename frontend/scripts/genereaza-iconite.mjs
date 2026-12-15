// Generează iconițele PNG ale PWA din geometria lui public/icon.svg (capul lui Grivei într-un
// pin de locație portocaliu reflectorizant pe fundal bleumarin profund — fără crucea roșie),
// fără dependențe externe (doar node:zlib și node:fs).
// Rulare: `node scripts/genereaza-iconite.mjs` din frontend/.
import { deflateSync } from 'node:zlib';
import { writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { dirname, join } from 'node:path';

const BLEUMARIN = [0x0f, 0x17, 0x2a];      // #0f172a
const PORTOCALIU = [0xea, 0x58, 0x0c];     // #ea580c
const PORTOCALIU_CALD = [0xfd, 0xba, 0x74]; // #fdba74
const CREM = [0xff, 0xf7, 0xed];           // #fff7ed
const ALB_RECE = [0xf8, 0xfa, 0xfc];       // #f8fafc
const REFLECTOR = [0xfd, 0xe6, 0x8a];      // #fde68a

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
  ihdr[8] = 8;
  ihdr[9] = 6;
  const brut = Buffer.alloc((latime * 4 + 1) * inaltime);
  for (let y = 0; y < inaltime; y++) {
    brut[y * (latime * 4 + 1)] = 0;
    rgba.copy(brut, y * (latime * 4 + 1) + 1, y * latime * 4, (y + 1) * latime * 4);
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk('IHDR', ihdr),
    chunk('IDAT', deflateSync(brut, { level: 9 })),
    chunk('IEND', Buffer.alloc(0)),
  ]);
}

function inDreptunghiRotunjit(x, y, rx0, ry0, w, h, r) {
  if (x < rx0 || x > rx0 + w || y < ry0 || y > ry0 + h) return false;
  const cx = Math.min(Math.max(x, rx0 + r), rx0 + w - r);
  const cy = Math.min(Math.max(y, ry0 + r), ry0 + h - r);
  return (x - cx) ** 2 + (y - cy) ** 2 <= r * r;
}

function inElipsa(x, y, cx, cy, rx, ry) {
  return ((x - cx) / rx) ** 2 + ((y - cy) / ry) ** 2 <= 1;
}

function semnTriunghi(px, py, ax, ay, bx, by) {
  return (px - bx) * (ay - by) - (ax - bx) * (py - by);
}

function inTriunghi(px, py, ax, ay, bx, by, cx, cy) {
  const d1 = semnTriunghi(px, py, ax, ay, bx, by);
  const d2 = semnTriunghi(px, py, bx, by, cx, cy);
  const d3 = semnTriunghi(px, py, cx, cy, ax, ay);
  const areNeg = d1 < 0 || d2 < 0 || d3 < 0;
  const arePoz = d1 > 0 || d2 > 0 || d3 > 0;
  return !(areNeg && arePoz);
}

/** Pin de locație centrat la (64, 53) cu vârful la (64, 111). */
function inPinLocatie(x, y) {
  if (inElipsa(x, y, 64, 53, 37.5, 37.5)) return true;
  return inTriunghi(x, y, 30.5, 69.5, 97.5, 69.5, 64, 111.5);
}

/** Returnează culoarea RGB a unui eșantion în spațiul 128x128 (sau null în afara fundalului). */
function culoareEsantion(x, y, fundalPlin, scalaEmblema) {
  const inFundal = fundalPlin || inDreptunghiRotunjit(x, y, 0, 0, 128, 128, 28);
  if (!inFundal) return null;

  const ux = 64 + (x - 64) / scalaEmblema;
  const uy = 64 + (y - 64) / scalaEmblema;

  if (!inPinLocatie(ux, uy)) {
    return BLEUMARIN;
  }

  let culoare = PORTOCALIU;

  // Dungă reflectorizantă pe conul pinului
  if (uy >= 84.5 && uy <= 90.5 && Math.abs(ux - 64) <= 17) {
    culoare = REFLECTOR;
  }

  // Fereastra circulară a pinului
  if (inElipsa(ux, uy, 64, 53, 26, 26)) {
    culoare = CREM;
  }

  // Urechile ciulite ale lui Grivei (stânga și dreapta)
  if (
    inTriunghi(ux, uy, 43, 43, 47, 23, 58, 36) ||
    inTriunghi(ux, uy, 85, 43, 81, 23, 70, 36)
  ) {
    culoare = BLEUMARIN;
  }
  if (
    inTriunghi(ux, uy, 46.5, 40.5, 48.8, 28, 55.5, 36.2) ||
    inTriunghi(ux, uy, 81.5, 40.5, 79.2, 28, 72.5, 36.2)
  ) {
    culoare = PORTOCALIU_CALD;
  }

  // Contur și cap Grivei
  if (inElipsa(ux, uy, 64, 55, 20.2, 18.2)) {
    culoare = BLEUMARIN;
  }
  if (inElipsa(ux, uy, 64, 55, 17.8, 15.8)) {
    culoare = ALB_RECE;
    if (uy < 48.5 && inElipsa(ux, uy, 64, 43.5, 13, 6)) {
      culoare = PORTOCALIU_CALD;
    }
  }

  // Botul și trufa
  if (inElipsa(ux, uy, 64, 61.5, 8.5, 6.2)) {
    culoare = PORTOCALIU_CALD;
  }
  if (inElipsa(ux, uy, 64, 59.2, 3.8, 2.6)) {
    culoare = BLEUMARIN;
  }

  // Ochii atenți
  if (inElipsa(ux, uy, 56.5, 53, 2.8, 2.8) || inElipsa(ux, uy, 71.5, 53, 2.8, 2.8)) {
    culoare = BLEUMARIN;
  }

  return culoare;
}

function deseneaza(dimensiune, { fundalPlin, scalaEmblema }) {
  const rgba = Buffer.alloc(dimensiune * dimensiune * 4);
  const SS = 4; // supersampling 4x4 pentru margini netede
  for (let py = 0; py < dimensiune; py++) {
    for (let px = 0; px < dimensiune; px++) {
      let r = 0;
      let g = 0;
      let b = 0;
      let acoperite = 0;
      for (let sy = 0; sy < SS; sy++) {
        for (let sx = 0; sx < SS; sx++) {
          const x = ((px + (sx + 0.5) / SS) / dimensiune) * 128;
          const y = ((py + (sy + 0.5) / SS) / dimensiune) * 128;
          const c = culoareEsantion(x, y, fundalPlin, scalaEmblema);
          if (!c) continue;
          acoperite++;
          r += c[0];
          g += c[1];
          b += c[2];
        }
      }
      const i = (py * dimensiune + px) * 4;
      if (acoperite > 0) {
        rgba[i] = Math.round(r / acoperite);
        rgba[i + 1] = Math.round(g / acoperite);
        rgba[i + 2] = Math.round(b / acoperite);
        rgba[i + 3] = Math.round((acoperite / (SS * SS)) * 255);
      }
    }
  }
  return png(dimensiune, dimensiune, rgba);
}

const iesiri = [
  ['icon-192.png', 192, { fundalPlin: false, scalaEmblema: 1 }],
  ['icon-512.png', 512, { fundalPlin: false, scalaEmblema: 1 }],
  ['icon-maskable-192.png', 192, { fundalPlin: true, scalaEmblema: 0.78 }],
  ['icon-maskable-512.png', 512, { fundalPlin: true, scalaEmblema: 0.78 }],
  ['apple-touch-icon.png', 180, { fundalPlin: true, scalaEmblema: 0.86 }],
];

for (const [nume, dimensiune, optiuni] of iesiri) {
  writeFileSync(join(DIR_PUBLIC, nume), deseneaza(dimensiune, optiuni));
  console.log(`scris public/${nume}`);
}
