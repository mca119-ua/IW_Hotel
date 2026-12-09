import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { CuentaService } from '../../../cuenta/cuenta.service';
import {
  PERFIL_DE_PRUEBA,
  misReservasDePrueba,
  reservaDePrueba,
} from '../../../reservas/datos-prueba';
import { Reserva } from '../../../reservas/reservas.modelos';
import { ReservasService } from '../../../reservas/reservas.service';
import { AuthService } from '../../../seguridad/auth.service';
import { MiPrivacidad } from './mi-privacidad';

function servicioCuenta() {
  return {
    perfil: vi.fn(() => of(PERFIL_DE_PRUEBA)),
    descargarDatos: vi.fn(() => of(new Blob(['{}'], { type: 'application/json' }))),
    eliminarCuenta: vi.fn(() => of(undefined)),
  };
}

function servicioReservas(futuras: Reserva[] = []) {
  return {
    misReservas: vi.fn(() => of(misReservasDePrueba({ futuras }))),
  };
}

function boton(html: HTMLElement, texto: string): HTMLButtonElement | undefined {
  return [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
    b.textContent?.includes(texto),
  );
}

describe('MiPrivacidad', () => {
  async function crear(
    cuenta = servicioCuenta(),
    reservas = servicioReservas(),
    auth = { olvidarSesion: vi.fn() },
  ) {
    await TestBed.configureTestingModule({
      imports: [MiPrivacidad],
      providers: [
        provideRouter([]),
        { provide: CuentaService, useValue: cuenta },
        { provide: ReservasService, useValue: reservas },
        { provide: AuthService, useValue: auth },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(MiPrivacidad);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, cuenta, reservas, auth };
  }

  function confirmar(html: HTMLElement, fixture: { detectChanges: () => void }): void {
    boton(html, 'Eliminar mi cuenta')!.click();
    fixture.detectChanges();
    const input = html.querySelector<HTMLInputElement>('#confirmacion')!;
    input.value = 'ELIMINAR';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();
  }

  it('descarga los datos personales', async () => {
    vi.spyOn(URL, 'createObjectURL').mockReturnValue('blob:prueba');
    vi.spyOn(URL, 'revokeObjectURL').mockImplementation(() => undefined);
    const descarga = vi
      .spyOn(HTMLAnchorElement.prototype, 'click')
      .mockImplementation(() => undefined);
    const { fixture, html, cuenta } = await crear();

    boton(html, 'Descargar mis datos')!.click();
    fixture.detectChanges();

    expect(cuenta.descargarDatos).toHaveBeenCalled();
    expect(descarga).toHaveBeenCalled();
    expect(html.textContent).toContain('Se ha descargado una copia de tus datos');
  });

  it('bloquea la eliminación si hay reservas futuras', async () => {
    const { html } = await crear(servicioCuenta(), servicioReservas([reservaDePrueba()]));

    expect(html.textContent).toContain(
      'No puedes eliminar la cuenta mientras tengas reservas pendientes',
    );
    expect(html.textContent).toContain('IMP-2612-7KQ4ZP');
    expect(boton(html, 'Eliminar mi cuenta')).toBeUndefined();
  });

  it('exige escribir ELIMINAR y elimina la cuenta', async () => {
    const { fixture, html, cuenta, auth } = await crear();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    boton(html, 'Eliminar mi cuenta')!.click();
    fixture.detectChanges();

    const confirmarBoton = boton(html, 'Sí, eliminar mi cuenta')!;
    expect(confirmarBoton.disabled).toBe(true);

    const input = html.querySelector<HTMLInputElement>('#confirmacion')!;
    input.value = 'ELIMINAR';
    input.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    expect(confirmarBoton.disabled).toBe(false);
    confirmarBoton.click();
    fixture.detectChanges();

    expect(cuenta.eliminarCuenta).toHaveBeenCalled();
    expect(auth.olvidarSesion).toHaveBeenCalled();
    expect(navegar).toHaveBeenCalledWith(['/']);
  });

  it('explica el error 409 sin borrar la confirmación', async () => {
    const cuenta = servicioCuenta();
    cuenta.eliminarCuenta.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: { detail: 'La cuenta tiene reservas pendientes: IMP-2612-7KQ4ZP' },
          }),
      ),
    );
    const { fixture, html } = await crear(cuenta);

    confirmar(html, fixture);
    expect(boton(html, 'Sí, eliminar mi cuenta')!.disabled).toBe(false);
    boton(html, 'Sí, eliminar mi cuenta')!.click();
    fixture.detectChanges();

    expect(cuenta.eliminarCuenta).toHaveBeenCalled();
    expect(html.textContent).toContain('La cuenta tiene reservas pendientes');
    expect(html.querySelector<HTMLInputElement>('#confirmacion')?.value).toBe('ELIMINAR');
  });
});
