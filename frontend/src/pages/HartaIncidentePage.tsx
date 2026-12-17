import { useCallback, useEffect, useMemo, useRef, useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import L from 'leaflet';
import { MarkerClusterGroup } from 'leaflet.markercluster';
import { HeatLayer } from 'leaflet.heat';
import {
  actualizeazaVerificareCerere,
  adaugaZonaIncident,
  ataseazaCerereLaIncident,
  creeazaIncident,
  detaseazaCerereDeLaIncident,
  getConfigurariIncidente,
  getFacilitati,
  getHartaCereri,
  getIncidente,
  getJudete,
  getResurse,
  getZoneIncident,
  getZoneTacute,
  inchideIncident,
  stergeZonaIncident,
} from '../api/endpoints';
import { extrageMesajEroare } from '../api/client';
import { BadgeStatusCerere, BadgeUrgenta } from '../components/Badge';
import { Grivei } from '../components/Grivei';
import { NotitePanel } from '../components/NotitePanel';
import { useSseEvenimente } from '../hooks/useSseEvenimente';
import type {
  CerereCoadaDto,
  ConfigurareIncidentDto,
  FacilitateDto,
  IncidentDto,
  JudetDto,
  NivelUrgenta,
  ResursaDto,
  StareVerificare,
  StatusCerere,
  TipIncident,
  TipZonaHarta,
  ZonaHartaDto,
  ZonaTacutaDto,
} from '../types/api';
import {
  CENTRU_ROMANIA,
  CLASE_VERIFICARE,
  COORDONATE_JUDETE,
  CULORI_NIVEL_HEX,
  ETICHETE_STATUS_CERERE,
  ETICHETE_TIP_INCIDENT,
  ETICHETE_VERIFICARE,
  ETICHETE_ZONA_HARTA,
  STIL_ZONA_HARTA,
  formateazaData,
  formateazaMinute,
} from '../utils/format';
import {
  construiesteLinieGeojson,
  construiestePoligonGeojson,
  intensitateHeatmap,
  parseazaGeojsonPentruLeaflet,
} from '../utils/hartaIncidente';

type ModDesenare = 'NICIUNUL' | 'INCIDENT' | 'ZONA';

const TIPURI_INCIDENT: TipIncident[] = [
  'INUNDATIE',
  'CUTREMUR',
  'INCENDIU',
  'EPIDEMIE',
  'ACCIDENT_CHIMIC',
  'REFUGIATI',
];
const TIPURI_ZONA: TipZonaHarta[] = ['INUNDATA', 'EVACUARE', 'EXCLUDERE', 'DRUM_BLOCAT'];

export function HartaIncidentePage() {
  const [judete, setJudete] = useState<JudetDto[]>([]);
  const [resurse, setResurse] = useState<ResursaDto[]>([]);
  const [configurari, setConfigurari] = useState<ConfigurareIncidentDto[]>([]);
  const [incidente, setIncidente] = useState<IncidentDto[]>([]);

  // Filtre hartă
  const [incidentId, setIncidentId] = useState<number | ''>('');
  const [judet, setJudet] = useState('');
  const [status, setStatus] = useState<StatusCerere | ''>('');
  const [nivel, setNivel] = useState<NivelUrgenta | ''>('');
  const [stareVerificare, setStareVerificare] = useState<StareVerificare | ''>('');
  const [resursaId, setResursaId] = useState<number | ''>('');
  const [de, setDe] = useState('');
  const [pana, setPana] = useState('');

  // Straturi vizuale
  const [folosesteCluster, setFolosesteCluster] = useState(true);
  const [arataHeatmap, setArataHeatmap] = useState(false);
  const [arataZone, setArataZone] = useState(true);
  const [arataZoneTacute, setArataZoneTacute] = useState(true);

  // Date curente pe hartă
  const [cereri, setCereri] = useState<CerereCoadaDto[]>([]);
  const [facilitati, setFacilitati] = useState<FacilitateDto[]>([]);
  const [zone, setZone] = useState<ZonaHartaDto[]>([]);
  const [zoneTacute, setZoneTacute] = useState<ZonaTacutaDto[]>([]);
  const [oreZoneTacute, setOreZoneTacute] = useState<string>('');
  const [cerereSelectata, setCerereSelectata] = useState<CerereCoadaDto | null>(null);

  const [incarca, setIncarca] = useState(true);
  const [eroare, setEroare] = useState<string | null>(null);
  const [mesaj, setMesaj] = useState<string | null>(null);

  // Mod desenare interactivă (incident sau zonă)
  const [modDesenare, setModDesenare] = useState<ModDesenare>('NICIUNUL');
  const [puncteDesen, setPuncteDesen] = useState<[number, number][]>([]);
  const [incTip, setIncTip] = useState<TipIncident>('INUNDATIE');
  const [incNume, setIncNume] = useState('');
  const [incDescriere, setIncDescriere] = useState('');
  const [incJudet, setIncJudet] = useState('GL');
  const [zonaTip, setZonaTip] = useState<TipZonaHarta>('INUNDATA');
  const [zonaNume, setZonaNume] = useState('');
  const [zonaDescriere, setZonaDescriere] = useState('');
  const [salveazaDesen, setSalveazaDesen] = useState(false);

  // Referințe Leaflet
  const containerHartaRef = useRef<HTMLDivElement | null>(null);
  const hartaRef = useRef<L.Map | null>(null);
  const stratCereriRef = useRef<L.LayerGroup | null>(null);
  const stratHeatRef = useRef<L.Layer | null>(null);
  const stratZoneRef = useRef<L.LayerGroup | null>(null);
  const stratTacuteRef = useRef<L.LayerGroup | null>(null);
  const stratDesenRef = useRef<L.LayerGroup | null>(null);
  const modDesenareRef = useRef<ModDesenare>('NICIUNUL');

  useEffect(() => {
    modDesenareRef.current = modDesenare;
  }, [modDesenare]);

  const incidentSelectat = useMemo(
    () => (incidentId === '' ? null : incidente.find((i) => i.id === incidentId) ?? null),
    [incidente, incidentId],
  );

  const incarcaIncidente = useCallback(async () => {
    const lista = await getIncidente();
    setIncidente(lista);
    setIncidentId((prev) => {
      if (prev !== '') return prev;
      const activ = lista.find((i) => i.stare === 'ACTIV');
      return activ ? activ.id : '';
    });
  }, []);

  useEffect(() => {
    void Promise.all([getJudete(), getResurse(), getConfigurariIncidente(), getFacilitati().catch(() => []), incarcaIncidente()])
      .then(([j, r, cfg, fac]) => {
        setJudete(j);
        setResurse(r);
        setConfigurari(cfg);
        setFacilitati(fac);
      })
      .catch((err) => setEroare(extrageMesajEroare(err)));
  }, [incarcaIncidente]);

  const incarcaCereriHarta = useCallback(async () => {
    setIncarca(true);
    try {
      const lista = await getHartaCereri({
        judet: judet || undefined,
        status,
        nivel,
        stareVerificare,
        resursaId,
        incidentId,
        de: de || undefined,
        pana: pana || undefined,
      });
      setCereri(lista);
      setCerereSelectata((prev) => (prev ? lista.find((c) => c.id === prev.id) ?? null : null));
      setEroare(null);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setIncarca(false);
    }
  }, [judet, status, nivel, stareVerificare, resursaId, incidentId, de, pana]);

  useEffect(() => {
    void incarcaCereriHarta();
  }, [incarcaCereriHarta]);

  const incarcaDetaliiIncident = useCallback(async () => {
    if (incidentId === '') {
      setZone([]);
      setZoneTacute([]);
      return;
    }
    try {
      const oreNum = oreZoneTacute ? Number(oreZoneTacute) : undefined;
      const [z, tacute] = await Promise.all([
        getZoneIncident(incidentId),
        getZoneTacute(incidentId, oreNum && oreNum > 0 ? oreNum : undefined),
      ]);
      setZone(z);
      setZoneTacute(tacute);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  }, [incidentId, oreZoneTacute]);

  useEffect(() => {
    void incarcaDetaliiIncident();
  }, [incarcaDetaliiIncident]);

  const { conectat: sseConectat } = useSseEvenimente(
    useCallback(() => {
      void incarcaCereriHarta();
      void incarcaIncidente();
    }, [incarcaCereriHarta, incarcaIncidente]),
    { tipuri: ['CERERE_NOUA', 'CERERE_ACTUALIZATA', 'ALOCARE_CONFIRMATA', 'MISIUNE_ACTUALIZATA'] },
  );

  // Inițializare hartă Leaflet
  useEffect(() => {
    if (!containerHartaRef.current || hartaRef.current) return;
    const map = L.map(containerHartaRef.current, {
      center: COORDONATE_JUDETE.GL ?? CENTRU_ROMANIA,
      zoom: 10,
      preferCanvas: true,
    });
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap',
      maxZoom: 19,
    }).addTo(map);

    map.on('click', (e: L.LeafletMouseEvent) => {
      if (modDesenareRef.current !== 'NICIUNUL') {
        setPuncteDesen((prev) => [...prev, [e.latlng.lat, e.latlng.lng]]);
      }
    });

    stratZoneRef.current = L.layerGroup().addTo(map);
    stratTacuteRef.current = L.layerGroup().addTo(map);
    stratDesenRef.current = L.layerGroup().addTo(map);
    hartaRef.current = map;

    return () => {
      map.remove();
      hartaRef.current = null;
      stratCereriRef.current = null;
      stratHeatRef.current = null;
      stratZoneRef.current = null;
      stratTacuteRef.current = null;
      stratDesenRef.current = null;
    };
  }, []);

  // Redesenare strat cereri (MarkerCluster sau LayerGroup) + Heatmap
  useEffect(() => {
    const map = hartaRef.current;
    if (!map) return;

    if (stratCereriRef.current) {
      map.removeLayer(stratCereriRef.current);
      stratCereriRef.current = null;
    }
    if (stratHeatRef.current) {
      map.removeLayer(stratHeatRef.current);
      stratHeatRef.current = null;
    }

    const grup: L.LayerGroup = folosesteCluster
      ? (new MarkerClusterGroup({ chunkedLoading: true, maxClusterRadius: 48 }) as unknown as L.LayerGroup)
      : L.layerGroup();

    for (const c of cereri) {
      const culoare = c.status === 'REZOLVATA' ? '#10b981' : CULORI_NIVEL_HEX[c.nivelUrgenta];
      const icon = L.divIcon({
        className: 'resq-pin-harta',
        html: `<div style="width:18px;height:18px;border-radius:9999px;background:${culoare};border:2.5px solid #ffffff;box-shadow:0 1px 4px rgba(15,23,42,.45);"></div>`,
        iconSize: [18, 18],
        iconAnchor: [9, 9],
      });
      const marker = L.marker([c.latitudine, c.longitudine], { icon });
      marker.bindTooltip(
        `<strong>${c.codUrmarire}</strong> · ${ETICHETE_STATUS_CERERE[c.status]} · Scor ${c.scor.toFixed(0)}`,
        { direction: 'top', offset: [0, -8] },
      );
      marker.on('click', () => setCerereSelectata(c));
      grup.addLayer(marker);
    }

    grup.addTo(map);
    stratCereriRef.current = grup;

    if (arataHeatmap && cereri.length > 0) {
      const puncteHeat: [number, number, number][] = cereri.map((c) => [
        c.latitudine,
        c.longitudine,
        intensitateHeatmap(c.nivelUrgenta),
      ]);
      const heat = new HeatLayer(puncteHeat, { radius: 28, blur: 20, maxZoom: 15 }) as unknown as L.Layer;
      heat.addTo(map);
      stratHeatRef.current = heat;
    }
  }, [cereri, folosesteCluster, arataHeatmap]);

  // Redesenare poligoane incidente + zone hartă
  useEffect(() => {
    const map = hartaRef.current;
    const strat = stratZoneRef.current;
    if (!map || !strat) return;
    strat.clearLayers();
    if (!arataZone) return;

    const incidenteDeAfisat = incidentSelectat ? [incidentSelectat] : incidente.filter((i) => i.stare === 'ACTIV');
    for (const inc of incidenteDeAfisat) {
      const geom = parseazaGeojsonPentruLeaflet(inc.poligonGeojson);
      if (geom && geom.tip === 'Polygon') {
        const poly = L.polygon(geom.puncte, {
          color: inc.stare === 'ACTIV' ? '#ea580c' : '#64748b',
          weight: 2.5,
          dashArray: inc.stare === 'ACTIV' ? '6 4' : '2 6',
          fillColor: '#fb923c',
          fillOpacity: 0.08,
        });
        poly.bindTooltip(`Incident: ${inc.nume} (${ETICHETE_TIP_INCIDENT[inc.tip]})`);
        poly.addTo(strat);
      }
    }

    for (const z of zone) {
      const geom = parseazaGeojsonPentruLeaflet(z.geometrieGeojson);
      const stil = STIL_ZONA_HARTA[z.tip];
      if (!geom) continue;
      if (geom.tip === 'Polygon') {
        const poly = L.polygon(geom.puncte, {
          color: stil.color,
          fillColor: stil.fillColor,
          fillOpacity: 0.25,
          weight: 2,
          dashArray: stil.dashArray,
        });
        poly.bindTooltip(`${ETICHETE_ZONA_HARTA[z.tip]}: ${z.nume}`);
        poly.addTo(strat);
      } else {
        const line = L.polyline(geom.puncte, {
          color: stil.color,
          weight: 5,
          dashArray: stil.dashArray,
        });
        line.bindTooltip(`${ETICHETE_ZONA_HARTA[z.tip]}: ${z.nume}`);
        line.addTo(strat);
      }
    }
  }, [incidente, incidentSelectat, zone, arataZone]);

  // Redesenare markere Zone tăcute
  useEffect(() => {
    const strat = stratTacuteRef.current;
    if (!strat) return;
    strat.clearLayers();
    if (!arataZoneTacute) return;

    for (const zt of zoneTacute) {
      const icon = L.divIcon({
        className: 'resq-zona-tacuta',
        html: `<div style="padding:2px 7px;border-radius:9999px;background:#0f172a;color:#fed7aa;border:2px solid #ea580c;font-size:11px;font-weight:700;white-space:nowrap;box-shadow:0 2px 6px rgba(0,0,0,.35);">? ${zt.localitate}</div>`,
        iconSize: [110, 24],
        iconAnchor: [55, 12],
      });
      const m = L.marker([zt.latitudine, zt.longitudine], { icon });
      m.bindTooltip(zt.mesajGrivei, { direction: 'top' });
      m.addTo(strat);
    }

    for (const f of facilitati) {
      const bg = f.tip === 'SPITAL' ? '#dc2626' : f.tip === 'CENTRU_TERMIC' ? '#d97706' : f.tip === 'PUNCT_INCARCARE' ? '#0284c7' : '#4f46e5';
      const litera = f.tip === 'SPITAL' ? 'H' : f.tip === 'CENTRU_TERMIC' ? 'T' : f.tip === 'PUNCT_INCARCARE' ? '⚡' : 'D';
      const icon = L.divIcon({
        className: 'resq-facilitate-harta',
        html: `<div style="width:24px;height:24px;border-radius:6px;background:${bg};color:#fff;border:2px solid #fff;display:flex;align-items:center;justify-content:center;font-size:11px;font-weight:800;box-shadow:0 2px 6px rgba(0,0,0,.35);">${litera}</div>`,
        iconSize: [24, 24],
        iconAnchor: [12, 12],
      });
      const m = L.marker([f.latitudine, f.longitudine], { icon });
      m.bindTooltip(`<strong>${f.nume}</strong> · ${f.descriereHarta}`, { direction: 'top' });
      m.addTo(strat);
    }
  }, [zoneTacute, arataZoneTacute, facilitati]);

  // Previzualizare desenare interactivă
  useEffect(() => {
    const strat = stratDesenRef.current;
    if (!strat) return;
    strat.clearLayers();
    if (modDesenare === 'NICIUNUL' || puncteDesen.length === 0) return;

    for (const [lat, lon] of puncteDesen) {
      L.circleMarker([lat, lon], {
        radius: 6,
        color: '#0f172a',
        fillColor: '#f97316',
        fillOpacity: 1,
        weight: 2,
      }).addTo(strat);
    }
    const esteLinie = modDesenare === 'ZONA' && zonaTip === 'DRUM_BLOCAT';
    if (puncteDesen.length >= 2) {
      if (esteLinie || puncteDesen.length === 2) {
        L.polyline(puncteDesen, { color: '#ea580c', weight: 3, dashArray: '6 4' }).addTo(strat);
      } else {
        L.polygon(puncteDesen, { color: '#ea580c', fillColor: '#fdba74', fillOpacity: 0.25, weight: 2.5 }).addTo(strat);
      }
    }
  }, [modDesenare, puncteDesen, zonaTip]);

  // Centrează harta pe incidentul selectat când se schimbă
  useEffect(() => {
    const map = hartaRef.current;
    if (!map || !incidentSelectat) return;
    const geom = parseazaGeojsonPentruLeaflet(incidentSelectat.poligonGeojson);
    if (geom && geom.puncte.length >= 2) {
      map.fitBounds(L.latLngBounds(geom.puncte), { padding: [32, 32], maxZoom: 12 });
    }
  }, [incidentSelectat]);

  const handleVerificare = async (cerere: CerereCoadaDto, stareNoua: StareVerificare) => {
    setEroare(null);
    setMesaj(null);
    try {
      const actualizata = await actualizeazaVerificareCerere(cerere.id, stareNoua);
      setCerereSelectata(actualizata);
      setCereri((prev) => prev.map((c) => (c.id === actualizata.id ? actualizata : c)));
      setMesaj(`Cererea ${actualizata.codUrmarire} a fost marcată: ${ETICHETE_VERIFICARE[stareNoua]}.`);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleAtaseazaSauDetaseaza = async (cerere: CerereCoadaDto) => {
    if (!incidentSelectat) return;
    setEroare(null);
    setMesaj(null);
    try {
      if (cerere.incidentId === incidentSelectat.id) {
        await detaseazaCerereDeLaIncident(incidentSelectat.id, cerere.id);
        setMesaj(`Cererea ${cerere.codUrmarire} a fost detașată din incident.`);
      } else {
        await ataseazaCerereLaIncident(incidentSelectat.id, cerere.id);
        setMesaj(`Cererea ${cerere.codUrmarire} a fost atașată la „${incidentSelectat.nume}”.`);
      }
      await Promise.all([incarcaCereriHarta(), incarcaIncidente()]);
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleSalveazaDesen = async (e: FormEvent) => {
    e.preventDefault();
    setEroare(null);
    setMesaj(null);
    const minimPuncte = modDesenare === 'ZONA' && zonaTip === 'DRUM_BLOCAT' ? 2 : 3;
    if (puncteDesen.length < minimPuncte) {
      setEroare(`Selectează cel puțin ${minimPuncte} puncte direct pe hartă înainte de salvare.`);
      return;
    }
    setSalveazaDesen(true);
    try {
      if (modDesenare === 'INCIDENT') {
        const creat = await creeazaIncident({
          tip: incTip,
          nume: incNume.trim(),
          descriere: incDescriere.trim() || undefined,
          judetCod: incJudet,
          poligonGeojson: construiestePoligonGeojson(puncteDesen),
        });
        setMesaj(`Incidentul „${creat.nume}” a fost declarat (${creat.numarCereri} cereri atașate automat).`);
        setIncNume('');
        setIncDescriere('');
        setModDesenare('NICIUNUL');
        setPuncteDesen([]);
        await incarcaIncidente();
        setIncidentId(creat.id);
        await incarcaCereriHarta();
      } else if (modDesenare === 'ZONA' && incidentSelectat) {
        const geojson =
          zonaTip === 'DRUM_BLOCAT'
            ? construiesteLinieGeojson(puncteDesen)
            : construiestePoligonGeojson(puncteDesen);
        const creata = await adaugaZonaIncident(incidentSelectat.id, {
          tip: zonaTip,
          nume: zonaNume.trim(),
          descriere: zonaDescriere.trim() || undefined,
          geometrieGeojson: geojson,
        });
        setMesaj(`Zona „${creata.nume}” (${ETICHETE_ZONA_HARTA[creata.tip]}) a fost adăugată pe hartă.`);
        setZonaNume('');
        setZonaDescriere('');
        setModDesenare('NICIUNUL');
        setPuncteDesen([]);
        await incarcaDetaliiIncident();
      }
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    } finally {
      setSalveazaDesen(false);
    }
  };

  const handleInchideIncident = async () => {
    if (!incidentSelectat || incidentSelectat.stare === 'INCHIS') return;
    setEroare(null);
    setMesaj(null);
    try {
      const inchis = await inchideIncident(incidentSelectat.id);
      setMesaj(`Incidentul „${inchis.nume}” a fost închis.`);
      await incarcaIncidente();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const handleStergeZona = async (zonaId: number) => {
    setEroare(null);
    try {
      await stergeZonaIncident(zonaId);
      await incarcaDetaliiIncident();
    } catch (err) {
      setEroare(extrageMesajEroare(err));
    }
  };

  const centreazaPe = (lat: number, lon: number) => {
    hartaRef.current?.setView([lat, lon], 13, { animate: true });
  };

  const cfgIncidentCurent = useMemo(
    () => (incidentSelectat ? configurari.find((c) => c.tip === incidentSelectat.tip) ?? null : null),
    [configurari, incidentSelectat],
  );

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <div className="flex flex-wrap items-center gap-2">
            <h1 className="text-2xl font-bold text-slate-900">Harta incidentelor</h1>
            <span
              className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-0.5 text-xs font-semibold ${
                sseConectat ? 'bg-emerald-100 text-emerald-800' : 'bg-slate-200 text-slate-700'
              }`}
              title={
                sseConectat
                  ? 'Cererile noi apar automat pe hartă prin SSE'
                  : 'Apasă Reîncarcă dacă stream-ul live este deconectat'
              }
            >
              <span className={`h-2 w-2 rounded-full ${sseConectat ? 'bg-emerald-600' : 'bg-slate-500'}`} />
              {sseConectat ? 'Live (SSE)' : 'Manual'}
            </span>
          </div>
          <p className="text-xs text-slate-600">
            Vizualizare completă (inclusiv cereri rezolvate), clustering, heatmap, zone desenate și detecție „Zone
            tăcute”.
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <button
            type="button"
            onClick={() => {
              setModDesenare((m) => (m === 'INCIDENT' ? 'NICIUNUL' : 'INCIDENT'));
              setPuncteDesen([]);
            }}
            className={`rounded-xl px-3.5 py-2 text-xs font-semibold transition ${
              modDesenare === 'INCIDENT'
                ? 'bg-slate-900 text-white'
                : 'bg-orange-700 text-white hover:bg-orange-800'
            }`}
          >
            {modDesenare === 'INCIDENT' ? 'Anulează desenarea incidentului' : '+ Declară incident pe hartă'}
          </button>

          {incidentSelectat && incidentSelectat.stare === 'ACTIV' && (
            <>
              <button
                type="button"
                onClick={() => {
                  setModDesenare((m) => (m === 'ZONA' ? 'NICIUNUL' : 'ZONA'));
                  setPuncteDesen([]);
                }}
                className={`rounded-xl border px-3.5 py-2 text-xs font-semibold transition ${
                  modDesenare === 'ZONA'
                    ? 'border-slate-900 bg-slate-900 text-white'
                    : 'border-slate-300 bg-white text-slate-800 hover:bg-slate-50'
                }`}
              >
                {modDesenare === 'ZONA' ? 'Anulează desenarea zonei' : '+ Desenează zonă / drum blocat'}
              </button>
              <button
                type="button"
                onClick={() => void handleInchideIncident()}
                className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-semibold text-slate-700 hover:bg-slate-100"
              >
                Închide incidentul
              </button>
            </>
          )}
        </div>
      </div>

      {/* Bară de filtre */}
      <div className="grid gap-2.5 rounded-2xl border border-slate-200 bg-white p-3.5 shadow-sm sm:grid-cols-2 lg:grid-cols-4">
        <select
          aria-label="Filtru incident"
          value={incidentId}
          onChange={(e) => setIncidentId(e.target.value ? Number(e.target.value) : '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs font-medium"
        >
          <option value="">Toate incidentele (toate cererile)</option>
          {incidente.map((i) => (
            <option key={i.id} value={i.id}>
              [{i.stare}] {i.nume} ({i.judetCod} · {i.numarCereri})
            </option>
          ))}
        </select>

        <select
          aria-label="Filtru județ hartă"
          value={judet}
          onChange={(e) => setJudet(e.target.value)}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
        >
          <option value="">Toate județele mele</option>
          {judete.map((j) => (
            <option key={j.id} value={j.cod}>
              {j.nume} ({j.cod})
            </option>
          ))}
        </select>

        <select
          aria-label="Filtru status hartă"
          value={status}
          onChange={(e) => setStatus(e.target.value as StatusCerere | '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
        >
          <option value="">Toate statusurile (inclusiv Rezolvate)</option>
          <option value="NOUA">Nouă</option>
          <option value="ALOCATA">Alocată</option>
          <option value="IN_LIVRARE">În livrare</option>
          <option value="REZOLVATA">Rezolvată</option>
          <option value="DUPLICAT">Duplicat</option>
        </select>

        <select
          aria-label="Filtru urgență hartă"
          value={nivel}
          onChange={(e) => setNivel(e.target.value as NivelUrgenta | '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
        >
          <option value="">Toate nivelurile</option>
          <option value="CRITIC">Critic</option>
          <option value="RIDICAT">Ridicat</option>
          <option value="MEDIU">Mediu</option>
          <option value="SCAZUT">Scăzut</option>
        </select>

        <select
          aria-label="Filtru verificare hartă"
          value={stareVerificare}
          onChange={(e) => setStareVerificare(e.target.value as StareVerificare | '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
        >
          <option value="">Toate stările de verificare</option>
          <option value="NEVERIFICATA">Neverificată</option>
          <option value="CONFIRMATA_TEREN">Confirmată din teren</option>
          <option value="CONFIRMATA_OFICIAL">Confirmată oficial</option>
        </select>

        <select
          aria-label="Filtru resursă hartă"
          value={resursaId}
          onChange={(e) => setResursaId(e.target.value ? Number(e.target.value) : '')}
          className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
        >
          <option value="">Toate resursele</option>
          {resurse.map((r) => (
            <option key={r.id} value={r.id}>
              {r.nume}
            </option>
          ))}
        </select>

        <input
          type="date"
          aria-label="De la data"
          value={de}
          onChange={(e) => setDe(e.target.value)}
          className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
        />
        <input
          type="date"
          aria-label="Până la data"
          value={pana}
          onChange={(e) => setPana(e.target.value)}
          className="rounded-xl border border-slate-300 px-3 py-2 text-xs"
        />
      </div>

      {/* Comutatoare straturi + rezumat */}
      <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl border border-slate-200 bg-white px-3.5 py-2 text-xs">
        <div className="flex flex-wrap items-center gap-4">
          <label className="flex cursor-pointer items-center gap-1.5 font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={folosesteCluster}
              onChange={(e) => setFolosesteCluster(e.target.checked)}
              className="accent-orange-700"
            />
            Clustering ({cereri.length} cereri)
          </label>
          <label className="flex cursor-pointer items-center gap-1.5 font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={arataHeatmap}
              onChange={(e) => setArataHeatmap(e.target.checked)}
              className="accent-orange-700"
            />
            Heatmap densitate
          </label>
          <label className="flex cursor-pointer items-center gap-1.5 font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={arataZone}
              onChange={(e) => setArataZone(e.target.checked)}
              className="accent-orange-700"
            />
            Perimetre & zone ({zone.length})
          </label>
          <label className="flex cursor-pointer items-center gap-1.5 font-semibold text-slate-700">
            <input
              type="checkbox"
              checked={arataZoneTacute}
              onChange={(e) => setArataZoneTacute(e.target.checked)}
              className="accent-orange-700"
            />
            Zone tăcute ({zoneTacute.length})
          </label>
        </div>

        <button
          type="button"
          onClick={() => {
            void incarcaCereriHarta();
            void incarcaDetaliiIncident();
          }}
          className="rounded-lg border border-slate-200 px-2.5 py-1 font-semibold text-slate-700 hover:bg-slate-50"
        >
          {incarca ? 'Se actualizează...' : 'Reîncarcă'}
        </button>
      </div>

      {mesaj && (
        <div className="rounded-xl border border-emerald-200 bg-emerald-50 px-4 py-2.5 text-sm text-emerald-900">
          {mesaj}
        </div>
      )}
      {eroare && (
        <Grivei ipostaza="calm" ton="calm" compact dimensiune="mic" titlu="Atenție pe hartă" mesaj={eroare} />
      )}

      {/* Panou desenare interactivă (incident sau zonă) */}
      {modDesenare !== 'NICIUNUL' && (
        <form
          onSubmit={handleSalveazaDesen}
          className="rounded-2xl border-2 border-orange-300 bg-orange-50/70 p-4 shadow-sm"
        >
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="text-sm font-bold text-orange-950">
              {modDesenare === 'INCIDENT'
                ? 'Mod desenare incident: fă click pe hartă pentru cel puțin 3 puncte ale perimetrului'
                : `Mod desenare zonă în „${incidentSelectat?.nume ?? ''}”: click pe hartă pentru puncte`}
            </div>
            <div className="flex items-center gap-2 text-xs">
              <span className="rounded-full bg-white px-2.5 py-0.5 font-bold text-slate-800">
                {puncteDesen.length} puncte plasate
              </span>
              {puncteDesen.length > 0 && (
                <button
                  type="button"
                  onClick={() => setPuncteDesen((p) => p.slice(0, -1))}
                  className="rounded-lg border border-orange-300 bg-white px-2 py-1 font-semibold text-orange-900"
                >
                  Anulează ultimul punct
                </button>
              )}
              <button
                type="button"
                onClick={() => setPuncteDesen([])}
                className="rounded-lg border border-orange-300 bg-white px-2 py-1 font-semibold text-orange-900"
              >
                Golește
              </button>
            </div>
          </div>

          <div className="mt-3 grid gap-3 sm:grid-cols-4">
            {modDesenare === 'INCIDENT' ? (
              <>
                <select
                  value={incTip}
                  onChange={(e) => setIncTip(e.target.value as TipIncident)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                >
                  {TIPURI_INCIDENT.map((t) => (
                    <option key={t} value={t}>
                      {ETICHETE_TIP_INCIDENT[t]}
                    </option>
                  ))}
                </select>
                <select
                  value={incJudet}
                  onChange={(e) => setIncJudet(e.target.value)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                >
                  {judete.map((j) => (
                    <option key={j.id} value={j.cod}>
                      {j.nume} ({j.cod})
                    </option>
                  ))}
                </select>
                <input
                  required
                  value={incNume}
                  onChange={(e) => setIncNume(e.target.value)}
                  placeholder="Numele incidentului (ex. Inundații Galați)"
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                />
                <input
                  value={incDescriere}
                  onChange={(e) => setIncDescriere(e.target.value)}
                  placeholder="Descriere scurtă (opțional)"
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                />
              </>
            ) : (
              <>
                <select
                  value={zonaTip}
                  onChange={(e) => setZonaTip(e.target.value as TipZonaHarta)}
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                >
                  {TIPURI_ZONA.map((t) => (
                    <option key={t} value={t}>
                      {ETICHETE_ZONA_HARTA[t]}
                    </option>
                  ))}
                </select>
                <input
                  required
                  value={zonaNume}
                  onChange={(e) => setZonaNume(e.target.value)}
                  placeholder="Numele zonei (ex. DN25 blocat)"
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs sm:col-span-2"
                />
                <input
                  value={zonaDescriere}
                  onChange={(e) => setZonaDescriere(e.target.value)}
                  placeholder="Detalii (opțional)"
                  className="rounded-xl border border-slate-300 bg-white px-3 py-2 text-xs"
                />
              </>
            )}
          </div>

          <div className="mt-3 flex justify-end gap-2">
            <button
              type="button"
              onClick={() => {
                setModDesenare('NICIUNUL');
                setPuncteDesen([]);
              }}
              className="rounded-xl border border-slate-300 bg-white px-3.5 py-2 text-xs font-semibold text-slate-700"
            >
              Renunță
            </button>
            <button
              type="submit"
              disabled={salveazaDesen}
              className="rounded-xl bg-orange-700 px-4 py-2 text-xs font-semibold text-white hover:bg-orange-800 disabled:opacity-50"
            >
              {salveazaDesen ? 'Se salvează...' : modDesenare === 'INCIDENT' ? 'Declară incidentul' : 'Salvează zona'}
            </button>
          </div>
        </form>
      )}

      {/* Hartă + panou lateral */}
      <div className="grid gap-4 lg:grid-cols-12">
        <div className="overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-sm lg:col-span-8">
          <div
            ref={containerHartaRef}
            className="h-[62vh] min-h-[460px] w-full"
            aria-label="Harta interactivă a incidentelor și cererilor"
          />
        </div>

        <aside className="space-y-4 lg:col-span-4">
          {/* Detalii cerere selectată */}
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <h2 className="text-sm font-bold text-slate-900">Detalii cerere selectată</h2>
            {!cerereSelectata ? (
              <p className="mt-2 text-xs text-slate-500">
                Fă click pe orice marker de pe hartă pentru a inspecta cererea, starea de verificare și acțiunile rapide.
              </p>
            ) : (
              <div className="mt-3 space-y-2.5 text-xs">
                <div className="flex flex-wrap items-center gap-1.5">
                  <span className="font-mono text-sm font-extrabold text-slate-900">
                    {cerereSelectata.codUrmarire}
                  </span>
                  <BadgeUrgenta nivel={cerereSelectata.nivelUrgenta} />
                  <BadgeStatusCerere status={cerereSelectata.status} />
                  {cerereSelectata.stareVerificare && (
                    <span
                      className={`rounded-full border px-2 py-0.5 text-[11px] font-semibold ${
                        CLASE_VERIFICARE[cerereSelectata.stareVerificare]
                      }`}
                    >
                      {ETICHETE_VERIFICARE[cerereSelectata.stareVerificare]}
                    </span>
                  )}
                </div>

                <p className="text-sm text-slate-800">{cerereSelectata.descriere}</p>
                <div className="text-slate-600">
                  <div>
                    <strong>Adresă:</strong> {cerereSelectata.adresa} ({cerereSelectata.judetCod})
                  </div>
                  <div>
                    <strong>Scor:</strong> {cerereSelectata.scor.toFixed(1)} · <strong>Persoane:</strong>{' '}
                    {cerereSelectata.nrPersoane} · <strong>Așteptare:</strong>{' '}
                    {formateazaMinute(cerereSelectata.minuteAsteptare)}
                  </div>
                  <div>
                    <strong>Creată la:</strong> {formateazaData(cerereSelectata.dataCreare)}
                  </div>
                  {cerereSelectata.incidentNume && (
                    <div>
                      <strong>Incident:</strong> {cerereSelectata.incidentNume}
                    </div>
                  )}
                </div>

                {cerereSelectata.resurse.length > 0 && (
                  <div className="flex flex-wrap gap-1">
                    {cerereSelectata.resurse.map((r) => (
                      <span key={r.resursaId} className="rounded bg-slate-100 px-2 py-0.5 text-[11px] text-slate-700">
                        {r.nume}: {r.cantitate} {r.unitateMasura}
                      </span>
                    ))}
                  </div>
                )}

                <div className="flex flex-wrap gap-2 pt-1">
                  {cerereSelectata.status === 'NOUA' && (
                    <Link
                      to={`/coordonator/alocare/${cerereSelectata.id}`}
                      className="rounded-lg bg-orange-700 px-3 py-1.5 font-semibold text-white hover:bg-orange-800"
                    >
                      Alocă cererea →
                    </Link>
                  )}
                  {cerereSelectata.stareVerificare !== 'CONFIRMATA_OFICIAL' && (
                    <button
                      type="button"
                      onClick={() => void handleVerificare(cerereSelectata, 'CONFIRMATA_OFICIAL')}
                      className="rounded-lg border border-emerald-300 bg-emerald-50 px-3 py-1.5 font-semibold text-emerald-900 hover:bg-emerald-100"
                    >
                      Confirmă oficial
                    </button>
                  )}
                  {incidentSelectat && (
                    <button
                      type="button"
                      onClick={() => void handleAtaseazaSauDetaseaza(cerereSelectata)}
                      className="rounded-lg border border-slate-300 px-3 py-1.5 font-semibold text-slate-700 hover:bg-slate-50"
                    >
                      {cerereSelectata.incidentId === incidentSelectat.id
                        ? 'Detașează din incident'
                        : 'Atașează la incident'}
                    </button>
                  )}
                </div>

                <div className="pt-2">
                  <NotitePanel cerereId={cerereSelectata.id} />
                </div>
              </div>
            )}
          </div>

          {/* Panou Zone tăcute cu Grivei */}
          <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
            <div className="flex items-center justify-between gap-2">
              <h2 className="text-sm font-bold text-slate-900">Zone tăcute</h2>
              {incidentSelectat && (
                <div className="flex items-center gap-1.5 text-xs">
                  <label htmlFor="ore-tacute" className="text-slate-500">
                    Prag (ore):
                  </label>
                  <input
                    id="ore-tacute"
                    type="number"
                    min={1}
                    max={168}
                    value={oreZoneTacute}
                    onChange={(e) => setOreZoneTacute(e.target.value)}
                    placeholder={String(cfgIncidentCurent?.pragOreZonaTacuta ?? 3)}
                    className="w-16 rounded-lg border border-slate-300 px-2 py-1 text-xs"
                  />
                </div>
              )}
            </div>

            {!incidentSelectat ? (
              <p className="mt-2 text-xs text-slate-500">
                Selectează un incident din bara de filtre pentru a detecta localitățile din perimetru fără niciun semnal.
              </p>
            ) : zoneTacute.length === 0 ? (
              <div className="mt-2">
                <Grivei
                  ipostaza="multumit"
                  ton="calm"
                  compact
                  dimensiune="mic"
                  mesaj="Toate localitățile monitorizate din perimetrul acestui incident au trimis cel puțin un semnal recent."
                />
              </div>
            ) : (
              <div className="mt-2 space-y-2">
                <Grivei
                  ipostaza="adulmeca"
                  ton="calm"
                  compact
                  dimensiune="mic"
                  titlu={`${zoneTacute.length} localități fără semnal`}
                  mesaj={zoneTacute[0].mesajGrivei}
                />
                <ul className="max-h-48 space-y-1.5 overflow-y-auto pt-1">
                  {zoneTacute.map((zt) => (
                    <li
                      key={zt.localitateId}
                      className="flex items-center justify-between gap-2 rounded-xl border border-amber-200 bg-amber-50/70 px-3 py-2 text-xs"
                    >
                      <div>
                        <div className="font-bold text-slate-900">{zt.localitate}</div>
                        <div className="text-[11px] text-slate-600">
                          ~{zt.populatie.toLocaleString('ro-RO')} loc. · {zt.oreFaraSemnal} h fără semnal
                        </div>
                      </div>
                      <button
                        type="button"
                        onClick={() => centreazaPe(zt.latitudine, zt.longitudine)}
                        className="shrink-0 rounded-lg border border-amber-300 bg-white px-2.5 py-1 font-semibold text-amber-900 hover:bg-amber-100"
                      >
                        Arată
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>

          {/* Zone desenate pe incident */}
          {incidentSelectat && (
            <div className="rounded-2xl border border-slate-200 bg-white p-4 shadow-sm">
              <h2 className="text-sm font-bold text-slate-900">Zone desenate ({zone.length})</h2>
              {cfgIncidentCurent && (
                <p className="mt-1 text-[11px] text-slate-500">
                  Recomandat pentru {cfgIncidentCurent.denumire}:{' '}
                  {cfgIncidentCurent.resurseRecomandate.join(', ')}.
                </p>
              )}
              {zone.length === 0 ? (
                <p className="mt-2 text-xs text-slate-500">Nicio zonă desenată încă pe acest incident.</p>
              ) : (
                <ul className="mt-2 space-y-1.5 text-xs">
                  {zone.map((z) => (
                    <li
                      key={z.id}
                      className="flex items-center justify-between gap-2 rounded-xl border border-slate-200 px-3 py-2"
                    >
                      <div>
                        <div className="font-semibold text-slate-900">{z.nume}</div>
                        <div className="text-[11px] text-slate-500">{ETICHETE_ZONA_HARTA[z.tip]}</div>
                      </div>
                      <button
                        type="button"
                        onClick={() => void handleStergeZona(z.id)}
                        className="rounded-lg border border-slate-200 px-2 py-1 text-[11px] font-semibold text-red-700 hover:bg-red-50"
                      >
                        Șterge
                      </button>
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </aside>
      </div>
    </div>
  );
}
