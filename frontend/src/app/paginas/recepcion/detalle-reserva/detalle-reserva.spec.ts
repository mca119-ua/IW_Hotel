import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { reservaPorPagar } from '../../../reservas/datos-prueba';
import { euros } from '../../../catalogo/formato';
import { MARIA, reservaRecepcion, reservaSala } from '../../../recepcion/datos-prueba';
import { ReservaRecepcion } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { DetalleReserva } from './detalle-reserva';

const LOCALIZADOR = 'IMP-2612-7KQ4ZP';

function crearRecepcion(datos: ReservaRecepcion | null = reservaRecepcion()) {
  return {
    reserva: vi.fn(() => of(datos)),
    modificarReserva: vi.fn(() =>
      of({
        reserva: null,
        aplicada: false,
        totalAnterior: 576,
        totalNuevo: 696,
        diferencia: 120,
        aDevolver: 0,
        pendiente: 120,
        inicio: '',
        fin: '',
        espacio: 'Habitación 101',
      }),
    ),
    cancelarReserva: vi.fn(() => of(datos!.reserva)),
    registrarCobro: vi.fn((_: string, importe: number) =>
      of({ importe, importePendiente: 576 - importe }),
    ),
  };
}

describe('DetalleReserva', () => {
  function crear(recepcion = crearRecepcion()) {
    TestBed.configureTestingModule({
      imports: [DetalleReserva],
      providers: [provideRouter([]), { provide: RecepcionService, useValue: recepcion }],
    });
    const fixture = TestBed.createComponent(DetalleReserva);
    fixture.componentRef.setInput('localizador', LOCALIZADOR);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const pulsar = (texto: string) => {
      const boton = [...html.querySelectorAll('button')].find(
        (b) => b.textContent?.trim() === texto,
      );
      if (!boton) {
        throw new Error(`No hay botón «${texto}»`);
      }
      boton.click();
      fixture.detectChanges();
    };
    const escribir = (selector: string, valor: string, evento = 'input') => {
      const campo = html.querySelector<HTMLInputElement>(selector)!;
      campo.value = valor;
      campo.dispatchEvent(new Event(evento));
      fixture.detectChanges();
    };
    return { fixture, html, recepcion, pulsar, escribir };
  }

  /** `euros()` separa el importe y «€» con un espacio duro. */
  function texto(html: HTMLElement): string {
    return (html.textContent ?? '').replace(/[ \n\t]+/g, ' ');
  }

  it('muestra cliente, estancia, precio e historial', () => {
    const { html, recepcion } = crear();

    expect(recepcion.reserva).toHaveBeenCalledWith(LOCALIZADOR);
    expect(html.querySelector('h1')?.textContent).toContain(LOCALIZADOR);
    expect(texto(html)).toContain('Lucía Martínez Soler');
    expect(texto(html)).toContain('Doble superior · Habitación 101');
    expect(texto(html)).toContain('Habitación · 4 noches');
    expect(texto(html)).toContain('Alojamiento y desayuno · 8 ×');
    expect(texto(html)).toContain(euros(576));
    expect(texto(html)).toContain('Creada por la web (Lucía Martínez Soler)');
    expect(texto(html)).toContain('también con menos de 48 h');
  });

  it('indica quién la creó en recepción', () => {
    const { html } = crear(
      crearRecepcion(reservaRecepcion({ origen: 'RECEPCION' }, { creadaPor: MARIA })),
    );
    expect(texto(html)).toContain('Creada en recepción por María Gil');
  });

  it('avisa si no existe la reserva', () => {
    const { html } = crear(crearRecepcion(null));
    expect(html.querySelector('h1')?.textContent).toContain('Reserva no encontrada');
    expect(html.textContent).toContain(LOCALIZADOR);
  });

  it('avisa si no se puede cargar', () => {
    const recepcion = crearRecepcion();
    recepcion.reserva.mockReturnValue(throwError(() => new Error()));
    const { html } = crear(recepcion);
    expect(html.textContent).toContain('No se ha podido cargar la reserva');
  });

  it('no ofrece acciones en una reserva cancelada', () => {
    const { html } = crear(crearRecepcion(reservaRecepcion({ estado: 'CANCELADA' })));
    expect(html.querySelector('.acciones')).toBeNull();
    expect(html.textContent).not.toContain('menos de 48 h');
  });

  it('con el pago con tarjeta pendiente solo permite cancelar', () => {
    const { html } = crear(
      crearRecepcion(reservaRecepcion(reservaPorPagar('2026-12-21T11:10:00+01:00'))),
    );
    expect(texto(html)).toContain('retenido hasta las 11:10');
    expect(html.querySelector('.acciones')?.textContent?.trim()).toBe('Cancelar reserva');
  });

  it('muestra una devolución en curso', () => {
    const pago = reservaRecepcion().reserva.pago;
    const { html } = crear(
      crearRecepcion(
        reservaRecepcion({
          estado: 'CANCELADA',
          pago: { ...pago, metodo: 'TARJETA_TPVV', estado: 'PAGADO', enDevolucion: 576 },
        }),
      ),
    );
    expect(texto(html)).toMatch(/Devolución en curso\s*576,00/);
  });

  it('simula el cambio de fechas y después lo confirma', () => {
    const { html, recepcion, pulsar, escribir } = crear();

    pulsar('Modificar fechas');
    expect(html.querySelector<HTMLInputElement>('#mod-entrada')!.value).toBe('2027-06-28');
    escribir('#mod-salida', '2027-07-03', 'change');
    pulsar('Calcular el nuevo precio');

    expect(recepcion.modificarReserva).toHaveBeenCalledWith(
      LOCALIZADOR,
      { entrada: '2027-06-28', salida: '2027-07-03' },
      true,
    );
    expect(texto(html)).toContain(`pasa de ${euros(576)} a ${euros(696)}`);
    expect(texto(html)).toContain(`Quedan por pagar ${euros(120)}.`);

    pulsar('Confirmar cambio');
    expect(recepcion.modificarReserva).toHaveBeenLastCalledWith(
      LOCALIZADOR,
      { entrada: '2027-06-28', salida: '2027-07-03' },
      false,
    );
    expect(html.querySelector('.exito')?.textContent).toContain('Fechas modificadas');
    expect(recepcion.reserva).toHaveBeenCalledTimes(2);
  });

  it('muestra lo pagado, lo pendiente y lo devuelto', () => {
    const pago = reservaRecepcion().reserva.pago;
    const { html } = crear(
      crearRecepcion(
        reservaRecepcion(
          { pago: { ...pago, importe: 76, pagado: 500, pendiente: 76, devuelto: 90 } },
          { importePagado: 500, importePendiente: 76 },
        ),
      ),
    );
    expect(texto(html)).toMatch(/Pagado\s*500,00/);
    expect(texto(html)).toMatch(/Pendiente\s*76,00/);
    expect(texto(html)).toMatch(/Devuelto\s*90,00/);
  });

  it('cambia la franja de una sala o la pasa a día completo', () => {
    const { fixture, html, recepcion, pulsar, escribir } = crear(
      crearRecepcion(reservaRecepcion(reservaSala())),
    );

    pulsar('Modificar fechas');
    escribir('#mod-fin', '08:00', 'change');
    pulsar('Calcular el nuevo precio');
    expect(recepcion.modificarReserva).not.toHaveBeenCalled();

    escribir('#mod-fin', '14:00', 'change');
    pulsar('Calcular el nuevo precio');
    expect(recepcion.modificarReserva).toHaveBeenLastCalledWith(
      'IMP-2612-SALA01',
      { fecha: '2027-06-28', horaInicio: '09:00', horaFin: '14:00' },
      true,
    );

    html.querySelector<HTMLInputElement>('.casilla input')!.click();
    fixture.detectChanges();
    expect(html.querySelector('#mod-inicio')).toBeNull();
    pulsar('Calcular el nuevo precio');
    expect(recepcion.modificarReserva).toHaveBeenLastCalledWith(
      'IMP-2612-SALA01',
      { fecha: '2027-06-28', diaCompleto: true },
      true,
    );
  });

  it('explica el error sin cerrar el formulario', () => {
    const recepcion = crearRecepcion();
    recepcion.modificarReserva.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { status: 409, detail: 'No hay habitaciones libres en esas fechas.' },
          }),
      ),
    );
    const { html, pulsar } = crear(recepcion);

    pulsar('Modificar fechas');
    pulsar('Calcular el nuevo precio');

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'No hay habitaciones libres en esas fechas.',
    );
    expect(html.querySelector('#mod-entrada')).not.toBeNull();
  });

  it('cancela con motivo', () => {
    const { html, recepcion, pulsar, escribir } = crear();

    pulsar('Cancelar reserva');
    escribir('#motivo', 'Avería en la habitación');
    html.querySelector<HTMLButtonElement>('.confirmar .boton')!.click();

    expect(recepcion.cancelarReserva).toHaveBeenCalledWith(LOCALIZADOR, 'Avería en la habitación');
  });

  it('registra un cobro parcial y valida el importe', () => {
    const { fixture, html, recepcion, pulsar, escribir } = crear();

    pulsar('Registrar cobro');
    const registrar = () => {
      html.querySelector<HTMLButtonElement>('.accion .boton')!.click();
      fixture.detectChanges();
    };
    expect(html.querySelector<HTMLInputElement>('#importe')!.value).toBe('576');

    escribir('#importe', '600');
    registrar();
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('no puede superar');
    expect(recepcion.registrarCobro).not.toHaveBeenCalled();

    escribir('#importe', '0');
    registrar();
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('mayor que 0');

    escribir('#importe', '100');
    registrar();
    expect(recepcion.registrarCobro).toHaveBeenCalledWith(LOCALIZADOR, 100);
    expect(texto(html)).toContain(`Quedan ${euros(476)} pendientes`);
  });
});
