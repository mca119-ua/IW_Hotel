import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import {
  API_ACTIVACION_REENVIAR,
  API_ACTIVAR,
  API_ENLACE,
  API_NUEVA_CONTRASENA,
} from '../../seguridad/auth.service';
import { guardarEspera } from '../../seguridad/espera-registro';
import { ElegirContrasena } from './elegir-contrasena';

describe('ElegirContrasena', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  async function abrir(url: string): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(
          [
            { path: 'activar', component: ElegirContrasena, data: { modo: 'activacion' } },
            {
              path: 'nueva-contrasena',
              component: ElegirContrasena,
              data: { modo: 'recuperacion' },
            },
            { path: '**', children: [] },
          ],
          withComponentInputBinding(),
        ),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create(url);
    return harness.routeNativeElement as HTMLElement;
  }

  function escribir(html: HTMLElement, id: string, valor: string): void {
    const input = html.querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  }

  function enviar(html: HTMLElement): void {
    html.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    harness.detectChanges();
  }

  afterEach(() => {
    http.verify();
    sessionStorage.clear();
  });

  it('si el registro se hizo en esta pestaña durante una reserva, al activar permite continuarla', async () => {
    const volver = '/reserva?tipoHabitacionId=2&entrada=2027-01-11&salida=2027-01-14';
    guardarEspera({ correo: 'carlos@example.com', identificador: 'abc', volver });
    const html = await abrir('/activar?token=tok-act');
    http.expectOne(API_ENLACE).flush({
      tipo: 'ACTIVACION',
      nombre: 'Carlos',
      email: 'carlos@example.com',
      caducaEn: '2026-12-11T12:00:00Z',
    });
    harness.detectChanges();
    escribir(html, 'password', 'Imperial2027!');
    escribir(html, 'confirmarPassword', 'Imperial2027!');
    enviar(html);
    http.expectOne(API_ACTIVAR).flush(null);
    harness.detectChanges();

    const enlace = html.querySelector<HTMLAnchorElement>('.enlace-boton')!;
    expect(enlace.textContent).toContain('Continuar con mi reserva');
    expect(enlace.getAttribute('href')).toBe(`/registro?volver=${encodeURIComponent(volver)}`);
  });

  it('en /activar comprueba el enlace, valida ambas contraseñas, permite mostrar y muestra «Cuenta activada»', async () => {
    const html = await abrir('/activar?token=tok-act');

    const reqEnlace = http.expectOne(API_ENLACE);
    expect(reqEnlace.request.body).toEqual({ token: 'tok-act' });
    reqEnlace.flush({
      tipo: 'ACTIVACION',
      nombre: 'Carlos',
      email: 'carlos@example.com',
      caducaEn: '2026-12-11T12:00:00Z',
    });
    harness.detectChanges();

    expect(html.textContent).toContain('Carlos');
    expect(html.querySelector('#password')?.getAttribute('type')).toBe('password');
    html.querySelector<HTMLButtonElement>('.mostrar')!.click();
    harness.detectChanges();
    expect(html.querySelector('#password')?.getAttribute('type')).toBe('text');

    // Contraseñas distintas no se envían
    escribir(html, 'password', 'Imperial2027!');
    escribir(html, 'confirmarPassword', 'Otra2027!');
    enviar(html);
    http.expectNone(API_ACTIVAR);
    expect(html.querySelector('#confirmar-error')?.textContent).toContain('no coinciden');

    // Contraseñas válidas e iguales activan la cuenta
    escribir(html, 'confirmarPassword', 'Imperial2027!');
    enviar(html);
    const reqActivar = http.expectOne(API_ACTIVAR);
    expect(reqActivar.request.body).toEqual({ token: 'tok-act', password: 'Imperial2027!' });
    reqActivar.flush(null, { status: 204, statusText: 'No Content' });
    harness.detectChanges();

    expect(html.querySelector('h1')?.textContent).toContain('Cuenta activada');
    expect(html.querySelector('a[href="/iniciar-sesion"]')).not.toBeNull();
  });

  it('en /activar si el enlace ha caducado o se ha usado lo explica y ofrece pedir otro', async () => {
    const html = await abrir('/activar?token=caducado');
    http.expectOne(API_ENLACE).flush({}, { status: 410, statusText: 'Gone' });
    harness.detectChanges();

    expect(html.querySelector('h1')?.textContent).toContain('no es válido');
    escribir(html, 'email-reenvio', 'carlos@example.com');
    enviar(html);

    const req = http.expectOne(API_ACTIVACION_REENVIAR);
    expect(req.request.body).toEqual({ email: 'carlos@example.com' });
    req.flush({ mensaje: 'Reenviado' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();

    expect(html.querySelector('.aviso')?.textContent).toContain('carlos@example.com');
  });

  it('en /nueva-contrasena guarda la nueva contraseña y redirige al login con «Contraseña cambiada»', async () => {
    const html = await abrir('/nueva-contrasena?token=tok-rec');
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate');

    http.expectOne(API_ENLACE).flush({
      tipo: 'RECUPERACION',
      nombre: 'Lucía',
      email: 'lucia@example.com',
      caducaEn: '2026-12-10T12:15:00Z',
    });
    harness.detectChanges();

    escribir(html, 'password', 'Nueva2028!');
    escribir(html, 'confirmarPassword', 'Nueva2028!');
    enviar(html);

    const req = http.expectOne(API_NUEVA_CONTRASENA);
    expect(req.request.body).toEqual({ token: 'tok-rec', password: 'Nueva2028!' });
    req.flush(null, { status: 204, statusText: 'No Content' });

    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion'], {
      queryParams: { motivo: 'contrasena-cambiada' },
    });
  });

  it('en /nueva-contrasena un enlace usado o sin token ofrece pedir otro en /recuperar-contrasena', async () => {
    const html = await abrir('/nueva-contrasena');
    http.expectNone(API_ENLACE);

    expect(html.querySelector('h1')?.textContent).toContain('no es válido');
    expect(html.querySelector('a[href="/recuperar-contrasena"]')).not.toBeNull();
  });
});
