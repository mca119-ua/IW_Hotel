import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { parametros } from '../catalogo/catalogo.service';
import {
  EstadoPagoTarjeta,
  MisReservas,
  PeticionFechas,
  PeticionReserva,
  Reserva,
  ResultadoModificacion,
  TarjetaPrueba,
} from './reservas.modelos';

/** Base de la API. En desarrollo la resuelve el proxy `/api` (proxy.conf.json). */
export const API_RESERVAS = '/api/v1';

function codificar(localizador: string): string {
  return encodeURIComponent(localizador.trim());
}

/**
 * Reservas del usuario: crear una reserva web con pago en el hotel o con
 * tarjeta (CU-05), consultarla, cambiarla o cancelarla y descargar sus documentos (CU-15, CU-16).
 */
@Injectable({ providedIn: 'root' })
export class ReservasService {
  private readonly http = inject(HttpClient);

  /** Reserva una habitación (tipo + fechas) o una sala (fecha + franja). */
  crear(peticion: PeticionReserva): Observable<Reserva> {
    return this.http.post<Reserva>(`${API_RESERVAS}/reservas`, peticion);
  }

  /** Si ahora se puede pagar con tarjeta y de cuánto tiempo se dispone. */
  pagoTarjeta(): Observable<EstadoPagoTarjeta> {
    return this.http.get<EstadoPagoTarjeta>(`${API_RESERVAS}/pagos/tarjeta`);
  }

  /** Paga una reserva retenida. Un rechazo no es un error HTTP: hay que mirar `pago.estado`. */
  pagar(localizador: string, tarjeta: TarjetaPrueba): Observable<Reserva> {
    return this.http.post<Reserva>(`${API_RESERVAS}/reservas/${codificar(localizador)}/pago`, {
      tarjeta,
    });
  }

  /** Una reserva propia por su localizador. */
  consultar(localizador: string): Observable<Reserva> {
    return this.http.get<Reserva>(`${API_RESERVAS}/reservas/${codificar(localizador)}`);
  }

  /** Las reservas del usuario, separadas en futuras, pasadas y canceladas. */
  misReservas(localizador = ''): Observable<MisReservas> {
    return this.http.get<MisReservas>(`${API_RESERVAS}/mis-reservas`, {
      params: parametros({ localizador }),
    });
  }

  /** Cambia las fechas. Con `simular` solo devuelve la diferencia de precio. */
  modificar(
    localizador: string,
    fechas: PeticionFechas,
    simular = false,
  ): Observable<ResultadoModificacion> {
    return this.http.patch<ResultadoModificacion>(
      `${API_RESERVAS}/mis-reservas/${codificar(localizador)}`,
      fechas,
      { params: parametros({ simular: simular || undefined }) },
    );
  }

  /** Cancela una reserva propia, con un motivo opcional. */
  cancelar(localizador: string, motivo?: string): Observable<Reserva> {
    return this.http.post<Reserva>(
      `${API_RESERVAS}/mis-reservas/${codificar(localizador)}/cancelar`,
      motivo ? { motivo } : null,
    );
  }

  /** Justificante de la reserva en PDF. */
  justificante(localizador: string): Observable<Blob> {
    return this.http.get(`${API_RESERVAS}/mis-reservas/${codificar(localizador)}/justificante`, {
      responseType: 'blob',
    });
  }

  /** Evento de calendario (.ics) de la reserva. */
  calendario(localizador: string): Observable<Blob> {
    return this.http.get(`${API_RESERVAS}/mis-reservas/${codificar(localizador)}/calendario`, {
      responseType: 'blob',
    });
  }
}
