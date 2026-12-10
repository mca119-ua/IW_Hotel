import { Foto, Temporada } from '../../catalogo/catalogo.modelos';
import { HABITACIONES, habitacion, JARDIN } from '../habitaciones/datos-prueba';
import {
  anioDe,
  fotosGaleria,
  periodosTexto,
  tramosDesglose,
  validarFechas,
} from './detalle-habitacion.modelos';

function foto(id: number, orden: number, principal = false): Foto {
  return { id, url: `/fotos/${id}`, tipo: null, tamanoBytes: null, orden, principal };
}

describe('detalle-habitacion.modelos', () => {
  it('agrupa las noches del desglose por temporada y precio', () => {
    const tramos = tramosDesglose([
      { fecha: '2027-06-29', temporada: 'MEDIA', precio: 120 },
      { fecha: '2027-06-30', temporada: 'MEDIA', precio: 120 },
      { fecha: '2027-07-01', temporada: 'ALTA', precio: 155 },
    ]);

    expect(tramos).toEqual([
      { temporada: 'MEDIA', noches: 2, precio: 120, importe: 240 },
      { temporada: 'ALTA', noches: 1, precio: 155, importe: 155 },
    ]);
  });

  it('suma bien los céntimos de varias noches', () => {
    const tramos = tramosDesglose([
      { fecha: '2027-01-10', temporada: 'BAJA', precio: 95.1 },
      { fecha: '2027-01-11', temporada: 'BAJA', precio: 95.1 },
      { fecha: '2027-01-12', temporada: 'BAJA', precio: 95.1 },
    ]);

    expect(tramos[0].importe).toBe(285.3);
  });

  it('describe los periodos de una temporada en un año', () => {
    const media: Temporada = {
      id: 2,
      nivel: 'MEDIA',
      nombre: 'Media',
      periodos: [
        { id: 3, nivel: 'MEDIA', fechaInicio: '2026-09-01', fechaFin: '2026-12-31' },
        { id: 1, nivel: 'MEDIA', fechaInicio: '2026-01-01', fechaFin: '2026-01-09' },
        { id: 9, nivel: 'MEDIA', fechaInicio: '2027-01-01', fechaFin: '2027-01-09' },
      ],
    };

    const texto = periodosTexto(media, 2026);

    expect(texto.split(', ')).toHaveLength(2);
    expect(texto.indexOf('9')).toBeLessThan(texto.indexOf('sept'));
    expect(periodosTexto(media, 2030)).toBe('');
  });

  it('reúne las fotos del tipo sin repetir, las principales primero', () => {
    const fotos = fotosGaleria([
      habitacion(101, JARDIN, 2, 'Jardín', 24, { fotos: [foto(1, 2), foto(2, 1)] }),
      habitacion(102, JARDIN, 2, 'Jardín', 24, { fotos: [foto(3, 0, true), foto(1, 2)] }),
    ]);

    expect(fotos).toEqual(['/fotos/3', '/fotos/2', '/fotos/1']);
    expect(fotosGaleria(HABITACIONES.slice(0, 1))).toEqual([]);
  });

  it('valida las fechas sin consultar a la API', () => {
    const hoy = '2026-12-10';

    expect(validarFechas('2026-12-10', '2026-12-13', hoy)).toEqual({});
    expect(validarFechas('2026-12-09', '2026-12-13', hoy).entrada).toBeDefined();
    expect(validarFechas('2026-12-12', '2026-12-12', hoy).salida).toBeDefined();
    expect(validarFechas('', '', hoy)).toEqual({
      entrada: expect.any(String),
      salida: expect.any(String),
    });
    expect(anioDe('2027-03-01')).toBe(2027);
  });
});
