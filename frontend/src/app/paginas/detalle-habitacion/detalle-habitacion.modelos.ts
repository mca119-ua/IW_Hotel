import { Habitacion, NivelTemporada, PrecioDia, Temporada } from '../../catalogo/catalogo.modelos';
import { fechaCorta, fechaLocal } from '../../catalogo/formato';

/** Noches seguidas o no de una misma temporada y precio, para el desglose del total. */
export interface TramoPrecio {
  temporada: NivelTemporada;
  noches: number;
  precio: number;
  importe: number;
}

/**
 * Agrupa el desglose por noche de la API en tramos de la misma temporada y precio,
 * en el orden en que aparecen: «2 noches × 120 €» + «1 noche × 155 €».
 */
export function tramosDesglose(desglose: PrecioDia[]): TramoPrecio[] {
  const tramos: TramoPrecio[] = [];
  for (const dia of desglose) {
    const tramo = tramos.find((t) => t.temporada === dia.temporada && t.precio === dia.precio);
    if (tramo) {
      tramo.noches++;
      tramo.importe = redondear(tramo.importe + dia.precio);
    } else {
      tramos.push({ temporada: dia.temporada, noches: 1, precio: dia.precio, importe: dia.precio });
    }
  }
  return tramos;
}

/**
 * Periodos de una temporada que tocan un año, en texto: «10 ene – 31 mar» o
 * «1 ene – 9 ene, 1 abr – 30 jun». Vacío si no tiene periodos ese año.
 */
export function periodosTexto(temporada: Temporada, anio: number): string {
  const inicioAnio = `${anio}-01-01`;
  const finAnio = `${anio}-12-31`;
  return temporada.periodos
    .filter((p) => p.fechaInicio <= finAnio && p.fechaFin >= inicioAnio)
    .sort((a, b) => a.fechaInicio.localeCompare(b.fechaInicio))
    .map((p) => {
      const desde = p.fechaInicio < inicioAnio ? inicioAnio : p.fechaInicio;
      const hasta = p.fechaFin > finAnio ? finAnio : p.fechaFin;
      return `${fechaCorta(desde)} – ${fechaCorta(hasta)}`;
    })
    .join(', ');
}

/**
 * Fotos de la galería de un tipo: las de sus habitaciones sin repetir, primero
 * las principales y después por orden.
 */
export function fotosGaleria(habitaciones: Habitacion[]): string[] {
  const fotos = habitaciones
    .flatMap((h) => h.fotos)
    .sort((a, b) => Number(b.principal) - Number(a.principal) || a.orden - b.orden);
  return [...new Set(fotos.map((foto) => foto.url))];
}

/** Errores de las fechas de la consulta, antes de preguntar a la API (RF-19). */
export interface ErroresFechas {
  entrada?: string;
  salida?: string;
}

export function validarFechas(entrada: string, salida: string, hoy: string): ErroresFechas {
  const errores: ErroresFechas = {};
  if (!entrada || entrada < hoy) {
    errores.entrada = 'Elige una fecha de entrada a partir de hoy.';
  }
  if (!salida || salida <= entrada) {
    errores.salida = 'La salida debe ser posterior a la entrada.';
  }
  return errores;
}

/** Año de una fecha AAAA-MM-DD. */
export function anioDe(iso: string): number {
  return fechaLocal(iso).getFullYear();
}

function redondear(valor: number): number {
  return Math.round(valor * 100) / 100;
}
