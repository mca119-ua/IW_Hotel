import { Temporada } from './catalogo.modelos';
import {
  accesoTexto,
  ambitoTexto,
  euros,
  fecha,
  fechaCorta,
  hoyISO,
  nivelTexto,
  nochesEntre,
  precioDesde,
  precioEnTemporada,
  rangoFechas,
  sumarDias,
  temporadaDe,
  unidadTexto,
  urlFoto,
} from './formato';

const TEMPORADAS: Temporada[] = [
  {
    id: 1,
    nivel: 'BAJA',
    nombre: 'Temporada baja',
    periodos: [{ id: 1, nivel: 'BAJA', fechaInicio: '2027-01-01', fechaFin: '2027-03-31' }],
  },
  {
    id: 2,
    nivel: 'ALTA',
    nombre: 'Temporada alta',
    periodos: [{ id: 2, nivel: 'ALTA', fechaInicio: '2027-07-01', fechaFin: '2027-08-31' }],
  },
];

describe('formato', () => {
  it('formatea precios en euros', () => {
    expect(euros(95)).toContain('95');
    expect(euros(95)).toContain('€');
  });

  it('formatea fechas en español sin desfase de zona horaria', () => {
    expect(fecha('2027-06-28')).toContain('28');
    expect(fecha('2027-06-28')).toContain('2027');
    expect(fechaCorta('2027-06-28')).toContain('28');
    expect(fechaCorta('2027-06-28')).not.toContain('2027');
  });

  it('construye rangos de fechas', () => {
    const rango = rangoFechas('2027-06-28', '2027-07-02');
    expect(rango).toContain('28');
    expect(rango).toContain('2027');
  });

  it('suma días y cuenta las noches de la estancia', () => {
    expect(sumarDias('2027-12-30', 3)).toBe('2028-01-02');
    expect(sumarDias('2027-03-01', -1)).toBe('2027-02-28');
    expect(nochesEntre('2027-06-28', '2027-07-02')).toBe(4);
    expect(nochesEntre('2027-06-28', '2027-06-28')).toBe(0);
    expect(nochesEntre('2027-07-02', '2027-06-28')).toBe(0);
  });

  it('devuelve la fecha de hoy como AAAA-MM-DD', () => {
    expect(hoyISO()).toMatch(/^\d{4}-\d{2}-\d{2}$/);
  });

  it('encuentra la temporada de una fecha', () => {
    expect(temporadaDe('2027-02-10', TEMPORADAS)).toBe('BAJA');
    expect(temporadaDe('2027-07-15', TEMPORADAS)).toBe('ALTA');
    expect(temporadaDe('2027-12-01', TEMPORADAS)).toBeNull();
  });

  it('usa la foto por defecto cuando no hay', () => {
    expect(urlFoto(null)).toBe('img/sin-foto.svg');
    expect(urlFoto('/api/v1/fotos/12/imagen')).toBe('/api/v1/fotos/12/imagen');
    expect(
      urlFoto({
        id: 1,
        url: '/img/x.jpg',
        tipo: null,
        tamanoBytes: null,
        orden: 0,
        principal: true,
      }),
    ).toBe('/img/x.jpg');
  });

  it('calcula el precio más bajo y los textos legibles', () => {
    expect(precioDesde({ baja: 75, media: 95, alta: 125 })).toBe(75);
    expect(nivelTexto('ALTA')).toContain('alta');
    expect(unidadTexto('NOCHE')).toBe('noche');
    expect(ambitoTexto('SALA')).toBe('sala');
    expect(accesoTexto('PUBLICO')).toBe('Abierto al público');
    expect(accesoTexto('SOLO_ALOJADOS')).toBe('Solo clientes alojados');
  });

  it('da el precio de la temporada indicada o, sin temporada, el más bajo', () => {
    const tarifas = { baja: 75, media: 95, alta: 125 };

    expect(precioEnTemporada(tarifas, 'BAJA')).toBe(75);
    expect(precioEnTemporada(tarifas, 'MEDIA')).toBe(95);
    expect(precioEnTemporada(tarifas, 'ALTA')).toBe(125);
    expect(precioEnTemporada(tarifas, null)).toBe(75);
  });
});
