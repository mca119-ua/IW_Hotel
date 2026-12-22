/** Tipo de espacio que se busca en la portada. */
export type ModoBusqueda = 'habitacion' | 'sala';

/** Búsqueda de habitaciones: estancia de varias noches. */
export interface BusquedaHabitacion {
  modo: 'habitacion';
  entrada: string;
  salida: string;
  huespedes: number;
}

/** Búsqueda de salas: una fecha, una franja horaria o el día completo. */
export interface BusquedaSala {
  modo: 'sala';
  fecha: string;
  horaInicio: string | null;
  horaFin: string | null;
  diaCompleto: boolean;
  asistentes: number;
}

/** Datos que emite el buscador al pulsar «Buscar disponibilidad». */
export type BusquedaDisponibilidad = BusquedaHabitacion | BusquedaSala;

/** Parámetros de la URL de resultados (#24), listos para `router.navigate`. */
export function parametrosDeBusqueda(busqueda: BusquedaDisponibilidad): Record<string, string> {
  if (busqueda.modo === 'habitacion') {
    return {
      tipo: 'habitacion',
      entrada: busqueda.entrada,
      salida: busqueda.salida,
      huespedes: String(busqueda.huespedes),
    };
  }

  const parametros: Record<string, string> = {
    tipo: 'sala',
    fecha: busqueda.fecha,
    asistentes: String(busqueda.asistentes),
  };
  if (busqueda.diaCompleto) {
    parametros['diaCompleto'] = 'true';
  } else if (busqueda.horaInicio && busqueda.horaFin) {
    parametros['horaInicio'] = busqueda.horaInicio;
    parametros['horaFin'] = busqueda.horaFin;
  }
  return parametros;
}
