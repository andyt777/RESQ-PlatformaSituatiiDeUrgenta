import type { TileLayerOptions } from 'leaflet';

/** Serverele de tile-uri OpenStreetMap (permise în CSP-ul din nginx.conf: img-src https://*.tile.openstreetmap.org). */
export const URL_TILE_OSM = 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png';

/**
 * Politica de utilizare OSM cere antetul Referer: fără el, tile-urile vin cu „Access blocked”.
 * O fixăm pe imaginile tile, ca harta să nu depindă de Referrer-Policy al documentului
 * (care poate fi servit din cache-ul service worker-ului, cu antete vechi).
 * Cross-origin se trimite doar originea aplicației, fără cale sau parametri.
 */
export const OPTIUNI_TILE_OSM: TileLayerOptions = {
  attribution: '&copy; OpenStreetMap contributors',
  maxZoom: 19,
  referrerPolicy: 'strict-origin-when-cross-origin',
};
