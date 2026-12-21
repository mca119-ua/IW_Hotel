import { fechaLocal, sumarDias } from '../catalogo/formato';
import { RangoInforme } from './informes.modelos';

const NUMERO = new Intl.NumberFormat('es-ES', { maximumFractionDigits: 1, useGrouping: true });
const MES = new Intl.DateTimeFormat('es-ES', { month: 'long' });
const MES_Y_ANIO = new Intl.DateTimeFormat('es-ES', { month: 'long', year: 'numeric' });

/** Cambio de un indicador respecto a otro periodo. */
export interface Variacion {
  sentido: 'sube' | 'baja' | 'igual';
  /** Cuánto cambia, sin signo: «12 %» o «5 puntos». */
  texto: string;
}

/** Número con un decimal como mucho: «1.140» o «29,5». */
export function numeroTexto(valor: number): string {
  return NUMERO.format(valor);
}

/** «74 %», con espacio duro para que no se parta la línea. */
export function porcentajeTexto(valor: number): string {
  return `${numeroTexto(valor)}\u00a0%`;
}

/** Mes completo al que pertenece un día AAAA-MM-DD. */
export function mesDe(dia: string): RangoInforme {
  const desde = `${dia.slice(0, 7)}-01`;
  const siguiente = `${sumarDias(desde, 31).slice(0, 7)}-01`;
  return { desde, hasta: sumarDias(siguiente, -1) };
}

export function mesAnterior(mes: RangoInforme): RangoInforme {
  return mesDe(sumarDias(mes.desde, -1));
}

/** «noviembre» o, con el año, «Noviembre de 2026» para un título. */
export function nombreMes(dia: string, conAnio = false): string {
  if (!conAnio) {
    return MES.format(fechaLocal(dia));
  }
  const texto = MES_Y_ANIO.format(fechaLocal(dia));
  return texto.charAt(0).toUpperCase() + texto.slice(1);
}

/** Cambio en %. null si antes no había nada: no hay porcentaje que calcular. */
export function variacionPorcentaje(actual: number, anterior: number): Variacion | null {
  if (anterior <= 0) {
    return null;
  }
  return variacion(((actual - anterior) / anterior) * 100, (valor) => porcentajeTexto(valor));
}

/** Diferencia entre dos porcentajes, en puntos. */
export function variacionPuntos(actual: number, anterior: number): Variacion {
  return variacion(
    actual - anterior,
    (valor) => `${numeroTexto(valor)} ${valor === 1 ? 'punto' : 'puntos'}`,
  );
}

function variacion(diferencia: number, texto: (valor: number) => string): Variacion {
  const valor = Math.round(Math.abs(diferencia) * 10) / 10;
  if (valor === 0) {
    return { sentido: 'igual', texto: texto(0) };
  }
  return { sentido: diferencia > 0 ? 'sube' : 'baja', texto: texto(valor) };
}
