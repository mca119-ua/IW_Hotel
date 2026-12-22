import {
  anchoBarra,
  errorRango,
  mesAnterior,
  mesDe,
  nombreMes,
  numeroTexto,
  periodoTexto,
  rotuloTexto,
  variacionPorcentaje,
  variacionPuntos,
} from './formato-informes';

describe('formato de informes', () => {
  it('calcula el mes completo de un día y el anterior', () => {
    expect(mesDe('2026-12-21')).toEqual({ desde: '2026-12-01', hasta: '2026-12-31' });
    expect(mesDe('2028-02-29')).toEqual({ desde: '2028-02-01', hasta: '2028-02-29' });
    expect(mesAnterior(mesDe('2027-01-31'))).toEqual({ desde: '2026-12-01', hasta: '2026-12-31' });
    expect(mesAnterior(mesDe('2027-03-31'))).toEqual({ desde: '2027-02-01', hasta: '2027-02-28' });
  });

  it('escribe los meses y los números en español', () => {
    expect(nombreMes('2026-11-01')).toBe('noviembre');
    expect(nombreMes('2026-11-01', true)).toBe('Noviembre de 2026');
    expect(numeroTexto(1140)).toBe('1.140');
    expect(numeroTexto(29.5)).toBe('29,5');
  });

  it('compara en porcentaje', () => {
    expect(variacionPorcentaje(112, 100)).toEqual({ sentido: 'sube', texto: '12\u00a0%' });
    expect(variacionPorcentaje(97, 100)).toEqual({ sentido: 'baja', texto: '3\u00a0%' });
    expect(variacionPorcentaje(100, 100)?.sentido).toBe('igual');
  });

  it('no da un porcentaje si antes no había nada o se devolvió más de lo cobrado', () => {
    expect(variacionPorcentaje(50, 0)).toBeNull();
    expect(variacionPorcentaje(50, -20)).toBeNull();
  });

  it('compara porcentajes en puntos', () => {
    expect(variacionPuntos(74, 69)).toEqual({ sentido: 'sube', texto: '5 puntos' });
    expect(variacionPuntos(60.3, 61.3)).toEqual({ sentido: 'baja', texto: '1 punto' });
    expect(variacionPuntos(8, 0)).toEqual({ sentido: 'sube', texto: '8 puntos' });
  });
});

describe('formato de informes: rangos y rótulos', () => {
  it('valida el rango de fechas como la API', () => {
    expect(errorRango('2026-12-01', '2026-12-31')).toBeNull();
    expect(errorRango('', '2026-12-31')).toContain('las dos fechas');
    expect(errorRango('2026-12-31', '2026-12-01')).toContain('no puede ser posterior');
    expect(errorRango('2026-01-01', '2026-12-31')).toBeNull();
    expect(errorRango('2026-01-01', '2027-01-02')).toContain('366');
  });

  it('da nombre a días, meses y valores de la API', () => {
    expect(periodoTexto('2026-11-14')).toContain('14');
    expect(periodoTexto('2026-11')).toBe('noviembre de 2026');
    expect(periodoTexto('Planta 2')).toBe('Planta 2');
    expect(rotuloTexto('TARJETA_TPVV')).toBe('Tarjeta');
    expect(rotuloTexto('OTRO')).toBe('OTRO');
  });

  it('calcula el ancho de las barras sin pasarse', () => {
    expect(anchoBarra(5, 10)).toBe(50);
    expect(anchoBarra(0, 10)).toBe(0);
    expect(anchoBarra(3, 0)).toBe(0);
    expect(anchoBarra(20, 10)).toBe(100);
  });
});
