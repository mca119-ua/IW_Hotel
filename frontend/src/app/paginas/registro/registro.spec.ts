import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import {
  API_ACTIVACION_ESTADO,
  API_ACTIVACION_REENVIAR,
  API_ACTIVACION_SESION,
  API_REGISTRO,
  AuthService,
} from '../../seguridad/auth.service';
import { respuestaToken } from '../../seguridad/datos-prueba';
import { CLAVE_ESPERA } from '../../seguridad/espera-registro';
import { INTERVALO_ACTIVACION_MS, Registro } from './registro';

describe('Registro', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  async function abrir(url = '/registro'): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(
          [
            { path: 'registro', component: Registro },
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

  function rellenarDatos(html: HTMLElement): void {
    escribir(html, 'nombre', 'Carlos');
    escribir(html, 'apellidos', 'Navarro Gómez');
    escribir(html, 'fechaNacimiento', '1995-04-12');
    escribir(html, 'nacionalidad', 'Española');
    escribir(html, 'email', 'carlos.navarro@example.com');
    escribir(html, 'telefono', '+34 612 345 678');
    escribir(html, 'paisResidencia', 'España');
    escribir(html, 'codigoPostal', '03001');
    escribir(html, 'ciudad', 'Alicante');
    harness.detectChanges();
  }

  function rellenarValido(html: HTMLElement): void {
    rellenarDatos(html);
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
    expect(html.querySelector('#privacidad-error')?.textContent).toContain(
      'política de privacidad',
    );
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
    req.flush(
      { mensaje: 'Solicitud recibida', identificador: 'abc' },
      { status: 202, statusText: 'Accepted' },
    );
    harness.detectChanges();

    // Fuera de una reserva no se espera la activación
    http.expectNone(API_ACTIVACION_ESTADO);
    expect(html.textContent).not.toContain('Continuar con mi reserva');
    expect(sessionStorage.getItem(CLAVE_ESPERA)).toBeNull();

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
    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe(
      'carlos.navarro@example.com',
    );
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

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'conservado todos tus datos',
    );
    expect(html.querySelector('#telefono-error')?.textContent).toContain(
      'No es un teléfono válido.',
    );
    expect(html.querySelector('#fechaNacimiento-error')?.textContent).toContain(
      'Debe ser una fecha pasada.',
    );
    expect(html.querySelector<HTMLInputElement>('#nombre')!.value).toBe('Carlos');
    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe(
      'carlos.navarro@example.com',
    );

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

  describe('durante una reserva', () => {
    const RESERVA = '/reserva?tipoHabitacionId=2&entrada=2027-01-11&salida=2027-01-14&huespedes=2';
    const URL_REGISTRO = `/registro?volver=${encodeURIComponent(RESERVA)}`;

    beforeEach(() => {
      vi.useFakeTimers({
        toFake: ['setTimeout', 'clearTimeout', 'setInterval', 'clearInterval', 'Date'],
      });
    });
    afterEach(() => vi.useRealTimers());

    const casilla = (html: HTMLElement) => html.querySelector<HTMLInputElement>('#privacidad')!;
    const continuar = (html: HTMLElement) =>
      html.querySelector<HTMLButtonElement>('.continuar .enviar')!;

    function pasar(ms: number): void {
      vi.advanceTimersByTime(ms);
      harness.detectChanges();
    }

    function responderEstado(activada: boolean): void {
      const req = http.expectOne(API_ACTIVACION_ESTADO);
      expect(req.request.body).toEqual({ identificador: 'abc' });
      req.flush({ activada });
      harness.detectChanges();
    }

    /** Rellena, acepta la privacidad y responde a la primera consulta. */
    async function registrado(): Promise<HTMLElement> {
      const html = await abrir(URL_REGISTRO);
      rellenarDatos(html);
      casilla(html).click();
      harness.detectChanges();
      http.expectOne(API_REGISTRO).flush({ mensaje: 'Recibido', identificador: 'abc' });
      harness.detectChanges();
      pasar(0);
      responderEstado(false);
      return html;
    }

    it('la privacidad solo se puede aceptar con todos los datos, y al aceptarla se crea la cuenta', async () => {
      const html = await abrir(URL_REGISTRO);
      expect(casilla(html).disabled).toBe(true);
      expect(html.textContent).toContain('Completa todos los datos');
      expect(html.querySelector('button[type="submit"]')).toBeNull();
      expect(html.querySelector('.pie-enlace a')?.getAttribute('href')).toBe(
        `/iniciar-sesion?volver=${encodeURIComponent(RESERVA)}`,
      );

      rellenarDatos(html);
      expect(casilla(html).disabled).toBe(false);
      escribir(html, 'email', 'mal');
      harness.detectChanges();
      expect(casilla(html).disabled).toBe(true);
      escribir(html, 'email', 'carlos.navarro@example.com');
      harness.detectChanges();
      http.expectNone(API_REGISTRO);

      casilla(html).click();
      harness.detectChanges();
      const req = http.expectOne(API_REGISTRO);
      expect(req.request.body.privacidad).toBe(true);

      // Si falla, se desmarca sin borrar lo escrito y se puede volver a intentar
      req.flush(
        { detail: 'Revisa', errores: [{ campo: 'telefono', mensaje: 'no es un teléfono válido' }] },
        { status: 400, statusText: 'Bad Request' },
      );
      harness.detectChanges();
      expect(casilla(html).checked).toBe(false);
      expect(casilla(html).disabled).toBe(true);
      expect(html.querySelector('#privacidad-error')).toBeNull();
      escribir(html, 'telefono', '+34 600 111 222');
      harness.detectChanges();
      expect(casilla(html).disabled).toBe(false);
    });

    it('«Continuar con mi reserva» se activa solo y vuelve a la misma selección con la sesión iniciada', async () => {
      const html = await registrado();
      expect(continuar(html).disabled).toBe(true);

      // Un fallo de conexión no interrumpe la espera
      pasar(INTERVALO_ACTIVACION_MS);
      http.expectOne(API_ACTIVACION_ESTADO).error(new ProgressEvent('error'));
      pasar(INTERVALO_ACTIVACION_MS);
      responderEstado(true);
      expect(continuar(html).disabled).toBe(false);
      expect(html.textContent).toContain('Tu cuenta ya está activada');
      pasar(INTERVALO_ACTIVACION_MS * 3);
      http.expectNone(API_ACTIVACION_ESTADO);

      const navegar = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);
      continuar(html).click();
      const req = http.expectOne(API_ACTIVACION_SESION);
      expect(req.request.body).toEqual({ identificador: 'abc' });
      req.flush(respuestaToken(false));
      expect(TestBed.inject(AuthService).autenticado()).toBe(true);
      expect(navegar).toHaveBeenCalledWith(RESERVA);
      expect(sessionStorage.getItem(CLAVE_ESPERA)).toBeNull();
    });

    it('recupera la espera al recargar la página', async () => {
      sessionStorage.setItem(
        CLAVE_ESPERA,
        JSON.stringify({ correo: 'carlos@example.com', identificador: 'abc', volver: RESERVA }),
      );
      const html = await abrir(URL_REGISTRO);
      pasar(0);
      responderEstado(true);
      expect(continuar(html).disabled).toBe(false);
    });

    it('al corregir el correo deja de esperar y se vuelve a crear la cuenta con la misma selección', async () => {
      const html = await registrado();
      html.querySelector<HTMLButtonElement>('.acciones-confirmacion .secundario')!.click();
      harness.detectChanges();
      pasar(INTERVALO_ACTIVACION_MS * 2);
      http.expectNone(API_ACTIVACION_ESTADO);
      expect(html.querySelector<HTMLInputElement>('#nombre')!.value).toBe('Carlos');
      expect(casilla(html).checked).toBe(false);

      escribir(html, 'email', 'carlos@example.com');
      harness.detectChanges();
      casilla(html).click();
      http.expectOne(API_REGISTRO).flush({ mensaje: 'Recibido', identificador: 'def' });
      pasar(0);
      const req = http.expectOne(API_ACTIVACION_ESTADO);
      expect(req.request.body).toEqual({ identificador: 'def' });
      req.flush({ activada: false });
      expect(JSON.parse(sessionStorage.getItem(CLAVE_ESPERA)!)).toEqual({
        correo: 'carlos@example.com',
        identificador: 'def',
        volver: RESERVA,
      });
    });

    it('si el identificador ya no vale, deja de preguntar y ofrece iniciar sesión sin perder la reserva', async () => {
      const html = await registrado();
      pasar(INTERVALO_ACTIVACION_MS);
      http.expectOne(API_ACTIVACION_ESTADO).flush({}, { status: 410, statusText: 'Gone' });
      harness.detectChanges();
      expect(html.querySelector('.continuar')?.textContent).toContain('Inicia sesión');
      expect(html.querySelector('.pie-enlace a')?.getAttribute('href')).toContain('volver=');
      pasar(INTERVALO_ACTIVACION_MS * 2);
      http.expectNone(API_ACTIVACION_ESTADO);
    });

    it('ignora un «volver» externo', async () => {
      const html = await abrir('/registro?volver=https%3A%2F%2Fmalo.example%2Freserva');
      expect(html.querySelector('button[type="submit"]')).not.toBeNull();
      expect(html.querySelector('.pie-enlace a')?.getAttribute('href')).toBe('/iniciar-sesion');
    });
  });
});
