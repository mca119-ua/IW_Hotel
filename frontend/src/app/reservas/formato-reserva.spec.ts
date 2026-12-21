import { HttpErrorResponse } from '@angular/common/http';
import { euros } from '../catalogo/formato';
import { PagoReserva, ResultadoModificacion } from './reservas.modelos';
import {
  descargar,
  efectoEnPagoTexto,
  estadoPagoTexto,
  estadoReservaTexto,
  fechaDe,
  horaDe,
  mensajeProblema,
  metodoPagoTexto,
  origenTexto,
  pagoReservaTexto,
  unidadSuplementoTexto,
} from './formato-reserva';

describe('Formato de reservas', () => {
  it('extrae la fecha y la hora de un instante ISO', () => {
    const instante = '2027-06-28T15:00:00+02:00';
    expect(fechaDe(instante)).toBe('2027-06-28');
    expect(horaDe(instante)).toBe('15:00');
  });

  it('traduce estados, pagos, origen y unidades', () => {
    expect(estadoReservaTexto('CONFIRMADA')).toBe('Confirmada');
    expect(estadoReservaTexto('CANCELADA')).toBe('Cancelada');
    expect(estadoPagoTexto('PENDIENTE')).toBe('pendiente');
    expect(metodoPagoTexto('EN_HOTEL')).toBe('En el hotel');
    expect(origenTexto('WEB')).toBe('Web');
    expect(unidadSuplementoTexto('PERSONA')).toBe('persona');
  });

  it('resume el pago con lo pagado, lo pendiente y lo devuelto', () => {
    const pago: PagoReserva = {
      metodo: 'EN_HOTEL',
      estado: 'PENDIENTE',
      importe: 30,
      pagado: 387,
      pendiente: 30,
      devuelto: 0,
      enDevolucion: 0,
      caducaEn: null,
    };
    expect(pagoReservaTexto(pago)).toBe(
      `En el hotel · pendiente · pagado ${euros(387)} · por pagar ${euros(30)}`,
    );
    expect(
      pagoReservaTexto({ ...pago, estado: 'REEMBOLSADO', pagado: 0, pendiente: 0, devuelto: 387 }),
    ).toBe(`En el hotel · reembolsado · devuelto ${euros(387)}`);
  });

  it('distingue una devolución en curso de una ya hecha', () => {
    const pago: PagoReserva = {
      metodo: 'TARJETA_TPVV',
      estado: 'PAGADO',
      importe: 380,
      pagado: 190,
      pendiente: 0,
      devuelto: 0,
      enDevolucion: 190,
      caducaEn: null,
    };
    expect(pagoReservaTexto(pago)).toBe(
      `Tarjeta · pagado ${euros(190)} · devolución en curso de ${euros(190)}`,
    );
    expect(pagoReservaTexto({ ...pago, pagado: 0, enDevolucion: 380 })).toBe(
      `Tarjeta · devolución en curso de ${euros(380)}`,
    );
    expect(pagoReservaTexto({ ...pago, pagado: 380, enDevolucion: 0 })).toBe(
      `Tarjeta · pagado ${euros(380)}`,
    );
    const devuelto = { estado: 'REEMBOLSADO', pagado: 0, enDevolucion: 0, devuelto: 380 } as const;
    expect(pagoReservaTexto({ ...pago, ...devuelto })).toBe(
      `Tarjeta · reembolsado · devuelto ${euros(380)}`,
    );
  });

  it('solo habla de devolución si se había pagado de más', () => {
    const cambio = { diferencia: -129, aDevolver: 0, pendiente: 258 } as ResultadoModificacion;
    expect(efectoEnPagoTexto(cambio)).toBe(`Quedan por pagar ${euros(258)}.`);
    expect(efectoEnPagoTexto({ ...cambio, aDevolver: 129, pendiente: 0 })).toBe(
      `Devolución de ${euros(129)} por el mismo método de pago.`,
    );
    expect(efectoEnPagoTexto({ ...cambio, pendiente: 0 })).toBe('');
  });

  it('usa el detalle RFC 9457 del error', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { title: 'Conflicto', detail: 'El espacio ya no está libre' },
    });
    expect(mensajeProblema(error, 'Por defecto')).toBe('El espacio ya no está libre');
  });

  it('usa el primer error de campo si no hay detalle', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: { errores: [{ campo: 'salida', mensaje: 'debe ser posterior a la entrada' }] },
    });
    expect(mensajeProblema(error, 'Por defecto')).toBe('debe ser posterior a la entrada');
  });

  it('vuelve al mensaje por defecto con un error desconocido', () => {
    expect(mensajeProblema(new Error('sin conexión'), 'Por defecto')).toBe('Por defecto');
    expect(mensajeProblema(new HttpErrorResponse({ status: 500 }), 'Por defecto')).toBe(
      'Por defecto',
    );
  });

  it('descarga un blob con un enlace temporal', () => {
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:prueba');
    const revocar = vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    const click = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined);

    descargar(new Blob(['pdf']), 'justificante.pdf');

    expect(click).toHaveBeenCalled();
    expect(revocar).toHaveBeenCalledWith('blob:prueba');
  });
});
