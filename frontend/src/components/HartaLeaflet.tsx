import { useEffect, useRef } from 'react';
import L from 'leaflet';
import type { AdapostDto, CerereCoadaDto } from '../types/api';
import { CENTRU_ROMANIA, CULORI_NIVEL_HEX, ETICHETE_NIVEL } from '../utils/format';

export type StareStocAdapost = 'verde' | 'galben' | 'rosu';

export interface HartaLeafletProps {
  centru?: [number, number];
  zoom?: number;
  inaltime?: string;
  // Mod selector de coordonate (formular cerere / adăpost)
  punctSelectat?: [number, number] | null;
  onSelecteazaPunct?: (lat: number, lon: number) => void;
  // Mod operațional (dashboard coordonator)
  adaposturi?: AdapostDto[];
  stareStocAdaposturi?: Record<number, StareStocAdapost>;
  cereri?: CerereCoadaDto[];
  onClickCerere?: (cerereId: number) => void;
  onClickAdapost?: (adapostId: number) => void;
}

const CULORI_STOC: Record<StareStocAdapost, string> = {
  verde: '#16a34a',
  galben: '#eab308',
  rosu: '#dc2626',
};

function escapeHtml(text: string): string {
  return text
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export function HartaLeaflet({
  centru = CENTRU_ROMANIA,
  zoom = 7,
  inaltime = 'h-96',
  punctSelectat,
  onSelecteazaPunct,
  adaposturi,
  stareStocAdaposturi,
  cereri,
  onClickCerere,
  onClickAdapost,
}: HartaLeafletProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerRef = useRef<L.LayerGroup | null>(null);
  const onSelectRef = useRef(onSelecteazaPunct);
  onSelectRef.current = onSelecteazaPunct;

  const onClickCerereRef = useRef(onClickCerere);
  onClickCerereRef.current = onClickCerere;

  const onClickAdapostRef = useRef(onClickAdapost);
  onClickAdapostRef.current = onClickAdapost;

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;
    const map = L.map(containerRef.current).setView(centru, zoom);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);

    const group = L.layerGroup().addTo(map);
    mapRef.current = map;
    layerRef.current = group;

    map.on('click', (e: L.LeafletMouseEvent) => {
      if (onSelectRef.current) {
        onSelectRef.current(
          Math.round(e.latlng.lat * 100000) / 100000,
          Math.round(e.latlng.lng * 100000) / 100000,
        );
      }
    });

    return () => {
      map.remove();
      mapRef.current = null;
      layerRef.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    map.setView(centru, zoom, { animate: true });
  }, [centru, zoom]);

  useEffect(() => {
    const group = layerRef.current;
    if (!group) return;
    group.clearLayers();

    if (punctSelectat) {
      const marker = L.circleMarker(punctSelectat, {
        radius: 10,
        fillColor: '#b91c1c',
        color: '#ffffff',
        weight: 3,
        fillOpacity: 0.95,
      });
      marker.bindTooltip(`Locație selectată (${punctSelectat[0].toFixed(4)}, ${punctSelectat[1].toFixed(4)})`);
      marker.addTo(group);
    }

    if (adaposturi) {
      for (const a of adaposturi) {
        const stare: StareStocAdapost = stareStocAdaposturi?.[a.id] ?? 'verde';
        const culoare = CULORI_STOC[stare];
        const marker = L.circleMarker([a.latitudine, a.longitudine], {
          radius: 10,
          fillColor: culoare,
          color: '#0f172a',
          weight: 2,
          fillOpacity: 0.9,
        });
        const procent = Math.round(a.gradOcupare * 100);
        const div = document.createElement('div');
        div.innerHTML = `
          <div style="min-width:180px">
            <div style="font-weight:700;margin-bottom:2px">🏠 ${escapeHtml(a.nume)}</div>
            <div style="font-size:12px;color:#475569">${escapeHtml(a.adresa)} (${escapeHtml(a.judetCod)})</div>
            <div style="font-size:12px;margin-top:4px">Ocupare: <strong>${a.ocupare}/${a.capacitate}</strong> (${procent}%)</div>
            <div style="font-size:12px">Stare stoc: <strong style="color:${culoare}">${stare.toUpperCase()}</strong></div>
          </div>
        `;
        if (onClickAdapostRef.current) {
          const btn = document.createElement('button');
          btn.textContent = 'Vezi stocurile';
          btn.style.cssText =
            'margin-top:6px;padding:4px 10px;border-radius:6px;background:#1e293b;color:#fff;font-size:12px;cursor:pointer;border:none;';
          btn.onclick = () => onClickAdapostRef.current?.(a.id);
          div.appendChild(btn);
        }
        marker.bindPopup(div);
        marker.addTo(group);
      }
    }

    if (cereri) {
      for (const c of cereri) {
        const culoare = CULORI_NIVEL_HEX[c.nivelUrgenta];
        const marker = L.circleMarker([c.latitudine, c.longitudine], {
          radius: c.nivelUrgenta === 'CRITIC' ? 9 : 7,
          fillColor: culoare,
          color: '#ffffff',
          weight: 2,
          fillOpacity: 0.95,
        });
        const div = document.createElement('div');
        div.innerHTML = `
          <div style="min-width:190px">
            <div style="font-weight:700;color:${culoare}">🚨 ${escapeHtml(c.codUrmarire)} — ${escapeHtml(ETICHETE_NIVEL[c.nivelUrgenta])}</div>
            <div style="font-size:12px;margin-top:2px">${escapeHtml(c.descriere.slice(0, 100))}${c.descriere.length > 100 ? '…' : ''}</div>
            <div style="font-size:11px;color:#475569;margin-top:4px">${escapeHtml(c.adresa)} • ${c.nrPersoane} pers. • Scor ${c.scor.toFixed(1)}</div>
          </div>
        `;
        if (c.status === 'NOUA' && onClickCerereRef.current) {
          const btn = document.createElement('button');
          btn.textContent = 'Propune alocare';
          btn.style.cssText =
            'margin-top:6px;padding:4px 10px;border-radius:6px;background:#b91c1c;color:#fff;font-size:12px;cursor:pointer;border:none;';
          btn.onclick = () => onClickCerereRef.current?.(c.id);
          div.appendChild(btn);
        }
        marker.bindPopup(div);
        marker.addTo(group);
      }
    }
  }, [punctSelectat, adaposturi, stareStocAdaposturi, cereri]);

  return (
    <div
      ref={containerRef}
      className={`w-full overflow-hidden rounded-xl border border-slate-200 ${inaltime}`}
    />
  );
}
