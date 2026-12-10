/**
 * Tipos de la API de recepción (docs/API.md, sección 10b). Los nombres coinciden con los del
 * backend (paquete es.ua.iw.hotel.recepcion.dto).
 */
import { EstadoUsuario } from '../seguridad/auth.modelos';
import {
  EstadoPago,
  EstadoReserva,
  MetodoPago,
  Reserva,
  TipoEspacio,
} from '../reservas/reservas.modelos';

/** Datos básicos de un usuario (cliente o empleado que creó la reserva). */
export interface ResumenUsuario {
  id: number;
  nombre: string;
  apellidos: string;
  email: string;
  telefono: string | null;
  estado: EstadoUsuario;
}

/** Reserva con su cliente, quién la creó y el estado del cobro. */
export interface ReservaRecepcion {
  reserva: Reserva;
  cliente: ResumenUsuario;
  creadaPor: ResumenUsuario | null;
  importePagado: number;
  importePendiente: number;
}

/** Espacio bloqueado en un periodo (RF-07). */
export interface Bloqueo {
  id: number;
  espacioId: number;
  tipoEspacio: TipoEspacio;
  nombreEspacio: string;
  desde: string;
  hasta: string;
  motivo: string;
  creadoPorId: number | null;
  creadoPorNombre: string | null;
  creadoEn: string;
  liberadoEn: string | null;
}

export interface OcupacionDia {
  habitacionesTotales: number;
  habitacionesOcupadas: number;
  habitacionesBloqueadas: number;
  salasTotales: number;
  salasOcupadas: number;
  salasBloqueadas: number;
}

/** Panel del día (CU-21, RF-13). */
export interface PanelDia {
  fecha: string;
  llegadas: ReservaRecepcion[];
  salidas: ReservaRecepcion[];
  ocupacion: OcupacionDia;
  bloqueos: Bloqueo[];
}

/** Cliente del directorio de recepción. */
export interface ClienteRecepcion {
  id: number;
  nombre: string;
  apellidos: string;
  email: string;
  telefono: string | null;
  nacionalidad: string | null;
  ciudad: string | null;
  paisResidencia: string | null;
  estado: EstadoUsuario;
  emailConfirmado: boolean;
  totalReservas: number;
  importePendiente: number;
}

/** Cliente alojado hoy con sus reservas en curso (CU-22). */
export interface ClienteAlojado {
  cliente: ResumenUsuario;
  reservasActivas: ReservaRecepcion[];
  importePendienteTotal: number;
}

/** Cobro registrado en el hotel (RF-37). */
export interface Cobro {
  pagoId: number;
  localizador: string;
  metodo: MetodoPago;
  estado: EstadoPago;
  importe: number;
  fecha: string;
  totalReserva: number;
  totalPagado: number;
  importePendiente: number;
}

/** Filtros de `GET /recepcion/reservas`. */
export interface FiltrosReservas {
  localizador?: string;
  cliente?: string;
  telefono?: string;
  estado?: EstadoReserva;
  entrada?: string;
  tipo?: TipoEspacio;
}

/** Datos del cliente al reservar desde recepción: se reutiliza su cuenta si ya existe. */
export interface DatosClienteRecepcion {
  nombre: string;
  apellidos: string;
  email: string;
  telefono?: string;
}

/** Cuerpo de `POST /recepcion/reservas`. */
export interface PeticionReservaRecepcion {
  tipoHabitacionId?: number;
  salaId?: number;
  entrada?: string;
  salida?: string;
  fecha?: string;
  horaInicio?: string;
  horaFin?: string;
  diaCompleto?: boolean;
  personas: number;
  suplementos?: number[];
  cliente: DatosClienteRecepcion;
  enviarCorreo: boolean;
}

/** Respuesta de `POST /recepcion/reservas`. */
export interface ReservaCreada {
  reserva: Reserva;
  cliente: ResumenUsuario;
  creadaPor: ResumenUsuario;
  clienteNuevo: boolean;
}

/** Cuerpo de `POST /recepcion/bloqueos`. */
export interface PeticionBloqueo {
  espacioId: number;
  desde: string;
  hasta: string;
  motivo: string;
}

/** Reserva que impide bloquear un espacio (`409` con `reservasAfectadas`). */
export interface ReservaAfectada {
  localizador: string;
  estado: EstadoReserva;
  inicio: string;
  fin: string;
  cliente: string;
}
