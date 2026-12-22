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
export type MotivoAcceso = 'cierre' | 'inactividad' | 'caducada' | 'contrasena-cambiada';

export type TipoToken = 'ACTIVACION' | 'RECUPERACION';

/** Información de un enlace de un solo uso todavía vigente (POST /api/v1/auth/enlace). */
export interface EnlaceInfo {
  tipo: TipoToken;
  nombre: string;
  email: string;
  caducaEn: string;
}

/** Datos del formulario de registro de cliente (CU-02, RF-21, RNF-08). */
export interface RegistroPeticion {
  nombre: string;
  apellidos: string;
  fechaNacimiento: string;
  nacionalidad: string;
  email: string;
  telefono: string;
  paisResidencia: string;
  codigoPostal: string;
  ciudad: string;
  privacidad: boolean;
  aceptaBoletin: boolean;
}

/** Respuesta neutra que no revela si un correo tiene cuenta (RNF-07). */
export interface MensajeRespuesta {
  mensaje: string;
}

/** Respuesta del registro: igual tanto si el correo ya tenía cuenta como si no (RNF-07). */
export interface RegistroRespuesta extends MensajeRespuesta {
  /** De un solo uso, para saber si la cuenta se ha activado y canjearlo por la sesión (RF-39, RF-42). */
  identificador: string;
}

/** Error de validación en un campo concreto (RFC 9457, RNF-09). */
export interface CampoError {
  campo: string;
  mensaje: string;
}

/** Estructura de error devuelta por la API en formato Problem Details. */
export interface ProblemaApi {
  title?: string;
  detail?: string;
  errores?: CampoError[];
}
