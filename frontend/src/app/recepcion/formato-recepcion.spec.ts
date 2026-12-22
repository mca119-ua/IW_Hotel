import { LUCIA, MARIA, reservaRecepcion, reservaSala } from './datos-prueba';
import {
  cobroTexto,
  errorPeriodoBloqueo,
  espacioTexto,
  fechasTexto,
  filtrosDeBusqueda,
  historial,
  instanteLocal,
  nombreCompleto,
  pagoTexto,
  periodoBloqueo,
} from './formato-recepcion';
import { reservaDePrueba } from '../reservas/datos-prueba';

/** `euros()` separa el importe y «€» con un espacio duro. */
function normalizar(texto: string): string {
  return texto.replace(/ /g, ' ');
}

/** Desfase horario local de una fecha, como lo escribe `instanteLocal`. */
function desfase(fecha: string, hora: string): string {
  return instanteLocal(fecha, hora).slice(19);
}

describe('formato de recepción', () => {
  it('une nombre y apellidos', () => {
    expect(nombreCompleto(LUCIA)).toBe('Lucía Martínez Soler');
  });

  it('describe el espacio con el tipo de habitación o el nombre de la sala', () => {
    expect(espacioTexto(reservaDePrueba())).toBe('Doble superior · Habitación 101');
    expect(espacioTexto(reservaSala())).toBe('Sala Poniente');
  });

  it('describe las fechas de una estancia y de una sala', () => {
    expect(fechasTexto(reservaDePrueba())).toBe('28 jun → 2 jul');
    expect(fechasTexto(reservaSala())).toBe('28 jun · 09:00–13:00');
    expect(fechasTexto(reservaSala({ diaCompleto: true }))).toBe('28 jun · día completo');
  });

  it('resume el cobro según lo pendiente y el estado', () => {
    expect(normalizar(cobroTexto(reservaRecepcion()))).toBe('Pendiente: 576,00 €');
    expect(cobroTexto(reservaRecepcion({}, { importePendiente: 0, importePagado: 576 }))).toBe(
      'Pagada',
    );
    expect(cobroTexto(reservaRecepcion({ estado: 'CANCELADA' }))).toBe('Sin cobro');
  });

  it('indica la forma de pago y lo pendiente', () => {
    expect(normalizar(pagoTexto(reservaRecepcion()))).toBe('En el hotel · pendiente: 576,00 €');
    expect(pagoTexto(reservaRecepcion({}, { importePendiente: 0 }))).toBe('En el hotel · pagada');
    expect(pagoTexto(reservaRecepcion({ estado: 'CANCELADA' }))).toBe('En el hotel');
  });

  it('indica el pago con tarjeta rechazado y las devoluciones', () => {
    const tarjeta = { ...reservaDePrueba().pago, metodo: 'TARJETA_TPVV' as const, pendiente: 0 };
    const rechazada = { ...tarjeta, estado: 'RECHAZADO' as const };
    expect(pagoTexto(reservaRecepcion({ estado: 'PENDIENTE_PAGO', pago: rechazada }))).toBe(
      'Tarjeta · rechazada, puede reintentarlo',
    );
    const cancelada = (pago: Partial<typeof tarjeta>) =>
      normalizar(
        pagoTexto(reservaRecepcion({ estado: 'CANCELADA', pago: { ...tarjeta, ...pago } })),
      );
    expect(cancelada({ estado: 'PAGADO', enDevolucion: 576 })).toBe(
      'Tarjeta · devolución en curso: 576,00 €',
    );
    expect(cancelada({ estado: 'REEMBOLSADO', devuelto: 576 })).toBe(
      'Tarjeta · devuelto: 576,00 €',
    );
  });

  describe('búsqueda rápida', () => {
    it('reconoce un localizador', () => {
      expect(filtrosDeBusqueda(' imp-2612-7kq4zp ')).toEqual({ localizador: 'imp-2612-7kq4zp' });
    });

    it('reconoce un teléfono', () => {
      expect(filtrosDeBusqueda('+34 612  345 678')).toEqual({ telefono: '+34 612 345 678' });
    });

    it('busca por cliente en cualquier otro caso', () => {
      expect(filtrosDeBusqueda('Lucía')).toEqual({ cliente: 'Lucía' });
      expect(filtrosDeBusqueda('lucia@example.com')).toEqual({ cliente: 'lucia@example.com' });
    });

    it('no filtra si no hay texto', () => {
      expect(filtrosDeBusqueda('   ')).toEqual({});
    });
  });

  describe('historial', () => {
    it('cuenta quién creó la reserva por la web', () => {
      expect(historial(reservaRecepcion())).toEqual([
        { fecha: '2026-12-01T10:00:00+02:00', texto: 'Creada por la web (Lucía Martínez Soler)' },
      ]);
    });

    it('ordena la creación en recepción, el cambio de fechas y la cancelación', () => {
      const r = reservaRecepcion(
        {
          origen: 'RECEPCION',
          canceladaEn: '2026-12-05T09:00:00+02:00',
          motivoCancelacion: 'Cambio de planes',
          modificadaEn: '2026-12-03T09:00:00+02:00',
        },
        { creadaPor: MARIA },
      );
      expect(historial(r).map((e) => e.texto)).toEqual([
        'Creada en recepción por María Gil',
        'Fechas modificadas',
        'Cancelada: Cambio de planes',
      ]);
    });
  });

  describe('bloqueos', () => {
    it('escribe un instante con el desfase local', () => {
      expect(instanteLocal('2027-07-10', '15:00')).toMatch(/^2027-07-10T15:00:00[+-]\d{2}:\d{2}$/);
    });

    it('bloquea una habitación como una estancia, de las 15:00 a las 12:00', () => {
      expect(periodoBloqueo('HABITACION', '2027-07-10', '2027-07-12')).toEqual({
        desde: `2027-07-10T15:00:00${desfase('2027-07-10', '15:00')}`,
        hasta: `2027-07-12T12:00:00${desfase('2027-07-12', '12:00')}`,
      });
    });

    it('bloquea una sala los días completos, ambos incluidos', () => {
      expect(periodoBloqueo('SALA', '2027-07-10', '2027-07-10')).toEqual({
        desde: `2027-07-10T00:00:00${desfase('2027-07-10', '00:00')}`,
        hasta: `2027-07-11T00:00:00${desfase('2027-07-11', '00:00')}`,
      });
    });

    it('valida las fechas según el tipo de espacio', () => {
      expect(errorPeriodoBloqueo('HABITACION', '', '2027-07-10')).toBe('Indica las dos fechas.');
      expect(errorPeriodoBloqueo('HABITACION', '2027-07-10', '2027-07-10')).toContain(
        'al menos una noche',
      );
      expect(errorPeriodoBloqueo('HABITACION', '2027-07-10', '2027-07-11')).toBeNull();
      expect(errorPeriodoBloqueo('SALA', '2027-07-10', '2027-07-10')).toBeNull();
      expect(errorPeriodoBloqueo('SALA', '2027-07-10', '2027-07-09')).toContain('anterior');
    });
  });
});
