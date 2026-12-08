import { ParamMap } from '@angular/router';
import { BusquedaDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';

/**
 * Lee la búsqueda de los parámetros de la URL (RF-04, RF-19). Devuelve null si
 * faltan los datos imprescindibles para consultar la disponibilidad.
 */
export function leerBusqueda(params: ParamMap): BusquedaDisponibilidad | null {
  const tipo = params.get('tipo');

  if (tipo === 'sala' || (!tipo && params.has('fecha'))) {
    const fecha = params.get('fecha');
    if (!fecha) {
      return null;
    }
    const diaCompleto = params.get('diaCompleto') === 'true';
    return {
      modo: 'sala',
      fecha,
      horaInicio: diaCompleto ? null : params.get('horaInicio'),
      horaFin: diaCompleto ? null : params.get('horaFin'),
      diaCompleto,
      asistentes: numero(params.get('asistentes'), 1),
    };
  }

  const entrada = params.get('entrada');
  const salida = params.get('salida');
  if (!entrada || !salida) {
    return null;
  }
  return {
    modo: 'habitacion',
    entrada,
    salida,
    huespedes: numero(params.get('huespedes'), 1),
  };
}

/** Número positivo de la URL, o el valor por defecto si no es válido. */
function numero(valor: string | null, porDefecto: number): number {
  const numero = Number(valor);
  return Number.isFinite(numero) && numero > 0 ? Math.trunc(numero) : porDefecto;
}
