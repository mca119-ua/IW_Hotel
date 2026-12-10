import { Suplemento } from '../../../catalogo/catalogo.modelos';
import { SALA_PONIENTE } from '../../../recepcion/datos-prueba';
import { MAR } from '../../habitaciones/datos-prueba';
import {
  Seleccion,
  cantidadSuplemento,
  pareceCorreo,
  peticionReserva,
  totalEstimado,
  validarCliente,
} from './nueva-reserva.modelos';

const HABITACION: Seleccion = {
  modo: 'habitacion',
  busqueda: { modo: 'habitacion', entrada: '2027-06-28', salida: '2027-07-01', huespedes: 2 },
  noches: 3,
  opcion: {
    tipo: MAR,
    plazas: 2,
    vistas: 'Mar',
    superficieM2: 28,
    habitacionesDisponibles: 4,
    precioTotal: 360,
    precioMedioNoche: 120,
    desglose: [],
    foto: null,
  },
};

const SALA: Seleccion = {
  modo: 'sala',
  busqueda: {
    modo: 'sala',
    fecha: '2027-06-28',
    horaInicio: '09:00',
    horaFin: '13:00',
    diaCompleto: false,
    asistentes: 20,
  },
  horas: 4,
  opcion: { sala: SALA_PONIENTE, temporada: 'MEDIA', precioHora: 60, precioTotal: 240 },
};

const DESAYUNO: Suplemento = {
  id: 2,
  ambito: 'HABITACION',
  nombre: 'Desayuno',
  precio: 12.5,
  unidad: 'PERSONA',
};
const PARKING: Suplemento = {
  id: 3,
  ambito: 'HABITACION',
  nombre: 'Parking',
  precio: 15,
  unidad: 'NOCHE',
};
const TECNICO: Suplemento = {
  id: 21,
  ambito: 'SALA',
  nombre: 'Técnico',
  precio: 30,
  unidad: 'HORA',
};

const CLIENTE = { nombre: 'Ana', apellidos: 'López', email: 'ana@example.com' };

describe('nueva reserva de recepción', () => {
  it('cobra cada suplemento por noche, persona u hora', () => {
    expect(cantidadSuplemento(PARKING, HABITACION)).toBe(3);
    expect(cantidadSuplemento(DESAYUNO, HABITACION)).toBe(2);
    expect(cantidadSuplemento(TECNICO, SALA)).toBe(4);
    expect(cantidadSuplemento(SALA_PONIENTE.servicios[0], SALA)).toBe(20);
  });

  it('suma el espacio y los suplementos elegidos', () => {
    expect(totalEstimado(HABITACION, [])).toBe(360);
    expect(totalEstimado(HABITACION, [DESAYUNO, PARKING])).toBe(360 + 25 + 45);
    expect(totalEstimado(SALA, [TECNICO])).toBe(240 + 120);
  });

  it('prepara la petición de una habitación', () => {
    expect(peticionReserva(HABITACION, CLIENTE, [2], true)).toEqual({
      tipoHabitacionId: MAR.id,
      entrada: '2027-06-28',
      salida: '2027-07-01',
      personas: 2,
      suplementos: [2],
      cliente: CLIENTE,
      enviarCorreo: true,
    });
  });

  it('prepara la petición de una sala por horas o por día completo', () => {
    expect(peticionReserva(SALA, CLIENTE, [], false)).toEqual({
      salaId: 301,
      fecha: '2027-06-28',
      horaInicio: '09:00',
      horaFin: '13:00',
      personas: 20,
      cliente: CLIENTE,
      enviarCorreo: false,
    });
    const diaCompleto: Seleccion = {
      ...SALA,
      busqueda: { ...SALA.busqueda, horaInicio: null, horaFin: null, diaCompleto: true },
    } as Seleccion;
    expect(peticionReserva(diaCompleto, CLIENTE, [], false)).toMatchObject({ diaCompleto: true });
    expect(peticionReserva(diaCompleto, CLIENTE, [], false)).not.toHaveProperty('horaInicio');
  });

  it('valida los datos del cliente nuevo', () => {
    expect(validarCliente(CLIENTE)).toEqual({});
    expect(validarCliente({ ...CLIENTE, telefono: '+34 600 111 222' })).toEqual({});
    const errores = validarCliente({ nombre: ' ', apellidos: '', email: 'ana', telefono: 'abc' });
    expect(Object.keys(errores).sort()).toEqual(['apellidos', 'email', 'nombre', 'telefono']);
  });

  it('reconoce un correo en la búsqueda', () => {
    expect(pareceCorreo(' ana@example.com ')).toBe(true);
    expect(pareceCorreo('Ana López')).toBe(false);
  });
});
