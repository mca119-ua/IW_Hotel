import { ParamMap } from '@angular/router';
import {
  BusquedaHabitacion,
  BusquedaSala,
  parametrosDeBusqueda,
} from '../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import { fechaDe, horaDe } from './formato-reserva';
import { Reserva } from './reservas.modelos';

/** Una habitación elegida en los resultados; el cliente reserva un tipo, no una habitación concreta. */
export interface SeleccionHabitacion extends BusquedaHabitacion {
  tipoHabitacionId: number;
}

/** Una sala elegida en los resultados, con su fecha y franja. */
export interface SeleccionSala extends BusquedaSala {
  salaId: number;
}

/** Lo que el cliente ha elegido para reservar, conservado en la URL del flujo (#38). */
export type SeleccionReserva = SeleccionHabitacion | SeleccionSala;

function numero(valor: string | null): number | null {
  if (!valor) {
    return null;
  }
  const numero = Number(valor);
  return Number.isInteger(numero) && numero > 0 ? numero : null;
}

/** Lee la selección de los parámetros de la URL; null si falta algo imprescindible. */
export function leerSeleccion(params: ParamMap): SeleccionReserva | null {
  const tipo = params.get('tipo');

  if (tipo === 'sala' || (!tipo && params.has('fecha'))) {
    const salaId = numero(params.get('salaId'));
    const fecha = params.get('fecha');
    if (!salaId || !fecha) {
      return null;
    }
    const diaCompleto = params.get('diaCompleto') === 'true';
    const horaInicio = diaCompleto ? null : params.get('horaInicio');
    const horaFin = diaCompleto ? null : params.get('horaFin');
    if (!diaCompleto && (!horaInicio || !horaFin)) {
      return null;
    }
    return {
      modo: 'sala',
      salaId,
      fecha,
      horaInicio,
      horaFin,
      diaCompleto,
      asistentes: numero(params.get('asistentes')) ?? 1,
    };
  }

  const tipoHabitacionId = numero(params.get('tipoHabitacionId'));
  const entrada = params.get('entrada');
  const salida = params.get('salida');
  if (!tipoHabitacionId || !entrada || !salida) {
    return null;
  }
  return {
    modo: 'habitacion',
    tipoHabitacionId,
    entrada,
    salida,
    huespedes: numero(params.get('huespedes')) ?? 1,
  };
}

/** Parámetros de la URL del flujo de reserva para conservar la selección. */
export function parametrosSeleccion(seleccion: SeleccionReserva): Record<string, string | boolean> {
  if (seleccion.modo === 'habitacion') {
    return {
      ...parametrosDeBusqueda(seleccion),
      tipoHabitacionId: String(seleccion.tipoHabitacionId),
    };
  }
  return {
    ...parametrosDeBusqueda(seleccion),
    salaId: String(seleccion.salaId),
  };
}

/** La selección con la que se hizo una reserva, para volver a reservar lo mismo. */
export function seleccionDeReserva(reserva: Reserva): SeleccionReserva {
  if (reserva.espacio.tipo === 'HABITACION') {
    return {
      modo: 'habitacion',
      tipoHabitacionId: reserva.espacio.tipoHabitacionId ?? 0,
      entrada: fechaDe(reserva.inicio),
      salida: fechaDe(reserva.fin),
      huespedes: reserva.personas,
    };
  }
  const diaCompleto = reserva.diaCompleto === true;
  return {
    modo: 'sala',
    salaId: reserva.espacio.id,
    fecha: fechaDe(reserva.inicio),
    horaInicio: diaCompleto ? null : horaDe(reserva.inicio),
    horaFin: diaCompleto ? null : horaDe(reserva.fin),
    diaCompleto,
    asistentes: reserva.personas,
  };
}

/** Parámetros para volver a los resultados de disponibilidad sin la opción elegida. */
export function parametrosBusquedaDeSeleccion(seleccion: SeleccionReserva): Record<string, string> {
  return parametrosDeBusqueda(seleccion);
}

/** Inicio del uso del espacio, en la hora del hotel. */
export function inicioDeSeleccion(seleccion: SeleccionReserva): Date {
  if (seleccion.modo === 'habitacion') {
    return new Date(`${seleccion.entrada}T15:00:00`);
  }
  const hora = seleccion.diaCompleto ? '00:00' : (seleccion.horaInicio ?? '00:00');
  return new Date(`${seleccion.fecha}T${hora}:00`);
}

/**
 * Fecha límite para cancelar por la web: 48 horas antes de la entrada o del
 * inicio de la sala (RF-22). Hasta entonces la reserva se puede cancelar.
 */
export function limiteCancelacion(seleccion: SeleccionReserva): string {
  const limite = new Date(inicioDeSeleccion(seleccion).getTime() - 48 * 60 * 60 * 1000);
  if (Number.isNaN(limite.getTime())) {
    return '';
  }
  const dia = new Intl.DateTimeFormat('es-ES', {
    day: 'numeric',
    month: 'short',
    year: 'numeric',
  }).format(limite);
  const hora = new Intl.DateTimeFormat('es-ES', {
    hour: '2-digit',
    minute: '2-digit',
  }).format(limite);
  return `${dia} a las ${hora}`;
}
