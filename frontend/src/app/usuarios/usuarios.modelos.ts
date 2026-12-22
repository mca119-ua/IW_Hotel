import { EstadoUsuario, Rol } from '../seguridad/auth.modelos';

/** Cuenta tal como la devuelve `GET /usuarios` (docs/API.md, apartado 10d). Sin contraseña ni enlaces. */
export interface Usuario {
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
  rol: Rol;
  estado: EstadoUsuario;
  /** Si ha usado un enlace enviado a ese correo. */
  emailConfirmado: boolean;
  /** Su titular eliminó la cuenta (RF-34): ya no tiene datos y no se puede modificar ni activar. */
  eliminado: boolean;
  creadoEn: string;
}

/**
 * Alta o cambios. En un cambio, los opcionales a null no se tocan y `''` los borra; la fecha de
 * nacimiento solo se puede cambiar, no borrar.
 */
export interface PeticionUsuario {
  nombre: string;
  apellidos: string;
  email: string;
  rol: Rol;
  telefono: string | null;
  fechaNacimiento: string | null;
  nacionalidad: string | null;
  paisResidencia: string | null;
  codigoPostal: string | null;
  ciudad: string | null;
}

/** Filtros de `GET /usuarios`; los vacíos no se aplican. */
export interface FiltroUsuarios {
  rol?: Rol;
  estado?: EstadoUsuario;
  buscar?: string;
}
