import { Sala } from '../catalogo/catalogo.modelos';
import { reservaDePrueba } from '../reservas/datos-prueba';
import { Reserva } from '../reservas/reservas.modelos';
import { Bloqueo, PanelDia, ReservaRecepcion, ResumenUsuario } from './recepcion.modelos';

/** Datos de prueba compartidos por las pruebas de recepción. */
export const LUCIA: ResumenUsuario = {
  id: 7,
  nombre: 'Lucía',
  apellidos: 'Martínez Soler',
  email: 'lucia.martinez@example.com',
  telefono: '+34 612 345 678',
  estado: 'ACTIVO',
};

export const MARIA: ResumenUsuario = {
  id: 3,
  nombre: 'María',
  apellidos: 'Gil',
  email: 'maria.gil@hotelimperial.example',
  telefono: null,
  estado: 'ACTIVO',
};

export function reservaRecepcion(
  reserva: Partial<Reserva> = {},
  parcial: Partial<ReservaRecepcion> = {},
): ReservaRecepcion {
  return {
    reserva: reservaDePrueba(reserva),
    cliente: LUCIA,
    creadaPor: null,
    importePagado: 0,
    importePendiente: 576,
    ...parcial,
  };
}

/** Reserva de la sala Poniente por horas. */
export function reservaSala(parcial: Partial<Reserva> = {}): Reserva {
  return reservaDePrueba({
    localizador: 'IMP-2612-SALA01',
    espacio: {
      tipo: 'SALA',
      id: 301,
      nombre: 'Sala Poniente',
      tipoHabitacionId: null,
      tipoHabitacion: null,
    },
    inicio: '2027-06-28T09:00:00+02:00',
    fin: '2027-06-28T13:00:00+02:00',
    noches: null,
    horas: 4,
    diaCompleto: false,
    personas: 20,
    precioEspacio: 240,
    suplementos: [],
    total: 240,
    ...parcial,
  });
}

export function bloqueo(parcial: Partial<Bloqueo> = {}): Bloqueo {
  return {
    id: 5,
    espacioId: 214,
    tipoEspacio: 'HABITACION',
    nombreEspacio: 'Habitación 214',
    desde: '2026-12-10T15:00:00+01:00',
    hasta: '2026-12-12T12:00:00+01:00',
    motivo: 'Reparación del baño',
    creadoPorId: 3,
    creadoPorNombre: 'María Gil',
    creadoEn: '2026-12-09T10:00:00+01:00',
    liberadoEn: null,
    ...parcial,
  };
}

export function panelDia(parcial: Partial<PanelDia> = {}): PanelDia {
  return {
    fecha: '2026-12-10',
    llegadas: [],
    salidas: [],
    ocupacion: {
      habitacionesTotales: 40,
      habitacionesOcupadas: 30,
      habitacionesBloqueadas: 1,
      salasTotales: 3,
      salasOcupadas: 1,
      salasBloqueadas: 0,
    },
    bloqueos: [],
    ...parcial,
  };
}

export const SALA_PONIENTE: Sala = {
  id: 301,
  nombre: 'Sala Poniente',
  aforo: 40,
  descripcion: 'Sala luminosa.',
  superficieM2: 60,
  activa: true,
  equipamiento: ['Proyector'],
  servicios: [{ id: 20, ambito: 'SALA', nombre: 'Café', precio: 5, unidad: 'PERSONA' }],
  tarifas: { baja: 50, media: 60, alta: 75 },
  fotos: [],
};
