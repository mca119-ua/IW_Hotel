/** Tipos de la API del área de cliente (docs/API.md, sección 10). */

import { Rol } from '../seguridad/auth.modelos';

/** Datos personales del usuario de la sesión (RF-31). */
export interface Perfil {
  id: number;
  nombre: string;
  apellidos: string;
  email: string;
  telefono: string | null;
  fechaNacimiento: string | null;
  nacionalidad: string | null;
  paisResidencia: string | null;
  codigoPostal: string | null;
  ciudad: string | null;
  /** Recibir ofertas y novedades (RF-32); desactivado por defecto. */
  aceptaBoletin: boolean;
  rol: Rol;
  creadoEn: string;
}

/**
 * Cambios del perfil: solo se modifican los campos enviados. Para borrar un
 * dato opcional se envía vacío (""). El correo no se cambia aquí.
 */
export interface PeticionPerfil {
  nombre?: string;
  apellidos?: string;
  telefono?: string;
  fechaNacimiento?: string | null;
  nacionalidad?: string;
  paisResidencia?: string;
  codigoPostal?: string;
  ciudad?: string;
  aceptaBoletin?: boolean;
}

/** Sesión abierta del usuario (RF-31). */
export interface SesionAbierta {
  id: number;
  /** Navegador y sistema. */
  dispositivo: string;
  recordar: boolean;
  creadaEn: string;
  ultimaActividad: string;
  caducaEn: string;
  /** Si es la sesión desde la que se hace la petición. */
  actual: boolean;
}
