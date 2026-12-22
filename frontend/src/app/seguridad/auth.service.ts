import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Observable, catchError, map, of, tap } from 'rxjs';
import {
  EnlaceInfo,
  MensajeRespuesta,
  RegistroPeticion,
  RegistroRespuesta,
  Rol,
  SesionGuardada,
  TokenRespuesta,
  UsuarioActual,
} from './auth.modelos';

/** Clave con la que se guarda la sesión en el navegador. */
export const CLAVE_SESION = 'hotel-imperial.sesion';

export const API_TOKEN = '/api/v1/auth/token';
export const API_LOGOUT = '/api/v1/auth/logout';
export const API_REGISTRO = '/api/v1/auth/registro';
export const API_ACTIVACION_REENVIAR = '/api/v1/auth/activacion/reenviar';
export const API_ACTIVACION_ESTADO = '/api/v1/auth/activacion/estado';
export const API_ACTIVACION_SESION = '/api/v1/auth/activacion/sesion';
export const API_ENLACE = '/api/v1/auth/enlace';
export const API_ACTIVAR = '/api/v1/auth/activar';
export const API_RECUPERAR = '/api/v1/auth/recuperar';
export const API_NUEVA_CONTRASENA = '/api/v1/auth/nueva-contrasena';

/** Cada rol tiene los permisos de los anteriores (RNF-02): CLIENTE < RECEPCION < WEBMASTER. */
const NIVEL: Record<Rol, number> = { CLIENTE: 1, RECEPCION: 2, WEBMASTER: 3 };

/** Panel al que va cada rol al iniciar sesión (RF-13). */
const PANEL: Record<Rol, string> = {
  CLIENTE: '/mi-cuenta',
  RECEPCION: '/recepcion',
  WEBMASTER: '/admin',
};

/**
 * Sesión del usuario en la web. El token se guarda en localStorage si se marcó «Recordarme 30 días»
 * y en sessionStorage si no (se olvida al cerrar el navegador). Al recargar la página se recupera,
 * salvo que ya haya caducado.
 */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly estado = signal<SesionGuardada | null>(leerSesionGuardada());

  /** Usuario con la sesión iniciada, o null. */
  readonly usuario = computed(() => this.estado()?.usuario ?? null);
  readonly autenticado = computed(() => this.estado() !== null);
  /** Datos de la sesión (caducidad e inactividad máxima), para el aviso de inactividad (#21). */
  readonly sesion = computed(() => this.estado()?.sesion ?? null);

  /** Token para la cabecera Authorization, o null si no hay sesión o ya ha caducado. */
  token(): string | null {
    const actual = this.estado();
    if (actual && haCaducado(actual)) {
      this.olvidarSesion();
      return null;
    }
    return actual?.token ?? null;
  }

  /** Inicia sesión. Si las credenciales no son válidas, el observable falla con el 401 de la API. */
  iniciarSesion(email: string, password: string, recordar: boolean): Observable<UsuarioActual> {
    return this.http
      .post<TokenRespuesta>(API_TOKEN, { email: email.trim(), password, recordar })
      .pipe(map((r) => this.abrir(r)));
  }

  /** Registra un cliente nuevo y solicita el envío del enlace de activación (CU-02, RF-21). */
  registrar(datos: RegistroPeticion): Observable<RegistroRespuesta> {
    return this.http.post<RegistroRespuesta>(API_REGISTRO, {
      ...datos,
      nombre: datos.nombre.trim(),
      apellidos: datos.apellidos.trim(),
      nacionalidad: datos.nacionalidad.trim(),
      email: datos.email.trim(),
      telefono: datos.telefono.trim(),
      paisResidencia: datos.paisResidencia.trim(),
      codigoPostal: datos.codigoPostal.trim(),
      ciudad: datos.ciudad.trim(),
    });
  }

  /** Solicita el reenvío del enlace de activación para una cuenta pendiente (CU-17). */
  reenviarActivacion(email: string): Observable<MensajeRespuesta> {
    return this.http.post<MensajeRespuesta>(API_ACTIVACION_REENVIAR, { email: email.trim() });
  }

  /** Si ya se ha activado la cuenta de un registro, aunque sea desde otro dispositivo (RF-42). */
  cuentaActivada(identificador: string): Observable<boolean> {
    return this.http
      .post<{ activada: boolean }>(API_ACTIVACION_ESTADO, { identificador })
      .pipe(map((r) => r.activada));
  }

  /** Inicia sesión con la cuenta recién activada sin volver a pedir la contraseña (RF-39). */
  entrarTrasActivar(identificador: string): Observable<UsuarioActual> {
    return this.http
      .post<TokenRespuesta>(API_ACTIVACION_SESION, { identificador })
      .pipe(map((r) => this.abrir(r)));
  }

  /** Comprueba si un enlace de un solo uso sigue vigente antes de pedir la contraseña. */
  comprobarEnlace(token: string): Observable<EnlaceInfo> {
    return this.http.post<EnlaceInfo>(API_ENLACE, { token: token.trim() });
  }

  /** Activa una cuenta eligiendo la contraseña desde un enlace de activación (CU-17). */
  activarCuenta(token: string, password: string): Observable<void> {
    return this.http.post<void>(API_ACTIVAR, { token: token.trim(), password });
  }

  /** Solicita un enlace de recuperación de contraseña (respuesta neutra, RNF-07). */
  solicitarRecuperacion(email: string): Observable<MensajeRespuesta> {
    return this.http.post<MensajeRespuesta>(API_RECUPERAR, { email: email.trim() });
  }

  /** Guarda una contraseña nueva desde un enlace de recuperación y cierra las sesiones abiertas. */
  restablecerContrasena(token: string, password: string): Observable<void> {
    return this.http
      .post<void>(API_NUEVA_CONTRASENA, { token: token.trim(), password })
      .pipe(tap(() => this.olvidarSesion()));
  }

  /** Cierra la sesión en el servidor y en el navegador. Si el servidor falla, se olvida igualmente. */
  cerrarSesion(): Observable<void> {
    if (!this.estado()) {
      return of(undefined);
    }
    return this.http.post<void>(API_LOGOUT, null).pipe(
      catchError(() => of(undefined)),
      map(() => undefined),
      tap(() => this.olvidarSesion()),
    );
  }

  /** Olvida la sesión sin avisar al servidor (p. ej. cuando la API responde 401). */
  olvidarSesion(): void {
    localStorage.removeItem(CLAVE_SESION);
    sessionStorage.removeItem(CLAVE_SESION);
    this.estado.set(null);
  }

  /** Si el usuario tiene ese rol o uno superior (el webmaster puede todo, RNF-02). */
  tieneRol(rol: Rol): boolean {
    const usuario = this.usuario();
    return usuario !== null && NIVEL[usuario.rol] >= NIVEL[rol];
  }

  /** Panel de inicio del usuario según su rol. */
  panel(usuario: UsuarioActual | null = this.usuario()): string {
    return usuario ? PANEL[usuario.rol] : '/';
  }

  private abrir(r: TokenRespuesta): UsuarioActual {
    this.guardar({ token: r.accessToken, usuario: r.usuario, sesion: r.sesion });
    return r.usuario;
  }

  private guardar(sesion: SesionGuardada): void {
    this.olvidarSesion();
    const almacen = sesion.sesion.recordar ? localStorage : sessionStorage;
    almacen.setItem(CLAVE_SESION, JSON.stringify(sesion));
    this.estado.set(sesion);
  }
}

function haCaducado(sesion: SesionGuardada): boolean {
  return Date.parse(sesion.sesion.caducaEn) <= Date.now();
}

/** Recupera la sesión guardada al cargar la web, si existe, es válida y no ha caducado. */
function leerSesionGuardada(): SesionGuardada | null {
  for (const almacen of [sessionStorage, localStorage]) {
    const texto = almacen.getItem(CLAVE_SESION);
    if (!texto) {
      continue;
    }
    try {
      const sesion = JSON.parse(texto) as SesionGuardada;
      if (sesion?.token && sesion.usuario && sesion.sesion && !haCaducado(sesion)) {
        return sesion;
      }
    } catch {
      // Contenido no válido: se descarta
    }
    almacen.removeItem(CLAVE_SESION);
  }
  return null;
}
