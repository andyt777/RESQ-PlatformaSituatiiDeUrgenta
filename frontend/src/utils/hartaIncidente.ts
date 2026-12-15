import type { NivelUrgenta } from '../types/api';

export type GeometrieParsata =
  | { tip: 'Polygon'; puncte: [number, number][] }
  | { tip: 'LineString'; puncte: [number, number][] };

/**
 * Parsează o geometrie GeoJSON (RFC 7946: [lon, lat]) în coordonate Leaflet ([lat, lon]).
 * Returnează null pentru JSON invalid sau tipuri nesuportate.
 */
export function parseazaGeojsonPentruLeaflet(geojson: string | null | undefined): GeometrieParsata | null {
  if (!geojson) return null;
  try {
    const obj = JSON.parse(geojson) as { type?: string; coordinates?: unknown };
    if (obj.type === 'Polygon' && Array.isArray(obj.coordinates) && Array.isArray(obj.coordinates[0])) {
      const inel = obj.coordinates[0] as unknown[];
      const puncte = extragePuncte(inel);
      return puncte.length >= 3 ? { tip: 'Polygon', puncte } : null;
    }
    if (obj.type === 'LineString' && Array.isArray(obj.coordinates)) {
      const puncte = extragePuncte(obj.coordinates);
      return puncte.length >= 2 ? { tip: 'LineString', puncte } : null;
    }
    return null;
  } catch {
    return null;
  }
}

/** Construiește un GeoJSON Polygon valid (cu inel închis) dintr-o listă de puncte Leaflet [lat, lon]. */
export function construiestePoligonGeojson(puncte: [number, number][]): string {
  if (puncte.length < 3) {
    throw new Error('Un poligon necesită cel puțin 3 puncte.');
  }
  const coords = puncte.map(([lat, lon]) => [rotunjeste(lon), rotunjeste(lat)]);
  const primul = coords[0];
  const ultimul = coords[coords.length - 1];
  if (primul[0] !== ultimul[0] || primul[1] !== ultimul[1]) {
    coords.push([primul[0], primul[1]]);
  }
  return JSON.stringify({ type: 'Polygon', coordinates: [coords] });
}

/** Construiește un GeoJSON LineString valid dintr-o listă de puncte Leaflet [lat, lon]. */
export function construiesteLinieGeojson(puncte: [number, number][]): string {
  if (puncte.length < 2) {
    throw new Error('Un drum blocat necesită cel puțin 2 puncte.');
  }
  const coords = puncte.map(([lat, lon]) => [rotunjeste(lon), rotunjeste(lat)]);
  return JSON.stringify({ type: 'LineString', coordinates: coords });
}

/** Intensitatea relativă (0.25–1.0) folosită în stratul heatmap pe baza nivelului de urgență. */
export function intensitateHeatmap(nivel: NivelUrgenta): number {
  switch (nivel) {
    case 'CRITIC':
      return 1.0;
    case 'RIDICAT':
      return 0.75;
    case 'MEDIU':
      return 0.5;
    case 'SCAZUT':
      return 0.3;
  }
}

function extragePuncte(raw: unknown[]): [number, number][] {
  const puncte: [number, number][] = [];
  for (const item of raw) {
    if (Array.isArray(item) && item.length >= 2 && typeof item[0] === 'number' && typeof item[1] === 'number') {
      puncte.push([item[1], item[0]]);
    }
  }
  return puncte;
}

function rotunjeste(v: number): number {
  return Math.round(v * 100000) / 100000;
}
