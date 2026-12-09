import { HttpErrorResponse } from '@angular/common/http';
import {
  descargar,
  estadoPagoTexto,
  estadoReservaTexto,
  fechaDe,
  horaDe,
  mensajeProblema,
  metodoPagoTexto,
  origenTexto,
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
