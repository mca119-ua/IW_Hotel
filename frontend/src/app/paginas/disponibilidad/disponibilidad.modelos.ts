import { ParamMap } from '@angular/router';
import {
  BusquedaDisponibilidad,
  BusquedaSala,
} from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { hoyISO } from '../../catalogo/formato';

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

/**
 * Búsqueda de salas sin fecha todavía (por ejemplo, desde la página de salas): con qué abrir el buscador.
 * Devuelve null si no se buscan salas.
 */
export function leerSalaSinFecha(params: ParamMap): BusquedaSala | null {
  if (params.get('tipo') !== 'sala' || params.get('fecha')) {
    return null;
  }
  return {
    modo: 'sala',
    fecha: hoyISO(),
    horaInicio: null,
    horaFin: null,
    diaCompleto: false,
    asistentes: numero(params.get('asistentes'), 20),
  };
}

/** Sala concreta que el cliente quiere reservar, si la URL la indica. */
export function leerSalaElegida(params: ParamMap): number | null {
  return params.get('tipo') === 'sala' ? numero(params.get('salaId'), 0) || null : null;
}

/** Número positivo de la URL, o el valor por defecto si no es válido. */
function numero(valor: string | null, porDefecto: number): number {
  const numero = Number(valor);
  return Number.isFinite(numero) && numero > 0 ? Math.trunc(numero) : porDefecto;
}
