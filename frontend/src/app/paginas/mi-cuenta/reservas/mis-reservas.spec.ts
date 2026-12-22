import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import {
  misReservasDePrueba,
  reservaDePrueba,
  reservaPorPagar,
} from '../../../reservas/datos-prueba';
import { ReservasService } from '../../../reservas/reservas.service';
import { MisReservas } from './mis-reservas';

function servicioDePrueba(datos = misReservasDePrueba()) {
  return {
    misReservas: vi.fn(() => of(datos)),
    modificar: vi.fn(() =>
      of({
        reserva: null,
        aplicada: false,
        totalAnterior: 480,
        totalNuevo: 510,
        diferencia: 30,
        aDevolver: 0,
        pendiente: 510,
        inicio: '2027-06-30T15:00:00+02:00',
        fin: '2027-07-03T12:00:00+02:00',
        espacio: 'Habitación 101',
      }),
    ),
    cancelar: vi.fn(() => of(reservaDePrueba({ estado: 'CANCELADA' }))),
    justificante: vi.fn(() => of(new Blob(['pdf']))),
    calendario: vi.fn(() => of(new Blob(['ics']))),
  };
}

function boton(html: HTMLElement, texto: string): HTMLButtonElement {
  return [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
    b.textContent?.includes(texto),
  )!;
}

describe('MisReservas', () => {
  async function crear(datos = misReservasDePrueba(), servicio = servicioDePrueba(datos)) {
    await TestBed.configureTestingModule({
      imports: [MisReservas],
      providers: [provideRouter([]), { provide: ReservasService, useValue: servicio }],
    }).compileComponents();
    const fixture = TestBed.createComponent(MisReservas);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, servicio };
  }

  const FUTURA = reservaDePrueba();

  it('muestra las reservas por estado con su detalle', async () => {
    const { html } = await crear(misReservasDePrueba({ futuras: [FUTURA] }));

    expect(html.textContent).toContain('Habitación 101');
    expect(html.textContent).toContain('IMP-2612-7KQ4ZP');
    expect(html.textContent).toContain('Doble superior');
    expect(html.textContent).toContain('Próximas');
    expect(html.textContent).toContain('576');
  });

  it('separa las reservas en las pestañas de próximas, pasadas y canceladas', async () => {
    const pasada = reservaDePrueba({
      localizador: 'IMP-2501-AAAAAA',
      estado: 'CONFIRMADA',
      espacio: {
        tipo: 'HABITACION',
        id: 102,
        nombre: 'Habitación 102',
        tipoHabitacionId: 2,
        tipoHabitacion: 'Doble',
      },
    });
    const cancelada = reservaDePrueba({
      localizador: 'IMP-2502-BBBBBB',
      estado: 'CANCELADA',
      sePuedeCancelar: false,
    });
    const { fixture, html } = await crear(
      misReservasDePrueba({ futuras: [FUTURA], pasadas: [pasada], canceladas: [cancelada] }),
    );

    boton(html, 'Pasadas').click();
    fixture.detectChanges();
    expect(html.textContent).toContain('IMP-2501-AAAAAA');

    boton(html, 'Canceladas').click();
    fixture.detectChanges();
    expect(html.textContent).toContain('IMP-2502-BBBBBB');
  });

  it('avisa de llamar a recepción cuando faltan menos de 48 h', async () => {
    const { html } = await crear(
      misReservasDePrueba({ futuras: [reservaDePrueba({ sePuedeCancelar: false })] }),
    );

    expect(html.textContent).toContain('Faltan menos de 48 h');
    expect(html.textContent).toContain('llama a recepción');
    expect(html.textContent).not.toContain('Cambiar fechas');
  });

  it('busca por localizador', async () => {
    const { fixture, html, servicio } = await crear();
    const input = html.querySelector<HTMLInputElement>('#localizador')!;
    input.value = 'IMP-26';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    html.querySelector<HTMLButtonElement>('form button[type="submit"]')!.click();
    fixture.detectChanges();

    expect(servicio.misReservas).toHaveBeenLastCalledWith('IMP-26');
  });

  it('simula el cambio de fechas y luego lo confirma', async () => {
    const { fixture, html, servicio } = await crear(misReservasDePrueba({ futuras: [FUTURA] }));

    boton(html, 'Cambiar fechas').click();
    fixture.detectChanges();
    boton(html, 'Calcular cambio').click();
    fixture.detectChanges();

    expect(servicio.modificar).toHaveBeenCalledWith(
      FUTURA.localizador,
      { entrada: '2027-06-28', salida: '2027-07-02' },
      true,
    );
    expect(html.textContent).toContain('Coste adicional');
    expect(html.textContent).toContain('Quedan por pagar 510,00');

    boton(html, 'Confirmar cambio').click();
    fixture.detectChanges();

    expect(servicio.modificar).toHaveBeenLastCalledWith(
      FUTURA.localizador,
      { entrada: '2027-06-28', salida: '2027-07-02' },
      false,
    );
    expect(html.textContent).toContain('se ha actualizado');
  });

  it('cancela una reserva con el motivo indicado', async () => {
    const { fixture, html, servicio } = await crear(misReservasDePrueba({ futuras: [FUTURA] }));

    boton(html, 'Cancelar reserva').click();
    fixture.detectChanges();

    const motivo = html.querySelector<HTMLTextAreaElement>(`#motivo-${FUTURA.localizador}`)!;
    motivo.value = 'Cambio de planes';
    motivo.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    boton(html, 'Sí, cancelar la reserva').click();
    fixture.detectChanges();

    expect(servicio.cancelar).toHaveBeenCalledWith(FUTURA.localizador, 'Cambio de planes');
    expect(html.textContent).toContain('se ha cancelado');
  });

  it('lleva a pagar una reserva retenida, sin cambiar fechas ni justificante', async () => {
    const porPagar = reservaPorPagar('2026-12-21T11:10:00+01:00');
    const { fixture, html } = await crear(misReservasDePrueba({ futuras: [porPagar] }));

    expect(html.textContent).toContain('Pendiente de pago');
    expect(html.textContent).toContain('hasta las 11:10');
    const enlace = [...html.querySelectorAll('a')].find((a) => a.textContent?.includes('Pagar'))!;
    expect(enlace.getAttribute('href')).toBe(`/reserva/${porPagar.localizador}/pago`);
    expect(boton(html, 'Cambiar fechas')).toBeUndefined();
    expect(boton(html, 'Descargar justificante')).toBeUndefined();

    boton(html, 'Cancelar reserva').click();
    fixture.detectChanges();
    expect(html.textContent).not.toContain('se avisará por correo');
  });

  it('avisa de la devolución en curso al cancelar una reserva pagada con tarjeta', async () => {
    const pagada = reservaDePrueba({
      pago: { ...FUTURA.pago, metodo: 'TARJETA_TPVV', estado: 'PAGADO', pagado: 576, pendiente: 0 },
    });
    const datos = misReservasDePrueba({ futuras: [pagada] });
    const servicio = servicioDePrueba(datos);
    servicio.cancelar.mockReturnValue(
      of({ ...pagada, pago: { ...pagada.pago, pagado: 0, enDevolucion: 576 } }),
    );
    const { fixture, html } = await crear(datos, servicio);

    boton(html, 'Cancelar reserva').click();
    fixture.detectChanges();
    expect(html.textContent).toContain('Te devolveremos 576,00');
    boton(html, 'Sí, cancelar la reserva').click();
    fixture.detectChanges();

    expect(html.querySelector('.aviso')?.textContent).toMatch(/devolución de 576,00.* en curso/);
  });

  it('muestra un estado vacío cuando no hay reservas', async () => {
    const { html } = await crear();

    expect(html.textContent).toContain('No tienes próximas reservas');
  });
});
