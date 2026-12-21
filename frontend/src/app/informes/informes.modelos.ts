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
