import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { SesionGuardada, UsuarioActual } from './auth.modelos';
import { API_LOGOUT, API_TOKEN, AuthService, CLAVE_SESION } from './auth.service';
import { LUCIA, respuestaToken } from './datos-prueba';

describe('AuthService', () => {
  let http: HttpTestingController;

  function crear(): AuthService {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthService);
  }

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
  });

  afterEach(() => http.verify());

  it('sin «Recordarme» guarda la sesión en sessionStorage', () => {
    const auth = crear();
    let usuario: UsuarioActual | undefined;
    auth
      .iniciarSesion(' lucia.martinez@example.com ', 'secreta', false)
      .subscribe((u) => (usuario = u));

    const req = http.expectOne(API_TOKEN);
    expect(req.request.body).toEqual({
      email: 'lucia.martinez@example.com',
      password: 'secreta',
      recordar: false,
    });
    req.flush(respuestaToken(false));

    expect(usuario).toEqual(LUCIA);
    expect(auth.autenticado()).toBe(true);
    expect(auth.token()).toBe('token-de-prueba');
    expect(sessionStorage.getItem(CLAVE_SESION)).toContain('token-de-prueba');
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
  });

  it('con «Recordarme» guarda la sesión en localStorage', () => {
    const auth = crear();
    auth.iniciarSesion('lucia.martinez@example.com', 'secreta', true).subscribe();
    http.expectOne(API_TOKEN).flush(respuestaToken(true));

    expect(localStorage.getItem(CLAVE_SESION)).toContain('token-de-prueba');
    expect(sessionStorage.getItem(CLAVE_SESION)).toBeNull();
    expect(auth.sesion()?.inactividadMaximaSegundos).toBeNull();
  });

  it('con credenciales incorrectas no guarda nada y propaga el 401', () => {
    const auth = crear();
    let estado = 0;
    auth
      .iniciarSesion('lucia.martinez@example.com', 'mal', false)
      .subscribe({ error: (e) => (estado = e.status) });
    http
      .expectOne(API_TOKEN)
      .flush({ detail: 'Correo o contraseña incorrectos.' }, { status: 401, statusText: '' });

    expect(estado).toBe(401);
    expect(auth.autenticado()).toBe(false);
  });

  it('recupera la sesión guardada al cargar la web', () => {
    const r = respuestaToken(true);
    const guardada: SesionGuardada = { token: r.accessToken, usuario: r.usuario, sesion: r.sesion };
    localStorage.setItem(CLAVE_SESION, JSON.stringify(guardada));

    const auth = crear();

    expect(auth.usuario()?.nombre).toBe('Lucía');
  });

  it('descarta una sesión guardada que ya ha caducado o no es válida', () => {
    const r = respuestaToken(false);
    sessionStorage.setItem(
      CLAVE_SESION,
      JSON.stringify({
        token: 'viejo',
        usuario: r.usuario,
        sesion: { ...r.sesion, caducaEn: '2020-01-01T00:00:00Z' },
      }),
    );
    localStorage.setItem(CLAVE_SESION, '{no es json');

    const auth = crear();

    expect(auth.autenticado()).toBe(false);
    expect(sessionStorage.getItem(CLAVE_SESION)).toBeNull();
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
  });

  it('cerrar sesión avisa al servidor y olvida la sesión, aunque el servidor falle', () => {
    const auth = crear();
    auth.iniciarSesion('lucia.martinez@example.com', 'secreta', true).subscribe();
    http.expectOne(API_TOKEN).flush(respuestaToken(true));

    let terminado = false;
    auth.cerrarSesion().subscribe(() => (terminado = true));
    http.expectOne(API_LOGOUT).flush('error', { status: 500, statusText: '' });

    expect(terminado).toBe(true);
    expect(auth.autenticado()).toBe(false);
    expect(localStorage.getItem(CLAVE_SESION)).toBeNull();
  });

  it('los roles son jerárquicos y cada uno tiene su panel', () => {
    const auth = crear();
    auth.iniciarSesion('elena@hotel.example', 'secreta', false).subscribe();
    http.expectOne(API_TOKEN).flush(respuestaToken(false, { ...LUCIA, rol: 'RECEPCION' }));

    expect(auth.tieneRol('CLIENTE')).toBe(true);
    expect(auth.tieneRol('RECEPCION')).toBe(true);
    expect(auth.tieneRol('WEBMASTER')).toBe(false);
    expect(auth.panel()).toBe('/recepcion');
    expect(auth.panel({ ...LUCIA, rol: 'WEBMASTER' })).toBe('/admin');
    expect(auth.panel(LUCIA)).toBe('/mi-cuenta');
  });
});
