import { HttpErrorResponse } from '@angular/common/http';
import { ProblemaApi } from '../catalogo/catalogo.modelos';
import {
  EstadoPago,
  EstadoReserva,
  MetodoPago,
  OrigenReserva,
  UnidadSuplemento,
} from './reservas.modelos';

const ESTADOS: Record<EstadoReserva, string> = {
  PENDIENTE_PAGO: 'Pendiente de pago',
  CONFIRMADA: 'Confirmada',
  CANCELADA: 'Cancelada',
};

const ESTADOS_PAGO: Record<EstadoPago, string> = {
  PENDIENTE: 'pendiente',
  PAGADO: 'pagado',
  RECHAZADO: 'rechazado',
  REEMBOLSADO: 'reembolsado',
  CANCELADO: 'cancelado',
};

const METODOS: Record<MetodoPago, string> = {
  TARJETA_TPVV: 'Tarjeta',
  EN_HOTEL: 'En el hotel',
};

const ORIGENES: Record<OrigenReserva, string> = {
  WEB: 'Web',
  RECEPCION: 'Recepción',
};

const UNIDADES: Record<UnidadSuplemento, string> = {
  NOCHE: 'noche',
  PERSONA: 'persona',
  HORA: 'hora',
};

/** Fecha AAAA-MM-DD de un instante ISO 8601 (en la hora del hotel). */
export function fechaDe(iso: string): string {
  return iso.slice(0, 10);
}

/** Hora HH:MM de un instante ISO 8601. */
export function horaDe(iso: string): string {
  return iso.slice(11, 16);
}

export function estadoReservaTexto(estado: EstadoReserva): string {
  return ESTADOS[estado];
}

export function estadoPagoTexto(estado: EstadoPago): string {
  return ESTADOS_PAGO[estado];
}

export function metodoPagoTexto(metodo: MetodoPago): string {
  return METODOS[metodo];
}

export function origenTexto(origen: OrigenReserva): string {
  return ORIGENES[origen];
}

export function unidadSuplementoTexto(unidad: UnidadSuplemento): string {
  return UNIDADES[unidad];
}

/** Descarga un fichero en el navegador a partir de un blob. */
export function descargar(blob: Blob, nombre: string): void {
  if (typeof URL.createObjectURL !== 'function') {
    return;
  }
  const url = URL.createObjectURL(blob);
  const enlace = document.createElement('a');
  enlace.href = url;
  enlace.download = nombre;
  enlace.click();
  URL.revokeObjectURL(url);
}

/** Mensaje de un error de la API (RFC 9457), o el texto por defecto. */
export function mensajeProblema(error: unknown, porDefecto: string): string {
  if (error instanceof HttpErrorResponse) {
    const problema = error.error as ProblemaApi | null;
    const detalle = problema?.detail ?? problema?.title ?? problema?.errores?.[0]?.mensaje;
    if (detalle) {
      return detalle;
    }
  }
  return porDefecto;
}
