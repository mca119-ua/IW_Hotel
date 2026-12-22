/** Tipos de la API de informes (docs/API.md, sección 10c). Los nombres coinciden con los del backend. */

/** Días AAAA-MM-DD, los dos incluidos. */
export interface RangoInforme {
  desde: string;
  hasta: string;
}

/** Indicadores del panel del webmaster (`GET /informes/resumen`). */
export interface ResumenInformes extends RangoInforme {
  /** Cobrado menos devuelto. */
  ingresos: number;
  /** Ocupación media de las habitaciones, en %. */
  ocupacion: number;
  nochesOcupadas: number;
  /** Sin contar las bloqueadas (RF-38). */
  nochesDisponibles: number;
  /** Hechas en el rango, incluidas las canceladas. */
  reservas: number;
  reservasCanceladas: number;
  /** Uso de las salas, en %. */
  usoSalas: number;
  horasSalas: number;
}

/** Detalle de la evolución de los informes: por día o por mes (`agrupacion`). */
export type Agrupacion = 'DIA' | 'MES';

export type TipoInforme = 'reservas' | 'ocupacion' | 'ingresos' | 'salas';

export type FormatoExportacion = 'csv' | 'pdf';

/** Base de los cuatro informes: rango consultado y qué se cuenta y cómo. */
interface InformeBase extends RangoInforme {
  explicacion: string;
}

export interface DesgloseReservas {
  /** Estado, origen o tipo de espacio. */
  nombre: string;
  total: number;
  /** Sobre el total de reservas, en %. */
  porcentaje: number;
}

export interface ReservasPeriodo {
  /** Día (AAAA-MM-DD) o mes (AAAA-MM). */
  periodo: string;
  total: number;
  web: number;
  recepcion: number;
  habitaciones: number;
  salas: number;
  canceladas: number;
}

/** `GET /informes/reservas`. */
export interface InformeReservas extends InformeBase {
  total: number;
  porEstado: DesgloseReservas[];
  porOrigen: DesgloseReservas[];
  porTipoEspacio: DesgloseReservas[];
  porPeriodo: ReservasPeriodo[];
}

/** Ocupación de un día, mes, tipo de habitación, planta o del total. */
export interface LineaOcupacion {
  nombre: string;
  nochesTotales: number;
  nochesBloqueadas: number;
  /** Totales menos bloqueadas (RF-38). */
  nochesDisponibles: number;
  nochesOcupadas: number;
  /** Ocupadas sobre disponibles, en %. */
  ocupacion: number;
}

/** `GET /informes/ocupacion`. */
export interface InformeOcupacion extends InformeBase {
  total: LineaOcupacion;
  /** Noche con más ocupación; null si ninguna habitación estuvo ocupada. */
  diaMaximo: LineaOcupacion | null;
  porPeriodo: LineaOcupacion[];
  porTipo: LineaOcupacion[];
  porPlanta: LineaOcupacion[];
}

export interface IngresosMes {
  /** AAAA-MM. */
  mes: string;
  cobrado: number;
  devuelto: number;
  neto: number;
  netoEnHotel: number;
  netoTarjeta: number;
  netoAnioAnterior: number;
}

export interface IngresosMetodo {
  metodo: string;
  cobrado: number;
  devuelto: number;
  neto: number;
}

/** `GET /informes/ingresos`. */
export interface InformeIngresos extends InformeBase {
  cobrado: number;
  devuelto: number;
  neto: number;
  /** Neto de las mismas fechas del año anterior. */
  netoAnioAnterior: number;
  /** Variación del neto en %; null si el año anterior no fue positivo. */
  variacion: number | null;
  porMes: IngresosMes[];
  porMetodo: IngresosMetodo[];
}

export interface LineaSala {
  nombre: string;
  reservas: number;
  horasReservadas: number;
  horasDisponibles: number;
  /** Uso de la jornada disponible, en %. */
  ocupacion: number;
  ingresos: number;
}

/** `GET /informes/salas`. */
export interface InformeSalas extends InformeBase {
  total: LineaSala;
  porSala: LineaSala[];
  porPeriodo: LineaSala[];
}

/** Fichero descargado y el nombre con que lo envía la API (`Content-Disposition`). */
export interface FicheroInforme {
  blob: Blob;
  nombre: string;
}
