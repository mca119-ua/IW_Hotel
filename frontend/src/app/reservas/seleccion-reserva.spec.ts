import { convertToParamMap } from '@angular/router';
import { reservaSala } from '../recepcion/datos-prueba';
import { reservaDePrueba } from './datos-prueba';
import {
  leerSeleccion,
  limiteCancelacion,
  parametrosBusquedaDeSeleccion,
  parametrosSeleccion,
  seleccionDeReserva,
} from './seleccion-reserva';

const ENTRADA = '2027-06-28';
const SALIDA = '2027-07-02';
const FECHA_SALA = '2027-07-10';

describe('Selección de reserva', () => {
  it('lee una habitación elegida de la URL', () => {
    expect(
      leerSeleccion(
        convertToParamMap({
          tipo: 'habitacion',
          tipoHabitacionId: '2',
          entrada: ENTRADA,
          salida: SALIDA,
          huespedes: '2',
        }),
      ),
    ).toEqual({
      modo: 'habitacion',
      tipoHabitacionId: 2,
      entrada: ENTRADA,
      salida: SALIDA,
      huespedes: 2,
    });
  });

  it('lee una sala por franja y por día completo', () => {
    expect(
      leerSeleccion(
        convertToParamMap({
          tipo: 'sala',
          salaId: '30',
          fecha: FECHA_SALA,
          horaInicio: '09:00',
          horaFin: '13:00',
          asistentes: '20',
        }),
      ),
    ).toEqual({
      modo: 'sala',
      salaId: 30,
      fecha: FECHA_SALA,
      horaInicio: '09:00',
      horaFin: '13:00',
      diaCompleto: false,
      asistentes: 20,
    });

    expect(
      leerSeleccion(
        convertToParamMap({
          tipo: 'sala',
          salaId: '30',
          fecha: FECHA_SALA,
          diaCompleto: 'true',
          asistentes: '20',
        }),
      ),
    ).toEqual({
      modo: 'sala',
      salaId: 30,
      fecha: FECHA_SALA,
      horaInicio: null,
      horaFin: null,
      diaCompleto: true,
      asistentes: 20,
    });
  });

  it('devuelve null si falta el espacio elegido o la franja', () => {
    expect(
      leerSeleccion(
        convertToParamMap({
          tipo: 'habitacion',
          entrada: ENTRADA,
          salida: SALIDA,
        }),
      ),
    ).toBeNull();
    expect(
      leerSeleccion(
        convertToParamMap({
          tipo: 'sala',
          salaId: '30',
          fecha: FECHA_SALA,
          asistentes: '20',
        }),
      ),
    ).toBeNull();
  });

  it('conserva la selección en la URL y vuelve a la búsqueda sin ella', () => {
    const seleccion = {
      modo: 'habitacion' as const,
      tipoHabitacionId: 2,
      entrada: ENTRADA,
      salida: SALIDA,
      huespedes: 2,
    };
    expect(parametrosSeleccion(seleccion)).toEqual({
      tipo: 'habitacion',
      entrada: ENTRADA,
      salida: SALIDA,
      huespedes: '2',
      tipoHabitacionId: '2',
    });
    expect(parametrosBusquedaDeSeleccion(seleccion)).toEqual({
      tipo: 'habitacion',
      entrada: ENTRADA,
      salida: SALIDA,
      huespedes: '2',
    });
  });

  it('calcula el límite de cancelación 48 horas antes del inicio', () => {
    expect(
      limiteCancelacion({
        modo: 'habitacion',
        tipoHabitacionId: 2,
        entrada: ENTRADA,
        salida: SALIDA,
        huespedes: 2,
      }),
    ).toContain('26 jun 2027');

    expect(
      limiteCancelacion({
        modo: 'sala',
        salaId: 30,
        fecha: FECHA_SALA,
        horaInicio: '09:00',
        horaFin: '13:00',
        diaCompleto: false,
        asistentes: 20,
      }),
    ).toContain('8 jul 2027');
  });

  it('recupera la selección de una reserva para volver a reservar', () => {
    expect(seleccionDeReserva(reservaDePrueba())).toEqual({
      modo: 'habitacion',
      tipoHabitacionId: 2,
      entrada: '2027-06-28',
      salida: '2027-07-02',
      huespedes: 2,
    });
    const sala = {
      modo: 'sala',
      salaId: 301,
      fecha: '2027-06-28',
      horaInicio: '09:00',
      horaFin: '13:00',
      diaCompleto: false,
      asistentes: 20,
    };
    expect(seleccionDeReserva(reservaSala())).toEqual(sala);
    expect(seleccionDeReserva(reservaSala({ diaCompleto: true }))).toEqual({
      ...sala,
      horaInicio: null,
      horaFin: null,
      diaCompleto: true,
    });
  });
});
