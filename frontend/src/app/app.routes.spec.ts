import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Route, Router, provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from './app.routes';
import { Rol, SesionGuardada } from './seguridad/auth.modelos';
import { CLAVE_SESION } from './seguridad/auth.service';
import { LUCIA, respuestaToken } from './seguridad/datos-prueba';

/** Deja guardada una sesión del rol indicado, como si se hubiera iniciado antes. */
function conSesion(rol: Rol, caducada = false): void {
  const r = respuestaToken(false, { ...LUCIA, rol });
  const sesion: SesionGuardada = {
    token: r.accessToken,
    usuario: r.usuario,
    sesion: { ...r.sesion, caducaEn: caducada ? '2020-01-01T00:00:00Z' : r.sesion.caducaEn },
  };
  sessionStorage.setItem(CLAVE_SESION, JSON.stringify(sesion));
}

describe('Control de acceso por rol', () => {
  let harness: RouterTestingHarness;

  async function ir(url: string): Promise<string> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter(routes, withComponentInputBinding()),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    return TestBed.inject(Router).url;
  }

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });

  it('la web pública se ve sin iniciar sesión', async () => {
    expect(await ir('/habitaciones')).toBe('/habitaciones');
  });

  it('las instalaciones se ven sin iniciar sesión', async () => {
    expect(await ir('/instalaciones')).toBe('/instalaciones');
  });

  it('sin sesión, una zona privada lleva al inicio de sesión y recuerda a dónde se quería ir', async () => {
    expect(await ir('/mi-cuenta')).toBe('/iniciar-sesion?volver=%2Fmi-cuenta');
  });

  it('también protege las secciones de cada zona', async () => {
    expect(await ir('/admin/informes')).toBe('/iniciar-sesion?volver=%2Fadmin%2Finformes');
  });

  it('una sesión caducada cuenta como sin sesión', async () => {
    conSesion('WEBMASTER', true);
    expect(await ir('/admin')).toBe('/iniciar-sesion?volver=%2Fadmin');
  });

  it('un cliente entra en su zona y ve su panel', async () => {
    conSesion('CLIENTE');
    expect(await ir('/mi-cuenta')).toBe('/mi-cuenta');
    const html = harness.routeNativeElement as HTMLElement;
    expect(html.querySelector('h1')?.textContent).toContain('Hola, Lucía');
    expect(html.textContent).toContain('Mis reservas');
  });

  it('un cliente no puede entrar en recepción ni en administración', async () => {
    conSesion('CLIENTE');
    expect(await ir('/recepcion')).toBe('/acceso-denegado');
    TestBed.resetTestingModule();
    expect(await ir('/admin/usuarios')).toBe('/acceso-denegado');
    expect(
      (harness.routeNativeElement as HTMLElement).querySelector('a.boton')?.getAttribute('href'),
    ).toBe('/mi-cuenta');
  });

  it('recepción entra en su zona y en la de cliente, pero no en administración', async () => {
    conSesion('RECEPCION');
    expect(await ir('/recepcion')).toBe('/recepcion');
    TestBed.resetTestingModule();
    expect(await ir('/mi-cuenta')).toBe('/mi-cuenta');
    TestBed.resetTestingModule();
    expect(await ir('/admin')).toBe('/acceso-denegado');
  });

  it('el webmaster entra en las tres zonas (RNF-02)', async () => {
    conSesion('WEBMASTER');
    for (const url of ['/admin', '/recepcion/bloqueos', '/mi-cuenta/perfil']) {
      TestBed.resetTestingModule();
      expect(await ir(url)).toBe(url);
    }
  });

  it('el webmaster ve su panel y los mensajes; recepción no', async () => {
    conSesion('WEBMASTER');
    expect(await ir('/admin')).toBe('/admin');
    expect((harness.routeNativeElement as HTMLElement).textContent).toContain('Resumen del hotel');
    TestBed.resetTestingModule();
    expect(await ir('/admin/mensajes')).toBe('/admin/mensajes');
    expect((harness.routeNativeElement as HTMLElement).textContent).toContain(
      'Mensajes de contacto',
    );
    TestBed.resetTestingModule();
    expect(await ir('/admin/usuarios')).toBe('/admin/usuarios');
    expect((harness.routeNativeElement as HTMLElement).querySelector('h1')?.textContent).toBe(
      'Usuarios',
    );
    TestBed.resetTestingModule();
    conSesion('RECEPCION');
    expect(await ir('/admin/mensajes')).toBe('/acceso-denegado');
  });

  it('todas las rutas de las zonas privadas tienen su guard', () => {
    for (const path of ['mi-cuenta', 'recepcion', 'admin']) {
      const zona = routes.find((r) => r.path === path) as Route;
      expect(zona.canActivate?.length, path).toBe(1);
      expect(zona.canActivateChild?.length, path).toBe(1);
      expect(zona.children?.length, path).toBeGreaterThan(1);
    }
  });
});
