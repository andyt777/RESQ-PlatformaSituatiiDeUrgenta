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

interface IntrareMarker {
  marker: L.CircleMarker;
  semnatura: string;
}

function construiestePopupAdapost(
  a: AdapostDto,
  stare: StareStocAdapost,
  onClick: ((id: number) => void) | null,
): HTMLElement {
  const culoare = CULORI_STOC[stare];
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
  if (onClick) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.textContent = 'Vezi stocurile';
    btn.style.cssText =
      'margin-top:6px;padding:4px 10px;border-radius:6px;background:#1e293b;color:#fff;font-size:12px;cursor:pointer;border:none;';
    btn.onclick = () => onClick(a.id);
    div.appendChild(btn);
  }
  return div;
}

function construiestePopupCerere(c: CerereCoadaDto, onClick: ((id: number) => void) | null): HTMLElement {
  const culoare = CULORI_NIVEL_HEX[c.nivelUrgenta];
  const div = document.createElement('div');
  div.innerHTML = `
    <div style="min-width:190px">
      <div style="font-weight:700;color:${culoare}">🚨 ${escapeHtml(c.codUrmarire)} — ${escapeHtml(ETICHETE_NIVEL[c.nivelUrgenta])}</div>
      <div style="font-size:12px;margin-top:2px">${escapeHtml(c.descriere.slice(0, 100))}${c.descriere.length > 100 ? '…' : ''}</div>
      <div style="font-size:11px;color:#475569;margin-top:4px">${escapeHtml(c.adresa)} • ${c.nrPersoane} pers. • Scor ${c.scor.toFixed(1)}</div>
    </div>
  `;
  if (c.status === 'NOUA' && onClick) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.textContent = 'Propune alocare';
    btn.style.cssText =
      'margin-top:6px;padding:4px 10px;border-radius:6px;background:#b91c1c;color:#fff;font-size:12px;cursor:pointer;border:none;';
    btn.onclick = () => onClick(c.id);
    div.appendChild(btn);
  }
  return div;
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
  const markeriRef = useRef<Map<string, IntrareMarker>>(new Map());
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

    const markeri = markeriRef.current;
    return () => {
      map.remove();
      mapRef.current = null;
      layerRef.current = null;
      markeri.clear();
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Dependențe pe valori, nu pe referința array-ului: un părinte care creează la fiecare
  // randare un [lat, lon] nou nu mai resetează vederea (ex. la fiecare polling).
  const [centruLat, centruLon] = centru;
  useEffect(() => {
    const map = mapRef.current;
    if (!map) return;
    map.setView([centruLat, centruLon], zoom, { animate: true });
  }, [centruLat, centruLon, zoom]);

  // Actualizare incrementală a markerilor: cei neschimbați rămân pe loc, cei modificați primesc
  // conținut nou (un popup deschis rămâne deschis), iar doar cei dispăruți se șterg.
  const punctLat = punctSelectat?.[0];
  const punctLon = punctSelectat?.[1];
  const areClickCerere = Boolean(onClickCerere);
  const areClickAdapost = Boolean(onClickAdapost);
  useEffect(() => {
    const group = layerRef.current;
    if (!group) return;
    const existente = markeriRef.current;
    const vazute = new Set<string>();

    const actualizeaza = (
      cheie: string,
      pozitie: L.LatLngExpression,
      stil: L.CircleMarkerOptions & { radius: number },
      semnatura: string,
      continut: () => HTMLElement | string,
      tip: 'popup' | 'tooltip',
    ) => {
      vazute.add(cheie);
      const intrare = existente.get(cheie);
      if (intrare) {
        if (intrare.semnatura === semnatura) return;
        intrare.marker.setLatLng(pozitie);
        intrare.marker.setStyle(stil);
        intrare.marker.setRadius(stil.radius);
        if (tip === 'popup') intrare.marker.setPopupContent(continut());
        else intrare.marker.setTooltipContent(continut());
        intrare.semnatura = semnatura;
        return;
      }
      const marker = L.circleMarker(pozitie, stil);
      if (tip === 'popup') marker.bindPopup(continut());
      else marker.bindTooltip(continut());
      marker.addTo(group);
      existente.set(cheie, { marker, semnatura });
    };

    if (punctLat !== undefined && punctLon !== undefined) {
      const text = `Locație selectată (${punctLat.toFixed(4)}, ${punctLon.toFixed(4)})`;
      actualizeaza(
        'punct',
        [punctLat, punctLon],
        { radius: 10, fillColor: '#b91c1c', color: '#ffffff', weight: 3, fillOpacity: 0.95 },
        text,
        () => text,
        'tooltip',
      );
    }

    const clickAdapost = areClickAdapost ? (id: number) => onClickAdapostRef.current?.(id) : null;
    for (const a of adaposturi ?? []) {
      const stare: StareStocAdapost = stareStocAdaposturi?.[a.id] ?? 'verde';
      actualizeaza(
        `adapost-${a.id}`,
        [a.latitudine, a.longitudine],
        { radius: 10, fillColor: CULORI_STOC[stare], color: '#0f172a', weight: 2, fillOpacity: 0.9 },
        JSON.stringify([a.latitudine, a.longitudine, a.nume, a.adresa, a.judetCod, a.ocupare, a.capacitate, a.gradOcupare, stare, areClickAdapost]),
        () => construiestePopupAdapost(a, stare, clickAdapost),
        'popup',
      );
    }

    const clickCerere = areClickCerere ? (id: number) => onClickCerereRef.current?.(id) : null;
    for (const c of cereri ?? []) {
      actualizeaza(
        `cerere-${c.id}`,
        [c.latitudine, c.longitudine],
        {
          radius: c.nivelUrgenta === 'CRITIC' ? 9 : 7,
          fillColor: CULORI_NIVEL_HEX[c.nivelUrgenta],
          color: '#ffffff',
          weight: 2,
          fillOpacity: 0.95,
        },
        JSON.stringify([c.latitudine, c.longitudine, c.codUrmarire, c.nivelUrgenta, c.descriere, c.adresa, c.nrPersoane, c.scor, c.status, areClickCerere]),
        () => construiestePopupCerere(c, clickCerere),
        'popup',
      );
    }

    for (const [cheie, intrare] of existente) {
      if (!vazute.has(cheie)) {
        group.removeLayer(intrare.marker);
        existente.delete(cheie);
      }
    }
  }, [punctLat, punctLon, adaposturi, stareStocAdaposturi, cereri, areClickCerere, areClickAdapost]);

  return (
    <div
      ref={containerRef}
      className={`w-full overflow-hidden rounded-xl border border-slate-200 ${inaltime}`}
    />
  );
}
