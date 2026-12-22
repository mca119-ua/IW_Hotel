import { HttpErrorResponse } from '@angular/common/http';
import { errorAdmin, errorPeriodo, errorTarifas, textoBaja } from './formato-admin';

function http(status: number, error: unknown = null) {
  return new HttpErrorResponse({ status, error });
}

describe('formato del mantenimiento del catálogo', () => {
  it('explica cada código de error sin perder el detalle de la API', () => {
    expect(errorAdmin(http(401), 'x').mensaje).toContain('sesión ha caducado');
    expect(errorAdmin(http(403), 'x').mensaje).toContain('No tienes permiso');
    expect(errorAdmin(http(404), 'x').mensaje).toContain('Ya no existe');
    expect(errorAdmin(http(409, { detail: 'Hay habitaciones de ese tipo' }), 'x').mensaje).toBe(
      'Hay habitaciones de ese tipo',
    );
    expect(errorAdmin(http(0), 'x').mensaje).toContain('No hay conexión');
    expect(errorAdmin(http(500), 'Por defecto').mensaje).toBe('Por defecto');
    expect(errorAdmin(new Error('boom'), 'Por defecto').mensaje).toBe('Por defecto');
  });

  it('reparte los errores de validación por campo', () => {
    const error = errorAdmin(
      http(422, {
        errores: [
          { campo: 'numero', mensaje: 'debe ser positivo' },
          { campo: 'plazas', mensaje: 'obligatorio' },
        ],
      }),
      'x',
    );
    expect(error.campos).toEqual({ numero: 'debe ser positivo', plazas: 'obligatorio' });
    expect(error.mensaje).toContain('numero: debe ser positivo');
  });

  it('distingue un borrado de una desactivación', () => {
    expect(textoBaja(null, 'la habitación 501')).toBe('Se ha eliminado la habitación 501.');
    expect(textoBaja({ mensaje: 'Se ha desactivado' }, 'la habitación 501')).toBe(
      'Se ha desactivado',
    );
  });
});

describe('mantenimiento de periodos y tarifas', () => {
  const OTROS = [
    { id: 1, fechaInicio: '2027-06-01', fechaFin: '2027-06-30' },
    { id: 2, fechaInicio: '2027-07-01', fechaFin: '2027-08-31' },
  ];

  it('valida las fechas de un periodo y los solapes', () => {
    expect(errorPeriodo('', '2027-01-31', OTROS, null)).toContain('fecha de inicio y la de fin');
    expect(errorPeriodo('2027-02-01', '2027-01-31', OTROS, null)).toContain('posterior');
    expect(errorPeriodo('2027-06-15', '2027-07-05', OTROS, null)).toContain('Se solapa');
    expect(errorPeriodo('2027-09-01', '2027-09-30', OTROS, null)).toBeNull();
    // Al editar un periodo no choca consigo mismo
    expect(errorPeriodo('2027-06-05', '2027-06-25', OTROS, 1)).toBeNull();
  });

  it('valida las tarifas: obligatorias, no negativas y con dos decimales', () => {
    expect(errorTarifas({ baja: 75, media: 95.5, alta: 125 })).toEqual({});
    const errores = errorTarifas({ baja: null, media: -1, alta: 10.123 });
    expect(Object.keys(errores)).toEqual(['tarifas.baja', 'tarifas.media', 'tarifas.alta']);
  });
});
