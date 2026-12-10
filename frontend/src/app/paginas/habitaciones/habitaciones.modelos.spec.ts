import { HABITACIONES, TIPOS } from './datos-prueba';
import {
  caracteristicas,
  cumpleFiltros,
  opcionesFiltros,
  plantasTexto,
  resumirTipos,
  SIN_FILTROS,
} from './habitaciones.modelos';

describe('habitaciones.modelos', () => {
  it('agrupa las habitaciones activas por tipo, en el orden de los tipos', () => {
    const resumenes = resumirTipos(TIPOS, HABITACIONES);

    expect(resumenes.map((r) => r.tipo.nombre)).toEqual([
      'Doble vista jardín',
      'Doble vista mar',
      'Suite vista mar',
    ]);
    expect(resumenes[0].plantas).toEqual([1, 2, 3]);
    expect(resumenes[2]).toMatchObject({
      plazasMin: 2,
      plazasMax: 3,
      vistas: ['Mar'],
      superficieMin: 48,
      superficieMax: 52,
      plantas: [4],
    });
  });

  it('usa la foto principal del tipo, o null si no tiene', () => {
    const resumenes = resumirTipos(TIPOS, HABITACIONES);

    expect(resumenes[0].foto).toBeNull();
    expect(resumenes[1].foto).toBe('/fotos/8');
  });

  it('un tipo aparece si alguna de sus habitaciones cumple los filtros', () => {
    const porPlanta = resumirTipos(TIPOS, HABITACIONES, { ...SIN_FILTROS, planta: 4 });
    expect(porPlanta.map((r) => r.tipo.id)).toEqual([2, 4]);

    const porPlazas = resumirTipos(TIPOS, HABITACIONES, { ...SIN_FILTROS, plazasMin: 3 });
    expect(porPlazas.map((r) => r.tipo.id)).toEqual([4]);
    // Solo cuentan las habitaciones que cumplen: la de 48 m² y 2 plazas queda fuera.
    expect(porPlazas[0]).toMatchObject({ plazasMin: 3, superficieMin: 52 });

    const porVistas = resumirTipos(TIPOS, HABITACIONES, { ...SIN_FILTROS, vistas: 'Jardín' });
    expect(porVistas.map((r) => r.tipo.id)).toEqual([1]);
  });

  it('comprueba los tres filtros a la vez', () => {
    const suite = HABITACIONES[5];

    expect(cumpleFiltros(suite, SIN_FILTROS)).toBe(true);
    expect(cumpleFiltros(suite, { plazasMin: 3, vistas: 'Mar', planta: 4 })).toBe(true);
    expect(cumpleFiltros(suite, { plazasMin: 3, vistas: 'Mar', planta: 3 })).toBe(false);
  });

  it('ofrece en los filtros solo los valores de las habitaciones activas', () => {
    expect(opcionesFiltros(HABITACIONES)).toEqual({
      plazas: [2, 3],
      vistas: ['Jardín', 'Mar'],
      plantas: [1, 2, 3, 4],
    });
  });

  it('resume las características y las plantas en texto', () => {
    const [jardin, , suite] = resumirTipos(TIPOS, HABITACIONES);

    expect(caracteristicas(jardin)).toBe('2 plazas · Jardín · 24 m²');
    expect(caracteristicas(suite)).toBe('2–3 plazas · Mar · 48–52 m²');
    expect(plantasTexto([4])).toBe('Planta 4');
    expect(plantasTexto([1, 2, 3])).toBe('Plantas 1, 2 y 3');
  });
});
