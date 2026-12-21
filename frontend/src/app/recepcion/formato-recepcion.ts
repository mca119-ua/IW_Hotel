import { euros, fechaCorta, sumarDias } from '../catalogo/formato';
import { fechaDe, horaDe, metodoPagoTexto } from '../reservas/formato-reserva';
import { Reserva, TipoEspacio } from '../reservas/reservas.modelos';
import { FiltrosReservas, ReservaRecepcion, ResumenUsuario } from './recepcion.modelos';

/** «Lucía Martínez Soler». */
export function nombreCompleto(usuario: Pick<ResumenUsuario, 'nombre' | 'apellidos'>): string {
  return `${usuario.nombre} ${usuario.apellidos}`.trim();
}

/** Espacio de una reserva: «Doble vista mar · 214» o «Sala Poniente». */
export function espacioTexto(reserva: Reserva): string {
  const espacio = reserva.espacio;
  if (espacio.tipo === 'HABITACION') {
    return espacio.tipoHabitacion
      ? `${espacio.tipoHabitacion} · ${espacio.nombre}`
      : espacio.nombre;
  }
  return espacio.nombre;
}

/** Fechas de una reserva: «11 dic → 14 dic» o «12 dic · 09:00–13:00» (o «día completo»). */
export function fechasTexto(reserva: Reserva): string {
  const inicio = fechaDe(reserva.inicio);
  if (reserva.espacio.tipo === 'HABITACION') {
    return `${fechaCorta(inicio)} → ${fechaCorta(fechaDe(reserva.fin))}`;
  }
  const franja = reserva.diaCompleto
    ? 'día completo'
    : `${horaDe(reserva.inicio)}–${horaDe(reserva.fin)}`;
  return `${fechaCorta(inicio)} · ${franja}`;
}

/** Estado del cobro: «Pagada», «Pendiente: 360,00 €» o «Sin cobro» si está cancelada. */
export function cobroTexto(r: ReservaRecepcion): string {
  if (r.reserva.estado === 'CANCELADA') {
    return r.importePagado > 0 ? `Pagado ${euros(r.importePagado)}` : 'Sin cobro';
  }
  return r.importePendiente > 0 ? `Pendiente: ${euros(r.importePendiente)}` : 'Pagada';
}

/**
 * Convierte el texto de la búsqueda rápida en filtros de la API: un localizador («IMP-…»),
 * un teléfono (solo cifras, espacios, «+», guiones y paréntesis) o un cliente (nombre o correo).
 */
export function filtrosDeBusqueda(texto: string): FiltrosReservas {
  const busqueda = texto.trim();
  if (!busqueda) {
    return {};
  }
  if (/^imp-/i.test(busqueda)) {
    return { localizador: busqueda };
  }
  if (/^\+?[\d\s()-]{3,}$/.test(busqueda)) {
    return { telefono: busqueda.replace(/\s+/g, ' ') };
  }
  return { cliente: busqueda };
}

/** Un momento del historial de una reserva. */
export interface EventoHistorial {
  fecha: string;
  texto: string;
}

/** Historial de una reserva a partir de sus fechas y su cobro, del más antiguo al más reciente. */
export function historial(r: ReservaRecepcion): EventoHistorial[] {
  const reserva = r.reserva;
  const autor = r.creadaPor ? nombreCompleto(r.creadaPor) : nombreCompleto(r.cliente);
  const eventos: EventoHistorial[] = [
    {
      fecha: reserva.creadaEn,
      texto:
        reserva.origen === 'WEB'
          ? `Creada por la web (${autor})`
          : `Creada en recepción por ${autor}`,
    },
  ];
  if (reserva.modificadaEn) {
    eventos.push({ fecha: reserva.modificadaEn, texto: 'Fechas modificadas' });
  }
  if (reserva.canceladaEn) {
    eventos.push({
      fecha: reserva.canceladaEn,
      texto: reserva.motivoCancelacion ? `Cancelada: ${reserva.motivoCancelacion}` : 'Cancelada',
    });
  }
  return eventos.sort((a, b) => a.fecha.localeCompare(b.fecha));
}

/** Forma de pago y estado, p. ej. «En el hotel · pendiente: 360,00 €». */
export function pagoTexto(r: ReservaRecepcion): string {
  const metodo = metodoPagoTexto(r.reserva.pago.metodo);
  const { estado, devuelto, enDevolucion } = r.reserva.pago;
  if (r.reserva.estado === 'CANCELADA') {
    if (enDevolucion > 0) {
      return `${metodo} · devolución en curso: ${euros(enDevolucion)}`;
    }
    return devuelto > 0 ? `${metodo} · devuelto: ${euros(devuelto)}` : metodo;
  }
  if (estado === 'RECHAZADO') {
    return `${metodo} · rechazada, puede reintentarlo`;
  }
  return r.importePendiente > 0
    ? `${metodo} · pendiente: ${euros(r.importePendiente)}`
    : `${metodo} · pagada`;
}

/**
 * Instante ISO 8601 con el desfase horario local de esa fecha y hora, p. ej.
 * «2027-07-10T15:00:00+02:00» (el backend recibe OffsetDateTime).
 */
export function instanteLocal(fecha: string, hora: string): string {
  const [anio, mes, dia] = fecha.split('-').map(Number);
  const [h, m] = hora.split(':').map(Number);
  const local = new Date(anio, mes - 1, dia, h, m);
  const minutos = -local.getTimezoneOffset();
  const signo = minutos >= 0 ? '+' : '-';
  const abs = Math.abs(minutos);
  const desfase = `${signo}${dos(Math.floor(abs / 60))}:${dos(abs % 60)}`;
  return `${fecha}T${dos(h)}:${dos(m)}:00${desfase}`;
}

/**
 * Periodo de un bloqueo de varios días, ambos incluidos. Una habitación se bloquea como las
 * estancias, de las 15:00 del primer día a las 12:00 del último; una sala, los días completos.
 */
export function periodoBloqueo(
  tipo: TipoEspacio,
  desde: string,
  hasta: string,
): { desde: string; hasta: string } {
  if (tipo === 'HABITACION') {
    return { desde: instanteLocal(desde, '15:00'), hasta: instanteLocal(hasta, '12:00') };
  }
  return {
    desde: instanteLocal(desde, '00:00'),
    hasta: instanteLocal(sumarDias(hasta, 1), '00:00'),
  };
}

/** Error de las fechas de un bloqueo, o null si son válidas. */
export function errorPeriodoBloqueo(
  tipo: TipoEspacio,
  desde: string,
  hasta: string,
): string | null {
  if (!desde || !hasta) {
    return 'Indica las dos fechas.';
  }
  if (tipo === 'HABITACION' ? hasta <= desde : hasta < desde) {
    return tipo === 'HABITACION'
      ? 'Para una habitación, «hasta» debe ser posterior a «desde» (al menos una noche).'
      : '«Hasta» no puede ser anterior a «desde».';
  }
  return null;
}

function dos(n: number): string {
  return String(n).padStart(2, '0');
}
