/**
 * Tipos de la API de reservas (docs/API.md, secciones 9 y 10). Los nombres
 * coinciden con los del backend. Las fechas y horas llegan en ISO 8601.
 */

export type EstadoReserva = 'PENDIENTE_PAGO' | 'CONFIRMADA' | 'CANCELADA';
export type OrigenReserva = 'WEB' | 'RECEPCION';
export type MetodoPago = 'TARJETA_TPVV' | 'EN_HOTEL';
export type EstadoPago = 'PENDIENTE' | 'PAGADO' | 'RECHAZADO' | 'REEMBOLSADO' | 'CANCELADO';
export type UnidadSuplemento = 'NOCHE' | 'PERSONA' | 'HORA';
export type TipoEspacio = 'HABITACION' | 'SALA';

/** Espacio reservado: la habitación asignada o la sala. */
export interface EspacioReservado {
  tipo: TipoEspacio;
  id: number;
  nombre: string;
  /** Solo habitaciones. */
  tipoHabitacionId: number | null;
  /** Solo habitaciones. */
  tipoHabitacion: string | null;
}

/** Suplemento elegido, con el precio congelado al reservar (RF-27). */
export interface LineaSuplemento {
  id: number;
  nombre: string;
  unidad: UnidadSuplemento;
  cantidad: number;
  precioUnitario: number;
  importe: number;
}

export interface PagoReserva {
  metodo: MetodoPago;
  estado: EstadoPago;
  importe: number;
  /** Sumas de todos los pagos de la reserva. */
  pagado: number;
  pendiente: number;
  devuelto: number;
  /** Lo que se está devolviendo a la tarjeta y el TPVV aún no ha completado. */
  enDevolucion: number;
  /** Hasta cuándo se puede pagar con tarjeta; solo en reservas PENDIENTE_PAGO. */
  caducaEn: string | null;
}

/** Reserva con su desglose de precio (IVA incluido) y el plazo de cancelación. */
export interface Reserva {
  localizador: string;
  estado: EstadoReserva;
  origen: OrigenReserva;
  espacio: EspacioReservado;
  /** Entrada (15:00) o inicio de la sala, con desfase horario. */
  inicio: string;
  /** Salida (12:00) o fin de la sala. */
  fin: string;
  noches: number | null;
  horas: number | null;
  diaCompleto: boolean | null;
  personas: number;
  precioEspacio: number;
  suplementos: LineaSuplemento[];
  total: number;
  pago: PagoReserva;
  cancelableHasta: string;
  sePuedeCancelar: boolean;
  creadaEn: string;
  modificadaEn: string | null;
  canceladaEn: string | null;
  motivoCancelacion: string | null;
}

/** Reservas del cliente separadas por estado (CU-16). */
export interface MisReservas {
  futuras: Reserva[];
  pasadas: Reserva[];
  canceladas: Reserva[];
}

/** Cuerpo de `POST /api/v1/reservas`. */
export interface PeticionReserva {
  /** Habitación: tipo que se reserva. */
  tipoHabitacionId?: number;
  /** Sala: sala que se reserva. */
  salaId?: number;
  entrada?: string;
  salida?: string;
  fecha?: string;
  horaInicio?: string;
  horaFin?: string;
  diaCompleto?: boolean;
  personas: number;
  /** Ids de los suplementos elegidos. */
  suplementos?: number[];
  /** Si no se indica, EN_HOTEL. */
  metodoPago?: MetodoPago;
}

/** Respuesta de `GET /api/v1/pagos/tarjeta`. */
export interface EstadoPagoTarjeta {
  disponible: boolean;
  simulado: boolean;
  minutosParaPagar: number;
}

/** Tarjeta de prueba elegida: nunca se piden datos de una tarjeta real (RF-23). */
export type TarjetaPrueba = 'ACEPTADA' | 'RECHAZADA';

/** Cuerpo de `PATCH /api/v1/mis-reservas/{localizador}`. */
export interface PeticionFechas {
  entrada?: string;
  salida?: string;
  fecha?: string;
  horaInicio?: string;
  horaFin?: string;
  diaCompleto?: boolean;
}

/** Resultado de cambiar las fechas (con `simular=true` no se guarda). */
export interface ResultadoModificacion {
  reserva: Reserva | null;
  aplicada: boolean;
  totalAnterior: number;
  totalNuevo: number;
  diferencia: number;
  /** Lo cobrado de más que se devuelve; 0 si no se había pagado. */
  aDevolver: number;
  /** Lo que queda por pagar con las fechas nuevas. */
  pendiente: number;
  inicio: string;
  fin: string;
  espacio: string;
}
