import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Subject, of, throwError } from 'rxjs';
import { reservaDePrueba, reservaPorPagar } from '../../reservas/datos-prueba';
import { Reserva } from '../../reservas/reservas.modelos';
import { ReservasService } from '../../reservas/reservas.service';
import { AuthService } from '../../seguridad/auth.service';
import { LUCIA } from '../../seguridad/datos-prueba';
import { PagoReservaTarjeta } from './pago-reserva';

const LOCALIZADOR = 'IMP-2612-7KQ4ZP';
const AHORA = new Date('2026-12-21T10:00:00Z');
const PENDIENTE = reservaPorPagar('2026-12-21T11:10:00+01:00'); // 10 minutos después
const RECHAZADA: Reserva = { ...PENDIENTE, pago: { ...PENDIENTE.pago, estado: 'RECHAZADO' } };
const PAGADA = reservaDePrueba({
  pago: {
    ...PENDIENTE.pago,
    estado: 'PAGADO',
    pagado: 576,
    pendiente: 0,
    caducaEn: null,
  },
});
const CADUCADA = reservaDePrueba({
  estado: 'CANCELADA',
  pago: { ...PENDIENTE.pago, estado: 'CANCELADO', pendiente: 0, caducaEn: null },
});

function fallo(status: number, detail?: string) {
  return throwError(() => new HttpErrorResponse({ status, error: detail ? { detail } : null }));
}

describe('PagoReservaTarjeta', () => {
  beforeEach(() => {
    vi.useFakeTimers({ now: AHORA });
  });

  afterEach(() => vi.useRealTimers());

  function crear(reserva: Reserva = PENDIENTE) {
    const reservas = {
      consultar: vi.fn(() => of(reserva)),
      pagar: vi.fn(() => of(PAGADA)),
      cancelar: vi.fn(() => of(CADUCADA)),
    };
    return { reservas, ...abrir(reservas) };
  }

  function abrir(reservas: object) {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ReservasService, useValue: reservas },
        { provide: AuthService, useValue: { usuario: () => LUCIA } },
      ],
    });
    const fixture = TestBed.createComponent(PagoReservaTarjeta);
    fixture.componentRef.setInput('localizador', LOCALIZADOR);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const boton = (texto: string) =>
      [...html.querySelectorAll('button')].find((b) => b.textContent?.includes(texto));
    const pulsar = (texto: string) => {
      boton(texto)!.click();
      fixture.detectChanges();
    };
    const pasar = (segundos: number) => {
      vi.advanceTimersByTime(segundos * 1000);
      fixture.detectChanges();
    };
    const elegirRechazada = () => {
      html.querySelectorAll<HTMLInputElement>('input[name="tarjeta"]')[1].click();
      fixture.detectChanges();
    };
    return { fixture, html, boton, pulsar, pasar, elegirRechazada };
  }

  it('muestra la reserva y la cuenta atrás, sin pedir datos de tarjeta', () => {
    const { html, reservas, pasar } = crear();

    expect(reservas.consultar).toHaveBeenCalledWith(LOCALIZADOR);
    expect(html.textContent).toContain(LOCALIZADOR);
    expect(html.textContent).toContain('hasta las 11:10');
    expect(html.querySelector('.reloj')?.textContent).toBe('10:00');
    expect(html.querySelectorAll('input:not([type="radio"])')).toHaveLength(0);

    pasar(65);
    expect(html.querySelector('.reloj')?.textContent).toBe('8:55');
    expect(reservas.consultar).toHaveBeenCalledTimes(1);
  });

  it('confirma la reserva al aceptarse la tarjeta', () => {
    const { html, reservas, pulsar } = crear();

    pulsar('Pagar 576');

    expect(reservas.pagar).toHaveBeenCalledWith(LOCALIZADOR, 'ACEPTADA');
    expect(html.textContent).toContain('¡Listo, Lucía!');
    expect(html.textContent).toContain('Te hemos enviado un correo');
    expect(html.textContent).toContain('Tarjeta · pagado');
  });

  it('no deja pagar dos veces mientras se cobra', () => {
    const { reservas, pulsar, boton } = crear();
    reservas.pagar.mockReturnValue(new Subject<Reserva>());

    pulsar('Pagar 576');

    expect(boton('Pagando…')!.disabled).toBe(true);
    expect(boton('No pagar')!.disabled).toBe(true);
  });

  it('permite reintentar si la tarjeta se rechaza', () => {
    const { html, reservas, pulsar, elegirRechazada } = crear();
    reservas.pagar.mockReturnValueOnce(of(RECHAZADA));

    elegirRechazada();
    pulsar('Pagar 576');

    expect(reservas.pagar).toHaveBeenLastCalledWith(LOCALIZADOR, 'RECHAZADA');
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('ha sido rechazada');
    expect(html.textContent).toContain('volver a intentarlo');

    pulsar('Pagar 576');
    expect(html.textContent).toContain('¡Listo, Lucía!');
  });

  it.each([503, 0])('tras un error %i avisa de que repetir es seguro', (status) => {
    const { html, reservas, pulsar } = crear();
    reservas.pagar.mockReturnValueOnce(fallo(status));

    pulsar('Pagar 576');
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('no se cobra dos veces');

    pulsar('Pagar 576');
    expect(html.textContent).toContain('¡Listo, Lucía!');
  });

  it('se entera solo si el cobro sin respuesta se había hecho', () => {
    const { html, reservas, pulsar, pasar } = crear();
    reservas.pagar.mockReturnValueOnce(fallo(503));
    pulsar('Pagar 576');

    reservas.consultar.mockReturnValue(of(PAGADA));
    pasar(6);

    expect(html.textContent).toContain('¡Listo, Lucía!');
  });

  it('al terminar el plazo deja de ofrecer el pago y espera a que se libere el espacio', () => {
    const { html, reservas, boton, pasar } = crear();

    pasar(600);
    expect(html.textContent).toContain('Ha terminado el plazo');
    expect(boton('Pagar')).toBeUndefined();

    reservas.consultar.mockReturnValue(of(CADUCADA));
    pasar(6);
    expect(html.textContent).toContain('no llegó a pagarse');
    const enlace = [...html.querySelectorAll('a')].find((a) =>
      a.textContent?.includes('Volver a reservar'),
    )!;
    expect(enlace.getAttribute('href')).toContain('tipoHabitacionId=2');
    expect(enlace.getAttribute('href')).toContain('entrada=2027-06-28');

    const consultas = reservas.consultar.mock.calls.length;
    pasar(60);
    expect(reservas.consultar).toHaveBeenCalledTimes(consultas);
  });

  it('con un 409 muestra cómo ha quedado la reserva', () => {
    const { html, reservas, pulsar } = crear();
    reservas.pagar.mockReturnValue(fallo(409, 'El plazo para pagar ha terminado.'));
    reservas.consultar.mockReturnValue(of(CADUCADA));

    pulsar('Pagar 576');

    expect(html.textContent).toContain('no llegó a pagarse');
  });

  it('con la sesión caducada permite volver a este pago', () => {
    const { html, reservas, pulsar } = crear();
    reservas.pagar.mockReturnValue(fallo(401));

    pulsar('Pagar 576');

    const enlace = html.querySelector('[role="alert"] a')!;
    expect(decodeURIComponent(enlace.getAttribute('href')!)).toContain(
      `volver=/reserva/${LOCALIZADOR}/pago`,
    );
  });

  it('permite abandonar el pago', () => {
    const { html, reservas, pulsar } = crear();

    pulsar('No pagar y cancelar');

    expect(reservas.cancelar).toHaveBeenCalledWith(LOCALIZADOR);
    expect(html.textContent).toContain('Has cancelado la reserva');
  });

  it('avisa si la reserva no existe', () => {
    const { html } = abrir({ consultar: () => fallo(404) });

    expect(html.textContent).toContain('No tienes ninguna reserva con el localizador');
  });
});
