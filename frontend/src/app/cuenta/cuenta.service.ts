import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { PeticionPerfil, Perfil, SesionAbierta } from './cuenta.modelos';

/** Base de la API. En desarrollo la resuelve el proxy `/api` (proxy.conf.json). */
export const API_CUENTA = '/api/v1';

/** Datos personales, ofertas, contraseña, sesiones y privacidad del usuario (CU-18, CU-19). */
@Injectable({ providedIn: 'root' })
export class CuentaService {
  private readonly http = inject(HttpClient);

  perfil(): Observable<Perfil> {
    return this.http.get<Perfil>(`${API_CUENTA}/perfil`);
  }

  /** Cambia solo los campos enviados. */
  actualizarPerfil(peticion: PeticionPerfil): Observable<Perfil> {
    return this.http.patch<Perfil>(`${API_CUENTA}/perfil`, peticion);
  }

  /** Envía al correo un enlace de un solo uso para elegir la contraseña. */
  pedirCambioContrasena(): Observable<void> {
    return this.http.post<void>(`${API_CUENTA}/perfil/cambio-contrasena`, null);
  }

  sesiones(): Observable<SesionAbierta[]> {
    return this.http.get<SesionAbierta[]>(`${API_CUENTA}/perfil/sesiones`);
  }

  cerrarSesion(id: number): Observable<void> {
    return this.http.delete<void>(`${API_CUENTA}/perfil/sesiones/${id}`);
  }

  /** Cierra todas las sesiones menos la actual. */
  cerrarOtrasSesiones(): Observable<void> {
    return this.http.delete<void>(`${API_CUENTA}/perfil/sesiones`);
  }

  /** Descarga los datos personales y todas las reservas en JSON (RF-33). */
  descargarDatos(): Observable<Blob> {
    return this.http.get(`${API_CUENTA}/perfil/datos`, { responseType: 'blob' });
  }

  /** Elimina la cuenta si no tiene reservas pendientes (RF-34). */
  eliminarCuenta(): Observable<void> {
    return this.http.delete<void>(`${API_CUENTA}/perfil`);
  }
}
