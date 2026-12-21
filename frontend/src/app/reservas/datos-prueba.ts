import { Perfil, SesionAbierta } from '../cuenta/cuenta.modelos';
import { MisReservas, Reserva } from './reservas.modelos';

/** Datos de prueba compartidos por las pruebas del área de cliente. */
export function reservaDePrueba(parcial: Partial<Reserva> = {}): Reserva {
  return {
    localizador: 'IMP-2612-7KQ4ZP',
    estado: 'CONFIRMADA',
    origen: 'WEB',
    espacio: {
      tipo: 'HABITACION',
      id: 101,
      nombre: 'Habitación 101',
      tipoHabitacionId: 2,
      tipoHabitacion: 'Doble superior',
    },
    inicio: '2027-06-28T15:00:00+02:00',
    fin: '2027-07-02T12:00:00+02:00',
    noches: 4,
    horas: null,
    diaCompleto: null,
    personas: 2,
    precioEspacio: 480,
    suplementos: [
      {
        id: 2,
        nombre: 'Alojamiento y desayuno',
        unidad: 'PERSONA',
        cantidad: 8,
        precioUnitario: 12,
        importe: 96,
      },
    ],
    total: 576,
    pago: {
      metodo: 'EN_HOTEL',
      estado: 'PENDIENTE',
      importe: 576,
      pagado: 0,
      pendiente: 576,
      devuelto: 0,
      enDevolucion: 0,
      caducaEn: null,
    },
    cancelableHasta: '2027-06-26T15:00:00+02:00',
    sePuedeCancelar: true,
    creadaEn: '2026-12-01T10:00:00+02:00',
    modificadaEn: null,
    canceladaEn: null,
    motivoCancelacion: null,
    ...parcial,
  };
}

/** Reserva retenida para pagar con tarjeta hasta `caducaEn`. */
export function reservaPorPagar(caducaEn: string, parcial: Partial<Reserva> = {}): Reserva {
  const reserva = reservaDePrueba({ estado: 'PENDIENTE_PAGO', ...parcial });
  return { ...reserva, pago: { ...reserva.pago, metodo: 'TARJETA_TPVV', caducaEn } };
}

export function misReservasDePrueba(parcial: Partial<MisReservas> = {}): MisReservas {
  return { futuras: [], pasadas: [], canceladas: [], ...parcial };
}

export const PERFIL_DE_PRUEBA: Perfil = {
  id: 7,
  nombre: 'Lucía',
  apellidos: 'Martínez Soler',
  email: 'lucia.martinez@example.com',
  telefono: '+34 612 345 678',
  fechaNacimiento: '1991-09-08',
  nacionalidad: 'Española',
  paisResidencia: 'España',
  codigoPostal: '03600',
  ciudad: 'Elda',
  aceptaBoletin: false,
  rol: 'CLIENTE',
  creadoEn: '2026-01-10T09:00:00Z',
};

export const SESIONES_DE_PRUEBA: SesionAbierta[] = [
  {
    id: 11,
    dispositivo: 'Chrome · Windows',
    recordar: false,
    creadaEn: '2026-12-09T08:00:00Z',
    ultimaActividad: '2026-12-09T09:00:00Z',
    caducaEn: '2026-12-09T17:00:00Z',
    actual: true,
  },
  {
    id: 12,
    dispositivo: 'Safari · iPhone',
    recordar: true,
    creadaEn: '2026-12-01T08:00:00Z',
    ultimaActividad: '2026-12-08T20:30:00Z',
    caducaEn: '2026-12-31T08:00:00Z',
    actual: false,
  },
];
