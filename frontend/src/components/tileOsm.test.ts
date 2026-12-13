import { describe, expect, it } from 'vitest';
import { OPTIUNI_TILE_OSM, URL_TILE_OSM } from './tileOsm';

describe('configurarea tile-urilor OpenStreetMap', () => {
  it('trimite Referer catre OSM indiferent de Referrer-Policy al documentului', () => {
    // OSM blocheaza (x-blocked: "No referer sent") tile-urile cerute fara Referer.
    // Documentul are o politica stricta si poate fi servit din cache-ul PWA cu antete vechi,
    // asa ca politica se fixeaza direct pe imaginile tile.
    expect(OPTIUNI_TILE_OSM.referrerPolicy).toBe('strict-origin-when-cross-origin');
  });

  it('foloseste serverele OSM permise de CSP', () => {
    expect(URL_TILE_OSM).toMatch(/^https:\/\/\{s\}\.tile\.openstreetmap\.org\//);
    expect(OPTIUNI_TILE_OSM.attribution).toContain('OpenStreetMap');
  });
});
