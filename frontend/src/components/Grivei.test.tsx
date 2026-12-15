import { createElement } from 'react';
import { renderToStaticMarkup } from 'react-dom/server';
import { describe, expect, it } from 'vitest';
import { Grivei, LogoResq, type IpostazaGrivei } from './Grivei';
import { PALETA_BRAND, TOKENI_URGENTA } from '../utils/format';

function canalLiniar(hex2: string): number {
  const c = parseInt(hex2, 16) / 255;
  return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
}

function luminantaRelativa(hex: string): number {
  const curat = hex.replace('#', '');
  const r = canalLiniar(curat.slice(0, 2));
  const g = canalLiniar(curat.slice(2, 4));
  const b = canalLiniar(curat.slice(4, 6));
  return 0.2126 * r + 0.7152 * g + 0.0722 * b;
}

function raportContrast(hex1: string, hex2: string): number {
  const l1 = luminantaRelativa(hex1);
  const l2 = luminantaRelativa(hex2);
  const lum = Math.max(l1, l2);
  const intun = Math.min(l1, l2);
  return (lum + 0.05) / (intun + 0.05);
}

describe('Grivei și identitatea vizuală ResQ', () => {
  const TOATE_IPOSTAZELE: IpostazaGrivei[] = ['atent', 'adulmeca', 'alearga', 'doarme', 'multumit', 'calm'];

  it('randează toate cele 6 ipostaze vectoriale cu mesajul și eticheta accesibilă', () => {
    for (const ipostaza of TOATE_IPOSTAZELE) {
      const html = renderToStaticMarkup(
        createElement(Grivei, {
          ipostaza,
          mesaj: `Mesaj pentru ${ipostaza}`,
          titlu: 'Titlu de stare',
        }),
      );
      expect(html).toContain(`data-ipostaza="${ipostaza}"`);
      expect(html).toContain(`Mesaj pentru ${ipostaza}`);
      expect(html).toContain('Titlu de stare');
      expect(html).toContain('<svg');
    }
  });

  it('dezactivează animațiile în tonul calm (formular de criză / erori) și le permite doar în tonul jucăuș', () => {
    const htmlCalm = renderToStaticMarkup(
      createElement(Grivei, { ipostaza: 'alearga', mesaj: 'Se trimite cererea...', ton: 'calm' }),
    );
    expect(htmlCalm).toContain('data-animat="false"');
    expect(htmlCalm).not.toContain('grivei-animat');

    const htmlJucaus = renderToStaticMarkup(
      createElement(Grivei, { ipostaza: 'alearga', mesaj: 'Se încarcă coada...', ton: 'jucaus' }),
    );
    expect(htmlJucaus).toContain('data-animat="true"');
    expect(htmlJucaus).toContain('grivei-animat');
  });

  it('logo-ul nou conține pinul portocaliu reflectorizant și bleumarinul profund, fără crucea roșie', () => {
    const htmlLogo = renderToStaticMarkup(createElement(LogoResq));
    expect(htmlLogo).toContain('#0f172a');
    expect(htmlLogo).toContain('#ea580c');
    expect(htmlLogo).not.toContain('#b91c1c');
  });

  it('respectă contrastul WCAG AA (>= 4.5:1) pentru toate nivelurile de urgență și paleta brand', () => {
    for (const [nivel, token] of Object.entries(TOKENI_URGENTA)) {
      const contrast = raportContrast(token.textHex, token.fundalHex);
      expect(contrast, `Contrast insuficient pentru nivelul ${nivel}`).toBeGreaterThanOrEqual(4.5);
    }

    expect(raportContrast(PALETA_BRAND.alb, PALETA_BRAND.bleumarinProfund)).toBeGreaterThanOrEqual(4.5);
    expect(raportContrast(PALETA_BRAND.alb, PALETA_BRAND.portocaliuButon)).toBeGreaterThanOrEqual(4.5);
    expect(raportContrast(PALETA_BRAND.alb, PALETA_BRAND.rosuUrgenta112)).toBeGreaterThanOrEqual(4.5);
  });
});
