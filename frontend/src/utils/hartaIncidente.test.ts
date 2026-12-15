import { describe, expect, it } from 'vitest';
import {
  construiesteLinieGeojson,
  construiestePoligonGeojson,
  intensitateHeatmap,
  parseazaGeojsonPentruLeaflet,
} from './hartaIncidente';
import { ETICHETE_TIP_INCIDENT, ETICHETE_VERIFICARE, ETICHETE_ZONA_HARTA } from './format';

describe('hartaIncidente utilitare GeoJSON și straturi', () => {
  it('construiește și parsează un poligon GeoJSON cu inel închis și inversează corect [lon, lat] <-> [lat, lon]', () => {
    const geojson = construiestePoligonGeojson([
      [45.4, 27.9],
      [45.5, 28.1],
      [45.6, 27.95],
    ]);
    const parsed = JSON.parse(geojson) as { type: string; coordinates: number[][][] };
    expect(parsed.type).toBe('Polygon');
    expect(parsed.coordinates[0]).toHaveLength(4);
    expect(parsed.coordinates[0][0]).toEqual([27.9, 45.4]);
    expect(parsed.coordinates[0][3]).toEqual([27.9, 45.4]);

    const leaflet = parseazaGeojsonPentruLeaflet(geojson);
    expect(leaflet).not.toBeNull();
    expect(leaflet?.tip).toBe('Polygon');
    expect(leaflet?.puncte[0]).toEqual([45.4, 27.9]);
  });

  it('construiește și parsează o linie GeoJSON pentru drum blocat', () => {
    const geojson = construiesteLinieGeojson([
      [45.402, 27.915],
      [45.428, 27.995],
    ]);
    const leaflet = parseazaGeojsonPentruLeaflet(geojson);
    expect(leaflet).toEqual({
      tip: 'LineString',
      puncte: [
        [45.402, 27.915],
        [45.428, 27.995],
      ],
    });
  });

  it('respinge poligoanele cu mai puțin de 3 puncte și liniile cu mai puțin de 2 puncte', () => {
    expect(() => construiestePoligonGeojson([[45.4, 28.0], [45.5, 28.1]])).toThrow();
    expect(() => construiesteLinieGeojson([[45.4, 28.0]])).toThrow();
    expect(parseazaGeojsonPentruLeaflet('nu-e-json')).toBeNull();
    expect(parseazaGeojsonPentruLeaflet('{"type":"Point","coordinates":[28,45]}')).toBeNull();
  });

  it('ordonează intensitățile heatmap descrescător cu nivelul de urgență', () => {
    expect(intensitateHeatmap('CRITIC')).toBeGreaterThan(intensitateHeatmap('RIDICAT'));
    expect(intensitateHeatmap('RIDICAT')).toBeGreaterThan(intensitateHeatmap('MEDIU'));
    expect(intensitateHeatmap('MEDIU')).toBeGreaterThan(intensitateHeatmap('SCAZUT'));
  });

  it('expune etichete în limba română pentru toate tipurile de incident, zone și verificări', () => {
    expect(Object.keys(ETICHETE_TIP_INCIDENT)).toHaveLength(6);
    expect(Object.keys(ETICHETE_ZONA_HARTA)).toHaveLength(4);
    expect(Object.keys(ETICHETE_VERIFICARE)).toHaveLength(3);
  });
});
