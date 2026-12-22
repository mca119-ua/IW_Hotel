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
  Foto,
  Habitacion,
  Instalacion,
  PeriodoTemporada,
  PeticionFoto,
  PeticionHabitacion,
  PeticionInstalacion,
  PeticionPeriodo,
  PeticionSala,
  PeticionSuplemento,
  PeticionTipoHabitacion,
  ResultadoBaja,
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

  // --- Mantenimiento (solo WEBMASTER, con token; CU-11) ---

  crearHabitacion(peticion: PeticionHabitacion): Observable<Habitacion> {
    return this.http.post<Habitacion>(`${API_CATALOGO}/habitaciones`, peticion);
  }

  actualizarHabitacion(id: number, peticion: PeticionHabitacion): Observable<Habitacion> {
    return this.http.put<Habitacion>(`${API_CATALOGO}/habitaciones/${id}`, peticion);
  }

  /** null si se ha borrado (204); un resultado si tenía reservas o bloqueos y se desactiva (RF-28). */
  bajaHabitacion(id: number): Observable<ResultadoBaja | null> {
    return this.http.delete<ResultadoBaja | null>(`${API_CATALOGO}/habitaciones/${id}`);
  }

  crearTipoHabitacion(peticion: PeticionTipoHabitacion): Observable<TipoHabitacion> {
    return this.http.post<TipoHabitacion>(`${API_CATALOGO}/tipos-habitacion`, peticion);
  }

  actualizarTipoHabitacion(
    id: number,
    peticion: PeticionTipoHabitacion,
  ): Observable<TipoHabitacion> {
    return this.http.put<TipoHabitacion>(`${API_CATALOGO}/tipos-habitacion/${id}`, peticion);
  }

  /** 409 si aún hay habitaciones de ese tipo. */
  borrarTipoHabitacion(id: number): Observable<void> {
    return this.http.delete<void>(`${API_CATALOGO}/tipos-habitacion/${id}`);
  }

  /** Cambiar una tarifa no modifica las reservas ya hechas (RF-27). */
  cambiarTarifasTipo(id: number, tarifas: Tarifas): Observable<Tarifas> {
    return this.http.put<Tarifas>(`${API_CATALOGO}/tipos-habitacion/${id}/tarifas`, tarifas);
  }

  crearSala(peticion: PeticionSala): Observable<Sala> {
    return this.http.post<Sala>(`${API_CATALOGO}/salas`, peticion);
  }

  actualizarSala(id: number, peticion: PeticionSala): Observable<Sala> {
    return this.http.put<Sala>(`${API_CATALOGO}/salas/${id}`, peticion);
  }

  /** null si se ha borrado (204); un resultado si se desactiva por tener reservas o bloqueos. */
  bajaSala(id: number): Observable<ResultadoBaja | null> {
    return this.http.delete<ResultadoBaja | null>(`${API_CATALOGO}/salas/${id}`);
  }

  cambiarTarifasSala(id: number, tarifas: Tarifas): Observable<Tarifas> {
    return this.http.put<Tarifas>(`${API_CATALOGO}/salas/${id}/tarifas`, tarifas);
  }

  crearPeriodo(peticion: PeticionPeriodo): Observable<PeriodoTemporada> {
    return this.http.post<PeriodoTemporada>(`${API_CATALOGO}/temporadas/periodos`, peticion);
  }

  actualizarPeriodo(id: number, peticion: PeticionPeriodo): Observable<PeriodoTemporada> {
    return this.http.put<PeriodoTemporada>(`${API_CATALOGO}/temporadas/periodos/${id}`, peticion);
  }

  borrarPeriodo(id: number): Observable<void> {
    return this.http.delete<void>(`${API_CATALOGO}/temporadas/periodos/${id}`);
  }

  // --- Suplementos (CU-11; RF-08, RF-41) ---

  crearSuplemento(peticion: PeticionSuplemento): Observable<Suplemento> {
    return this.http.post<Suplemento>(`${API_CATALOGO}/suplementos`, peticion);
  }

  actualizarSuplemento(id: number, peticion: PeticionSuplemento): Observable<Suplemento> {
    return this.http.put<Suplemento>(`${API_CATALOGO}/suplementos/${id}`, peticion);
  }

  /** 409 si ya se ha usado en alguna reserva. */
  borrarSuplemento(id: number): Observable<void> {
    return this.http.delete<void>(`${API_CATALOGO}/suplementos/${id}`);
  }

  // --- Instalaciones (CU-11; RF-29) ---

  crearInstalacion(peticion: PeticionInstalacion): Observable<Instalacion> {
    return this.http.post<Instalacion>(`${API_CATALOGO}/instalaciones`, peticion);
  }

  actualizarInstalacion(id: number, peticion: PeticionInstalacion): Observable<Instalacion> {
    return this.http.put<Instalacion>(`${API_CATALOGO}/instalaciones/${id}`, peticion);
  }

  // --- Fotos (CU-11; O-1): solo WEBMASTER para subir, editar o borrar ---

  fotosEspacio(espacioId: number): Observable<Foto[]> {
    return this.http.get<Foto[]>(`${API_CATALOGO}/espacios/${espacioId}/fotos`);
  }

  fotosInstalacion(instalacionId: number): Observable<Foto[]> {
    return this.http.get<Foto[]>(`${API_CATALOGO}/instalaciones/${instalacionId}/fotos`);
  }

  subirFotoEspacio(espacioId: number, fichero: File, datos: PeticionFoto = {}): Observable<Foto> {
    return this.http.post<Foto>(
      `${API_CATALOGO}/espacios/${espacioId}/fotos`,
      this.cuerpoFoto(fichero),
      { params: parametros({ orden: datos.orden ?? undefined, principal: datos.principal }) },
    );
  }

  subirFotoInstalacion(
    instalacionId: number,
    fichero: File,
    datos: PeticionFoto = {},
  ): Observable<Foto> {
    return this.http.post<Foto>(
      `${API_CATALOGO}/instalaciones/${instalacionId}/fotos`,
      this.cuerpoFoto(fichero),
      { params: parametros({ orden: datos.orden ?? undefined, principal: datos.principal }) },
    );
  }

  actualizarFoto(id: number, peticion: PeticionFoto): Observable<Foto> {
    return this.http.put<Foto>(`${API_CATALOGO}/fotos/${id}`, peticion);
  }

  borrarFoto(id: number): Observable<void> {
    return this.http.delete<void>(`${API_CATALOGO}/fotos/${id}`);
  }

  /** Multipart con el fichero en el campo `fichero` (el tipo y tamaño los valida la API). */
  private cuerpoFoto(fichero: File): FormData {
    const cuerpo = new FormData();
    cuerpo.append('fichero', fichero);
    return cuerpo;
  }
}
