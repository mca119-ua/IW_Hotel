import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { API_RECUPERAR } from '../../seguridad/auth.service';
import { RecuperarContrasena, SEGUNDOS_REENVIO } from './recuperar-contrasena';

describe('RecuperarContrasena', () => {
  let http: HttpTestingController;
  let harness: RouterTestingHarness;

  async function abrir(): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'recuperar-contrasena', component: RecuperarContrasena },
          { path: '**', children: [] },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    harness = await RouterTestingHarness.create('/recuperar-contrasena');
    return harness.routeNativeElement as HTMLElement;
  }

  function escribir(html: HTMLElement, valor: string): void {
    const input = html.querySelector<HTMLInputElement>('#email')!;
    input.value = valor;
    input.dispatchEvent(new Event('input'));
  }

  function enviar(html: HTMLElement): void {
    html.querySelector<HTMLFormElement>('form')!.dispatchEvent(new Event('submit'));
    harness.detectChanges();
  }

  afterEach(() => {
    vi.useRealTimers();
    http.verify();
  });

  it('no envía si el correo falta o no es válido', async () => {
    const html = await abrir();
    enviar(html);

    http.expectNone(API_RECUPERAR);
    expect(html.querySelector('#email-error')?.textContent).toContain('Escribe tu correo');

    escribir(html, 'no-valido');
    enviar(html);
    http.expectNone(API_RECUPERAR);
    expect(html.querySelector('#email-error')?.textContent).toContain('formato válido');
  });

  it('muestra «Revisa tu correo» con respuesta neutra, caducidad de 15 minutos y reenvío con cuenta atrás', async () => {
    vi.useFakeTimers();
    const html = await abrir();
    escribir(html, 'noexiste@example.com');
    enviar(html);

    const req = http.expectOne(API_RECUPERAR);
    expect(req.request.body).toEqual({ email: 'noexiste@example.com' });
    req.flush({ mensaje: 'Neutro' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();

    expect(html.querySelector('h1')?.textContent).toContain('Revisa tu correo');
    expect(html.textContent).toContain('Si existe una cuenta asociada');
    expect(html.textContent).toContain('15 minutos');

    const botonReenviar = html.querySelector<HTMLButtonElement>('.acciones .enviar')!;
    expect(botonReenviar.disabled).toBe(true);
    expect(botonReenviar.textContent).toContain(`${SEGUNDOS_REENVIO} s`);

    vi.advanceTimersByTime(SEGUNDOS_REENVIO * 1000);
    harness.detectChanges();
    expect(botonReenviar.disabled).toBe(false);
    expect(botonReenviar.textContent).toContain('Reenviar enlace');

    botonReenviar.click();
    harness.detectChanges();
    http
      .expectOne(API_RECUPERAR)
      .flush({ mensaje: 'Neutro' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();
    expect(html.querySelector('.aviso')?.textContent).toContain('noexiste@example.com');
  });

  it('permite volver atrás para usar otro correo conservando el anterior', async () => {
    const html = await abrir();
    escribir(html, 'lucia.martinez@example.com');
    enviar(html);
    http
      .expectOne(API_RECUPERAR)
      .flush({ mensaje: 'Neutro' }, { status: 202, statusText: 'Accepted' });
    harness.detectChanges();

    html.querySelector<HTMLButtonElement>('.acciones .secundario')!.click();
    harness.detectChanges();

    expect(html.querySelector<HTMLInputElement>('#email')!.value).toBe(
      'lucia.martinez@example.com',
    );
  });
});
