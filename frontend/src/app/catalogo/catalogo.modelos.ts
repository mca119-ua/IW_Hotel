/**
 * Tipos de la API pública del catálogo (RF-12, RF-29). Los nombres de los campos
 * coinciden con los que devuelve el backend (camelCase, ver docs/API.md).
 */

/** Temporada del año a la que pertenece una fecha. */
export type NivelTemporada = 'BAJA' | 'MEDIA' | 'ALTA';

/** A qué tipo de espacio se aplica un suplemento. */
export type Ambito = 'HABITACION' | 'SALA';

/** Unidad con la que se cobra un suplemento. */
export type Unidad = 'NOCHE' | 'PERSONA' | 'HORA';

/** Quién puede usar una instalación del escaparate. */
export type AccesoInstalacion = 'PUBLICO' | 'SOLO_ALOJADOS';

/** Precio en cada temporada, IVA incluido. */
export interface Tarifas {
  baja: number;
  media: number;
  alta: number;
}

/** Tipo de habitación. El cliente reserva un tipo, no una habitación concreta. */
export interface TipoHabitacion {
  id: number;
  nombre: string;
  descripcion: string;
  tarifas: Tarifas;
}

/** Foto de una habitación, sala o instalación. */
export interface Foto {
  id: number;
  /** Dirección relativa al servidor del hotel. */
  url: string;
  tipo: string | null;
  tamanoBytes: number | null;
  orden: number;
  principal: boolean;
}

/** Habitación concreta; su precio es el de su tipo. */
export interface Habitacion {
  id: number;
  numero: number;
  planta: number;
  tipo: TipoHabitacion;
  plazas: number;
  vistas: string;
  superficieM2: number;
  activa: boolean;
  fotos: Foto[];
}

/** Servicio adicional de una habitación o de una sala (O-2). */
export interface Suplemento {
  id: number;
  ambito: Ambito;
  nombre: string;
  precio: number;
  unidad: Unidad;
}

/** Sala de conferencias reservable por horas o por día completo. */
export interface Sala {
  id: number;
  nombre: string;
  aforo: number;
  descripcion: string;
  superficieM2: number;
  activa: boolean;
  equipamiento: string[];
  servicios: Suplemento[];
  tarifas: Tarifas;
  fotos: Foto[];
}

/** Periodo de fechas (ambas incluidas) de una temporada. */
export interface PeriodoTemporada {
  id: number;
  nivel: NivelTemporada;
  fechaInicio: string;
  fechaFin: string;
}

/** Temporada con los periodos que abarca. */
export interface Temporada {
  id: number;
  nivel: NivelTemporada;
  nombre: string;
  periodos: PeriodoTemporada[];
}

/** Precio de un tipo de habitación o de una sala en una temporada. */
export interface Tarifa {
  id: number;
  temporadaId: number;
  temporada: NivelTemporada;
  tipoHabitacionId: number | null;
  salaId: number | null;
  precio: number;
  unidad: Unidad;
}

/** Zona del hotel que se muestra en el escaparate (RF-29). */
export interface Instalacion {
  id: number;
  nombre: string;
  descripcion: string;
  horario: string;
  acceso: AccesoInstalacion;
  orden: number;
  activa: boolean;
  fotos: Foto[];
}

/** Precio de una noche de la estancia, según la temporada de esa fecha. */
export interface PrecioDia {
  fecha: string;
  temporada: NivelTemporada;
  precio: number;
}

/** Un tipo de habitación con habitaciones libres para la estancia. */
export interface OpcionHabitacion {
  tipo: TipoHabitacion;
  plazas: number;
  vistas: string;
  superficieM2: number;
  habitacionesDisponibles: number;
  precioTotal: number;
  precioMedioNoche: number;
  desglose: PrecioDia[];
  foto: string | null;
}

/** Resultado de la búsqueda de habitaciones libres. */
export interface DisponibilidadHabitaciones {
  entrada: string;
  salida: string;
  noches: number;
  huespedes: number;
  resultados: OpcionHabitacion[];
}

/** Una sala libre con su precio para la franja pedida. */
export interface OpcionSala {
  sala: Sala;
  temporada: NivelTemporada;
  precioHora: number;
  precioTotal: number;
}

/** Resultado de la búsqueda de salas libres. */
export interface DisponibilidadSalas {
  fecha: string;
  horaInicio: string | null;
  horaFin: string | null;
  diaCompleto: boolean;
  horasFacturadas: number;
  asistentes: number;
  resultados: OpcionSala[];
}

/** Error en formato RFC 9457 que devuelve la API. */
export interface ProblemaApi {
  type?: string;
  title?: string;
  status?: number;
  detail?: string;
  errores?: { campo: string; mensaje: string }[];
}

/** Filtros de `GET /habitaciones`. */
export interface FiltrosHabitacion {
  tipoId?: number;
  planta?: number;
  plazasMin?: number;
  vistas?: string;
}

/** Filtros de `GET /salas`. */
export interface FiltrosSala {
  aforoMin?: number;
  equipamiento?: string[];
}

/** Parámetros de `GET /disponibilidad/habitaciones`. */
export interface BusquedaHabitaciones {
  entrada: string;
  salida: string;
  huespedes?: number;
  tipoId?: number;
  vistas?: string;
  planta?: number;
  precioMax?: number;
}

/** Parámetros de `GET /disponibilidad/salas`. */
export interface BusquedaSalas {
  fecha: string;
  horaInicio?: string;
  horaFin?: string;
  diaCompleto?: boolean;
  asistentes?: number;
  equipamiento?: string[];
}
