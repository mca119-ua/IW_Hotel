/** Tipos de la API de autenticación (docs/API.md, sección «Autenticación y roles»). */

export type Rol = 'CLIENTE' | 'RECEPCION' | 'WEBMASTER';

export type EstadoUsuario = 'PENDIENTE_ACTIVACION' | 'ACTIVO' | 'DESACTIVADO';

export interface UsuarioActual {
  id: number;
  nombre: string;
  apellidos: string;
  email: string;
  rol: Rol;
  estado: EstadoUsuario;
}

export interface SesionInfo {
  /** Se marcó «Recordarme 30 días». */
  recordar: boolean;
  /** Fecha ISO en la que caduca la sesión (y el token). */
  caducaEn: string;
  /** Segundos sin actividad tras los que el servidor cierra la sesión; nulo con «Recordarme». */
  inactividadMaximaSegundos: number | null;
}

export interface TokenRespuesta {
  accessToken: string;
  tokenType: 'Bearer';
  expiresIn: number;
  usuario: UsuarioActual;
  sesion: SesionInfo;
}

/** Lo que se guarda en el navegador mientras dura la sesión. */
export interface SesionGuardada {
  token: string;
  usuario: UsuarioActual;
  sesion: SesionInfo;
}

/** Por qué se llega a la página de inicio de sesión (parámetro «motivo»). */
export type MotivoAcceso = 'cierre' | 'inactividad' | 'caducada';
