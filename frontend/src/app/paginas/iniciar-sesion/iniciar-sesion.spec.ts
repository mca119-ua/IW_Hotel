import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { API_TOKEN } from '../../seguridad/auth.service';
import { LUCIA, respuestaToken } from '../../seguridad/datos-prueba';
import { IniciarSesion } from './iniciar-sesion';

describe('IniciarSesion', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  async function abrir(url = '/iniciar-sesion'): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(
          [
            { path: 'iniciar-sesion', component: IniciarSesion },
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

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });

  afterEach(() => http.verify());

  it('conserva la reserva a medias al pasar al registro, pero no una dirección externa', async () => {
    const html = await abrir('/iniciar-sesion?volver=%2Freserva%3FsalaId%3D4');
    const enlace = () => html.querySelector('.registro a')?.getAttribute('href');
    expect(enlace()).toBe('/registro?volver=%2Freserva%3FsalaId%3D4');

    await harness.navigateByUrl('/iniciar-sesion?volver=%2F%2Fmalo.example');
    expect(enlace()).toBe('/registro');
  });

  it('no envía el formulario vacío y explica qué falta', async () => {
    const html = await abrir();
    enviar(html);

    http.expectNone(API_TOKEN);
    expect(html.querySelector('#email-error')?.textContent).toContain('Escribe tu correo');
    expect(html.querySelector('#password-error')?.textContent).toContain('Escribe tu contraseña');
    expect(html.querySelector('#email')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('con credenciales incorrectas muestra el error genérico, conserva el correo y vacía la contraseña', async () => {
    const html = await abrir();
    escribir(html, 'email', 'lucia.martinez@example.com');
    escribir(html, 'password', 'mal');
    enviar(html);

    http.expectOne(API_TOKEN).flush({}, { status: 401, statusText: 'Unauthorized' });
    harness.detectChanges();

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'El correo o la contraseña no son correctos',
    );
    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe(
      'lucia.martinez@example.com',
    );
    expect(html.querySelector<HTMLInputElement>('#password')!.value).toBe('');
    expect(html.querySelector('#password-error')).toBeNull(); // basta con el mensaje general
  });

  it('al entrar lleva al panel de su rol y envía «Recordarme»', async () => {
    const html = await abrir();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    escribir(html, 'email', 'lucia.martinez@example.com');
    escribir(html, 'password', 'secreta');
    html.querySelector<HTMLInputElement>('input[type="checkbox"]')!.click();
    enviar(html);

    const req = http.expectOne(API_TOKEN);
    expect(req.request.body.recordar).toBe(true);
    req.flush(respuestaToken(true, LUCIA));

    expect(navegar).toHaveBeenCalledWith('/mi-cuenta');
  });

  it('vuelve a la página que se pedía, pero nunca a otro sitio web', async () => {
    let html = await abrir('/iniciar-sesion?volver=%2Fhabitaciones%2F3');
    let navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    escribir(html, 'email', 'lucia.martinez@example.com');
    escribir(html, 'password', 'secreta');
    enviar(html);
    http.expectOne(API_TOKEN).flush(respuestaToken(false));
    expect(navegar).toHaveBeenCalledWith('/habitaciones/3');

    TestBed.resetTestingModule();
    sessionStorage.clear();
    html = await abrir('/iniciar-sesion?volver=%2F%2Fsitio-malicioso.example');
    navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl');
    escribir(html, 'email', 'lucia.martinez@example.com');
    escribir(html, 'password', 'secreta');
    enviar(html);
    http.expectOne(API_TOKEN).flush(respuestaToken(false));
    expect(navegar).toHaveBeenCalledWith('/mi-cuenta');
  });

  it('explica por qué se llega aquí (cierre de sesión o inactividad)', async () => {
    const html = await abrir('/iniciar-sesion?motivo=inactividad');
    expect(html.querySelector('[role="status"]')?.textContent).toContain('por inactividad');
  });

  it('el botón «Mostrar» enseña la contraseña', async () => {
    const html = await abrir();
    const boton = html.querySelector<HTMLButtonElement>('.mostrar')!;
    expect(html.querySelector('#password')?.getAttribute('type')).toBe('password');

    boton.click();
    harness.detectChanges();

    expect(html.querySelector('#password')?.getAttribute('type')).toBe('text');
    expect(boton.getAttribute('aria-pressed')).toBe('true');
  });
});
