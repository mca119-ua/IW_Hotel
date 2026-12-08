import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Ambito,
  BusquedaHabitaciones,
  BusquedaSalas,
  DisponibilidadHabitaciones,
  DisponibilidadSalas,
  FiltrosHabitacion,
  FiltrosSala,
  Habitacion,
  Instalacion,
  PeriodoTemporada,
  Sala,
  Suplemento,
  Tarifa,
  Tarifas,
  Temporada,
  TipoHabitacion,
} from './catalogo.modelos';

/** Base de la API pública. En desarrollo la resuelve el proxy `/api` (proxy.conf.json). */
export const API_CATALOGO = '/api/v1';

type ValorParametro = string | number | boolean | string[] | null | undefined;

/**
 * Construye los parámetros de consulta de una petición: omite los valores vacíos
 * y repite el parámetro por cada elemento de un array (`?equipamiento=A&equipamiento=B`).
 */
export function parametros(valores: Record<string, ValorParametro>): HttpParams {
  let params = new HttpParams();
  for (const [clave, valor] of Object.entries(valores)) {
    if (valor === null || valor === undefined || valor === '') {
      continue;
    }
    if (Array.isArray(valor)) {
      for (const item of valor) {
        if (item !== '') {
          params = params.append(clave, item);
        }
      }
    } else {
      params = params.set(clave, String(valor));
    }
  }
  return params;
}

/**
 * Consultas públicas del catálogo (CU-01, CU-04; RF-12): tipos de habitación,
 * habitaciones, salas, suplementos, temporadas, tarifas, instalaciones y
 * disponibilidad. Todas se pueden llamar sin token.
 */
@Injectable({ providedIn: 'root' })
export class CatalogoService {
  private readonly http = inject(HttpClient);

  // --- Tipos de habitación ---

  tiposHabitacion(): Observable<TipoHabitacion[]> {
    return this.http.get<TipoHabitacion[]>(`${API_CATALOGO}/tipos-habitacion`);
  }

  tipoHabitacion(id: number): Observable<TipoHabitacion> {
    return this.http.get<TipoHabitacion>(`${API_CATALOGO}/tipos-habitacion/${id}`);
  }

  tarifasTipoHabitacion(id: number): Observable<Tarifas> {
    return this.http.get<Tarifas>(`${API_CATALOGO}/tipos-habitacion/${id}/tarifas`);
  }

  // --- Habitaciones ---

  habitaciones(filtros: FiltrosHabitacion = {}): Observable<Habitacion[]> {
    return this.http.get<Habitacion[]>(`${API_CATALOGO}/habitaciones`, {
      params: parametros({ ...filtros }),
    });
  }

  habitacion(id: number): Observable<Habitacion> {
    return this.http.get<Habitacion>(`${API_CATALOGO}/habitaciones/${id}`);
  }

  // --- Salas ---

  salas(filtros: FiltrosSala = {}): Observable<Sala[]> {
    return this.http.get<Sala[]>(`${API_CATALOGO}/salas`, { params: parametros({ ...filtros }) });
  }

  sala(id: number): Observable<Sala> {
    return this.http.get<Sala>(`${API_CATALOGO}/salas/${id}`);
  }

  tarifasSala(id: number): Observable<Tarifas> {
    return this.http.get<Tarifas>(`${API_CATALOGO}/salas/${id}/tarifas`);
  }

  // --- Suplementos y temporadas ---

  suplementos(ambito?: Ambito): Observable<Suplemento[]> {
    return this.http.get<Suplemento[]>(`${API_CATALOGO}/suplementos`, {
      params: parametros({ ambito }),
    });
  }

  temporadas(): Observable<Temporada[]> {
    return this.http.get<Temporada[]>(`${API_CATALOGO}/temporadas`);
  }

  periodos(desde?: string, hasta?: string): Observable<PeriodoTemporada[]> {
    return this.http.get<PeriodoTemporada[]>(`${API_CATALOGO}/temporadas/periodos`, {
      params: parametros({ desde, hasta }),
    });
  }

  tarifas(): Observable<Tarifa[]> {
    return this.http.get<Tarifa[]>(`${API_CATALOGO}/tarifas`);
  }

  // --- Instalaciones ---

  instalaciones(incluirOcultas = false): Observable<Instalacion[]> {
    return this.http.get<Instalacion[]>(`${API_CATALOGO}/instalaciones`, {
      params: parametros({ incluirOcultas: incluirOcultas || undefined }),
    });
  }

  instalacion(id: number): Observable<Instalacion> {
    return this.http.get<Instalacion>(`${API_CATALOGO}/instalaciones/${id}`);
  }

  // --- Disponibilidad ---

  disponibilidadHabitaciones(
    busqueda: BusquedaHabitaciones,
  ): Observable<DisponibilidadHabitaciones> {
    return this.http.get<DisponibilidadHabitaciones>(
      `${API_CATALOGO}/disponibilidad/habitaciones`,
      { params: parametros({ ...busqueda }) },
    );
  }

  disponibilidadSalas(busqueda: BusquedaSalas): Observable<DisponibilidadSalas> {
    return this.http.get<DisponibilidadSalas>(`${API_CATALOGO}/disponibilidad/salas`, {
      params: parametros({ ...busqueda }),
    });
  }
}
