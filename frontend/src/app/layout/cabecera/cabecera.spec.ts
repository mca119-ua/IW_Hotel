import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { API_LOGOUT, API_TOKEN, AuthService } from '../../seguridad/auth.service';
import { LUCIA, respuestaToken } from '../../seguridad/datos-prueba';
import { Cabecera } from './cabecera';

describe('Cabecera', () => {
  let http: HttpTestingController;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      imports: [Cabecera],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  async function conSesion(): Promise<HTMLElement> {
    TestBed.inject(AuthService).iniciarSesion(LUCIA.email, 'secreta', false).subscribe();
    http.expectOne(API_TOKEN).flush(respuestaToken(false));
    const fixture = TestBed.createComponent(Cabecera);
    await fixture.whenStable();
    return fixture.nativeElement as HTMLElement;
  }

  it('sin sesión ofrece iniciar sesión y registrarse', async () => {
    const fixture = TestBed.createComponent(Cabecera);
    await fixture.whenStable();
    const textos = [...(fixture.nativeElement as HTMLElement).querySelectorAll('.cuenta a')].map(
      (a) => a.textContent?.trim(),
    );
    expect(textos).toEqual(['Iniciar sesión', 'Registrarse']);
  });

  it('con sesión muestra el nombre y un menú con «Mi cuenta» y «Cerrar sesión»', async () => {
    const html = await conSesion();
    const boton = html.querySelector<HTMLButtonElement>('.usuario')!;
    expect(html.querySelector('.cuenta')).toBeNull();
    expect(boton.textContent).toContain('Lucía');
    expect(boton.getAttribute('aria-expanded')).toBe('false');

    boton.click();
    TestBed.tick();

    expect(boton.getAttribute('aria-expanded')).toBe('true');
    const opciones = [...html.querySelectorAll('#menu-cuenta li')].map((li) =>
      li.textContent?.trim(),
    );
    expect(opciones).toEqual(['Mi cuenta', 'Cerrar sesión']);
    expect(html.querySelector('#menu-cuenta a')?.getAttribute('href')).toBe('/mi-cuenta');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    TestBed.tick();
    expect(html.querySelector('#menu-cuenta')).toBeNull();
  });

  it('el menú del webmaster ofrece las tres zonas (RNF-02)', async () => {
    TestBed.inject(AuthService).iniciarSesion('elena@hotel.example', 'secreta', false).subscribe();
    http
      .expectOne(API_TOKEN)
      .flush(respuestaToken(false, { ...LUCIA, nombre: 'Elena', rol: 'WEBMASTER' }));
    const fixture = TestBed.createComponent(Cabecera);
    await fixture.whenStable();
    const html = fixture.nativeElement as HTMLElement;

    html.querySelector<HTMLButtonElement>('.usuario')!.click();
    TestBed.tick();

    const opciones = [...html.querySelectorAll('#menu-cuenta li')].map((li) =>
      li.textContent?.trim(),
    );
    expect(opciones).toEqual(['Administración', 'Recepción', 'Mi cuenta', 'Cerrar sesión']);
  });

  it('cerrar sesión avisa al servidor y lleva al acceso con el mensaje «Has cerrado sesión»', async () => {
    const html = await conSesion();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    html.querySelector<HTMLButtonElement>('.usuario')!.click();
    TestBed.tick();

    html.querySelector<HTMLButtonElement>('#menu-cuenta button')!.click();
    http.expectOne(API_LOGOUT).flush(null, { status: 204, statusText: 'No Content' });

    expect(TestBed.inject(AuthService).autenticado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion'], {
      queryParams: { motivo: 'cierre' },
    });
  });
});
