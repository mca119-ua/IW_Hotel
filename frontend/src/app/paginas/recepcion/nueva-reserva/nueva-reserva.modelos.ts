import { OpcionHabitacion, OpcionSala, Suplemento } from '../../../catalogo/catalogo.modelos';
import {
  BusquedaHabitacion,
  BusquedaSala,
} from '../../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad.modelos';
import {
  DatosClienteRecepcion,
  PeticionReservaRecepcion,
} from '../../../recepcion/recepcion.modelos';

/** Espacio elegido en el paso 1, con las fechas y el precio que dio la disponibilidad. */
export type Seleccion =
  | { modo: 'habitacion'; busqueda: BusquedaHabitacion; noches: number; opcion: OpcionHabitacion }
  | { modo: 'sala'; busqueda: BusquedaSala; horas: number; opcion: OpcionSala };

/** Precio del espacio sin suplementos. */
export function precioEspacio(seleccion: Seleccion): number {
  return seleccion.opcion.precioTotal;
}

/** Personas de la reserva: huéspedes (habitación) o asistentes (sala). */
export function personas(seleccion: Seleccion): number {
  return seleccion.modo === 'habitacion'
    ? seleccion.busqueda.huespedes
    : seleccion.busqueda.asistentes;
}

/** Veces que se cobra un suplemento: por noche, por persona o por hora (como en la reserva web). */
export function cantidadSuplemento(suplemento: Suplemento, seleccion: Seleccion): number {
  switch (suplemento.unidad) {
    case 'NOCHE':
      return seleccion.modo === 'habitacion' ? seleccion.noches : 1;
    case 'PERSONA':
      return personas(seleccion);
    case 'HORA':
      return seleccion.modo === 'sala' ? seleccion.horas : 1;
    default:
      return 1;
  }
}

export function importeSuplemento(suplemento: Suplemento, seleccion: Seleccion): number {
  return redondear(suplemento.precio * cantidadSuplemento(suplemento, seleccion));
}

/** Total estimado: espacio más suplementos elegidos (el definitivo lo calcula la API). */
export function totalEstimado(seleccion: Seleccion, suplementos: Suplemento[]): number {
  return redondear(
    precioEspacio(seleccion) +
      suplementos.reduce((suma, s) => suma + importeSuplemento(s, seleccion), 0),
  );
}

/** Cuerpo de `POST /recepcion/reservas`. */
export function peticionReserva(
  seleccion: Seleccion,
  cliente: DatosClienteRecepcion,
  suplementos: number[],
  enviarCorreo: boolean,
): PeticionReservaRecepcion {
  const comun = {
    personas: personas(seleccion),
    cliente,
    enviarCorreo,
    ...(suplementos.length > 0 ? { suplementos } : {}),
  };
  if (seleccion.modo === 'habitacion') {
    return {
      ...comun,
      tipoHabitacionId: seleccion.opcion.tipo.id,
      entrada: seleccion.busqueda.entrada,
      salida: seleccion.busqueda.salida,
    };
  }
  const busqueda = seleccion.busqueda;
  return {
    ...comun,
    salaId: seleccion.opcion.sala.id,
    fecha: busqueda.fecha,
    ...(busqueda.diaCompleto
      ? { diaCompleto: true }
      : { horaInicio: busqueda.horaInicio ?? undefined, horaFin: busqueda.horaFin ?? undefined }),
  };
}

export type ErroresCliente = Partial<Record<keyof DatosClienteRecepcion, string>>;

const CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;
const TELEFONO = /^\+?[0-9 ()-]{6,25}$/;

/** Datos mínimos del cliente nuevo (mockup 4: el resto lo completa al activar la cuenta). */
export function validarCliente(datos: DatosClienteRecepcion): ErroresCliente {
  const errores: ErroresCliente = {};
  if (!datos.nombre.trim()) {
    errores.nombre = 'Indica el nombre.';
  }
  if (!datos.apellidos.trim()) {
    errores.apellidos = 'Indica los apellidos.';
  }
  if (!CORREO.test(datos.email.trim())) {
    errores.email = 'Indica un correo válido: el cliente recibirá ahí el enlace de activación.';
  }
  const telefono = datos.telefono?.trim() ?? '';
  if (telefono && !TELEFONO.test(telefono)) {
    errores.telefono = 'No es un teléfono válido.';
  }
  return errores;
}

/** Si el texto buscado parece un correo, para proponerlo al dar de alta al cliente. */
export function pareceCorreo(texto: string): boolean {
  return CORREO.test(texto.trim());
}

function redondear(valor: number): number {
  return Math.round(valor * 100) / 100;
}
