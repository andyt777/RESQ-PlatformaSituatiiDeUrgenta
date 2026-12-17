import { describe, expect, it } from 'vitest';
import {
  cripteazaTextLocal,
  decripteazaTextLocal,
  esteTextCriptatLocal,
  resetCheieLocalaPentruTeste,
} from './criptareLocala';

describe('Etapa 7 — Criptare locală WebCrypto AES-256-GCM pentru IndexedDB', () => {
  it('criptează textul clar (prefix wc1:) și îl decriptează identic cu aceeași cheie neexportabilă', async () => {
    resetCheieLocalaPentruTeste();
    const original = 'Str. Brăilei nr. 142, bl. B3, ap. 19 — cod 849201';
    const cifrat = await cripteazaTextLocal(original);

    expect(esteTextCriptatLocal(cifrat)).toBe(true);
    expect(cifrat).not.toContain('Brăilei');
    expect(cifrat).not.toContain('849201');

    const clar = await decripteazaTextLocal(cifrat);
    expect(clar).toBe(original);
  });

  it('păstrează compatibilitatea transparentă cu datele legacy necriptate', async () => {
    const legacy = 'Adresă necriptată din versiunea anterioară';
    expect(esteTextCriptatLocal(legacy)).toBe(false);
    expect(await decripteazaTextLocal(legacy)).toBe(legacy);
  });
});
