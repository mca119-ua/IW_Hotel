import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { API_ACTIVACION_REENVIAR, API_REGISTRO } from '../../seguridad/auth.service';
import { Registro } from './registro';

describe('Registro', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  async function abrir(): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'registro', component: Registro },
          { path: '**', children: [] },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create('/registro');
    return harness.routeNativeElement as HTMLElement;
  }

  function escribir(html: HTMLElement, id: string, valor: string): void {
    const input = html.querySelector<HTMLInputElement>(`#${id}`)!;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  }

  function rellenarValido(html: HTMLElement): void {
    escribir(html, 'nombre', 'Carlos');
    escribir(html, 'apellidos', 'Navarro Gómez');
    escribir(html, 'fechaNacimiento', '1995-04-12');
    escribir(html, 'nacionalidad', 'Española');
    escribir(html, 'email', 'carlos.navarro@example.com');
    escribir(html, 'telefono', '+34 612 345 678');
    escribir(html, 'paisResidencia', 'España');
    escribir(html, 'codigoPostal', '03001');
    escribir(html, 'ciudad', 'Alicante');
    html.querySelector<HTMLInputElement>('#privacidad')!.click();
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

  it('la casilla de privacidad viene sin marcar, enlaza a /privacidad y no deja enviar sin marcarla', async () => {
    const html = await abrir();
    const privacidad = html.querySelector<HTMLInputElement>('#privacidad')!;
    expect(privacidad.checked).toBe(false);
    expect(html.querySelector('a[href="/privacidad"]')).not.toBeNull();

    enviar(html);

    http.expectNone(API_REGISTRO);
    expect(html.querySelector('#nombre-error')?.textContent).toContain('Escribe tu nombre');
    expect(html.querySelector('#privacidad-error')?.textContent).toContain('política de privacidad');
    expect(html.querySelector('#email')?.getAttribute('aria-invalid')).toBe('true');
  });

  it('con datos válidos crea la cuenta, muestra «Revisa tu correo», permite reenviar y corregir el correo', async () => {
    const html = await abrir();
    rellenarValido(html);
    enviar(html);

    const req = http.expectOne(API_REGISTRO);
    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      nombre: 'Carlos',
      apellidos: 'Navarro Gómez',
      fechaNacimiento: '1995-04-12',
      nacionalidad: 'Española',
      email: 'carlos.navarro@example.com',
      telefono: '+34 612 345 678',
      paisResidencia: 'España',
      codigoPostal: '03001',
      ciudad: 'Alicante',
      aceptaBoletin: false,
      privacidad: true,
    });
    req.flush({ mensaje: 'Solicitud recibida' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();

    expect(html.querySelector('h1')?.textContent).toContain('Revisa tu correo');
    expect(html.textContent).toContain('carlos.navarro@example.com');

    // Reenviar enlace
    html.querySelector<HTMLButtonElement>('.acciones-confirmacion .enviar')!.click();
    harness.detectChanges();
    const reenvio = http.expectOne(API_ACTIVACION_REENVIAR);
    expect(reenvio.request.body).toEqual({ email: 'carlos.navarro@example.com' });
    reenvio.flush({ mensaje: 'Reenviado' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();
    expect(html.querySelector('.aviso')?.textContent).toContain('carlos.navarro@example.com');

    // Corregir correo conserva todos los datos escritos
    html.querySelector<HTMLButtonElement>('.acciones-confirmacion .secundario')!.click();
    harness.detectChanges();
    expect(html.querySelector<HTMLInputElement>('#nombre')!.value).toBe('Carlos');
    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe('carlos.navarro@example.com');
    expect(html.querySelector<HTMLInputElement>('#ciudad')!.value).toBe('Alicante');
  });

  it('muestra errores del servidor campo a campo desde «errores» sin borrar lo escrito', async () => {
    const html = await abrir();
    rellenarValido(html);
    enviar(html);

    http.expectOne(API_REGISTRO).flush(
      {
        title: 'Datos no válidos',
        detail: 'Revisa los campos indicados en «errores».',
        errores: [
          { campo: 'telefono', mensaje: 'no es un teléfono válido' },
          { campo: 'fechaNacimiento', mensaje: 'debe ser una fecha pasada' },
        ],
      },
      { status: 400, statusText: 'Bad Request' },
    );
    harness.detectChanges();

    expect(html.querySelector('[role="alert"]')?.textContent).toContain('conservado todos tus datos');
    expect(html.querySelector('#telefono-error')?.textContent).toContain('No es un teléfono válido.');
    expect(html.querySelector('#fechaNacimiento-error')?.textContent).toContain('Debe ser una fecha pasada.');
    expect(html.querySelector<HTMLInputElement>('#nombre')!.value).toBe('Carlos');
    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe('carlos.navarro@example.com');

    // Al editar el campo se limpia el error del servidor
    escribir(html, 'telefono', '+34 600 111 222');
    harness.detectChanges();
    expect(html.querySelector('#telefono-error')).toBeNull();
  });

  it('un campo mal rellenado en el cliente muestra el motivo y conserva el resto', async () => {
    const html = await abrir();
    rellenarValido(html);
    escribir(html, 'email', 'no-es-un-correo');
    enviar(html);

    http.expectNone(API_REGISTRO);
    expect(html.querySelector('#email-error')?.textContent).toContain('formato válido');
    expect(html.querySelector<HTMLInputElement>('#nombre')!.value).toBe('Carlos');
    expect(html.querySelector<HTMLInputElement>('#apellidos')!.value).toBe('Navarro Gómez');
  });
});
