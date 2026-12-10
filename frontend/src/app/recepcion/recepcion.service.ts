import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable, map } from 'rxjs';
import { parametros } from '../catalogo/catalogo.service';
import { PeticionFechas, Reserva, ResultadoModificacion } from '../reservas/reservas.modelos';
import {
  Bloqueo,
  ClienteAlojado,
  ClienteRecepcion,
  Cobro,
  FiltrosReservas,
  PanelDia,
  PeticionBloqueo,
  PeticionReservaRecepcion,
  ReservaCreada,
  ReservaRecepcion,
} from './recepcion.modelos';

export const API_RECEPCION = '/api/v1/recepcion';

/**
 * Operaciones de recepción (CU-06 a CU-10, CU-21, CU-22): panel del día, reservas, clientes,
 * cobros y bloqueos. Requieren rol RECEPCION o WEBMASTER; el token lo añade el interceptor.
 */
@Injectable({ providedIn: 'root' })
export class RecepcionService {
  private readonly http = inject(HttpClient);

  /** Panel de un día (por defecto, hoy). */
  panel(fecha?: string): Observable<PanelDia> {
    return this.http.get<PanelDia>(`${API_RECEPCION}/panel`, { params: parametros({ fecha }) });
  }

  buscarReservas(filtros: FiltrosReservas = {}): Observable<ReservaRecepcion[]> {
    return this.http.get<ReservaRecepcion[]>(`${API_RECEPCION}/reservas`, {
      params: parametros({ ...filtros }),
    });
  }

  /** Una reserva por su localizador, con cliente y cobros; null si no existe. */
  reserva(localizador: string): Observable<ReservaRecepcion | null> {
    return this.buscarReservas({ localizador }).pipe(
      map(
        (reservas) =>
          reservas.find((r) => r.reserva.localizador.toUpperCase() === localizador.toUpperCase()) ??
          null,
      ),
    );
  }

  crearReserva(peticion: PeticionReservaRecepcion): Observable<ReservaCreada> {
    return this.http.post<ReservaCreada>(`${API_RECEPCION}/reservas`, peticion);
  }

  /** Cambia las fechas sin límite de 48 h; con `simular` solo calcula la diferencia. */
  modificarReserva(
    localizador: string,
    fechas: PeticionFechas,
    simular = false,
  ): Observable<ResultadoModificacion> {
    return this.http.patch<ResultadoModificacion>(
      `${API_RECEPCION}/reservas/${encodeURIComponent(localizador)}`,
      fechas,
      { params: parametros({ simular: simular || undefined }) },
    );
  }

  cancelarReserva(localizador: string, motivo?: string): Observable<Reserva> {
    return this.http.post<Reserva>(
      `${API_RECEPCION}/reservas/${encodeURIComponent(localizador)}/cancelar`,
      motivo ? { motivo } : {},
    );
  }

  /** Registra un cobro en el hotel; sin importe, cobra todo lo pendiente. */
  registrarCobro(localizador: string, importe?: number): Observable<Cobro> {
    return this.http.post<Cobro>(
      `${API_RECEPCION}/reservas/${encodeURIComponent(localizador)}/pagos`,
      importe === undefined ? {} : { importe },
    );
  }

  clientes(buscar?: string): Observable<ClienteRecepcion[]> {
    return this.http.get<ClienteRecepcion[]>(`${API_RECEPCION}/clientes`, {
      params: parametros({ buscar }),
    });
  }

  clientesAlojados(fecha?: string): Observable<ClienteAlojado[]> {
    return this.http.get<ClienteAlojado[]>(`${API_RECEPCION}/clientes/alojados`, {
      params: parametros({ fecha }),
    });
  }

  pagosPendientes(): Observable<ReservaRecepcion[]> {
    return this.http.get<ReservaRecepcion[]>(`${API_RECEPCION}/pagos/pendientes`);
  }

  crearBloqueo(peticion: PeticionBloqueo): Observable<Bloqueo> {
    return this.http.post<Bloqueo>(`${API_RECEPCION}/bloqueos`, peticion);
  }

  desbloquear(id: number): Observable<void> {
    return this.http.delete<void>(`${API_RECEPCION}/bloqueos/${id}`);
  }
}
