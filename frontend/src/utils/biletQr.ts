import QRCode from 'qrcode';

/**
 * Construiește URL-ul public „Pe urme” pentru codul de urmărire (niciodată codul de confirmare!).
 */
export function construiesteUrlUrmarire(codUrmarire: string, origine: string): string {
  const curat = codUrmarire.trim().toUpperCase();
  const baza = origine.replace(/\/$/, '');
  return `${baza}/urmarire?cod=${encodeURIComponent(curat)}`;
}

/**
 * Generează un data-URL PNG pentru codul QR care deschide direct pagina „Pe urme”.
 */
export async function genereazaQrDataUrl(urlUrmarire: string): Promise<string> {
  return QRCode.toDataURL(urlUrmarire, {
    width: 220,
    margin: 2,
    color: {
      dark: '#0f172a',
      light: '#ffffff',
    },
    errorCorrectionLevel: 'M',
  });
}
