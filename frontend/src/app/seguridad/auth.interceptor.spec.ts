import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { authInterceptor } from './auth.interceptor';
import { API_TOKEN, AuthService } from './auth.service';
import { respuestaToken } from './datos-prueba';

describe('authInterceptor', () => {
  let http: HttpTestingController;
  let cliente: HttpClient;
  let auth: AuthService;

  beforeEach(() => {
    localStorage.clear();
    sessionStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    cliente = TestBed.inject(HttpClient);
    auth = TestBed.inject(AuthService);
  });

  afterEach(() => http.verify());

  function iniciarSesion(): void {
    auth.iniciarSesion('lucia.martinez@example.com', 'secreta', false).subscribe();
    const req = http.expectOne(API_TOKEN);
    expect(req.request.headers.has('Authorization')).toBe(false);
    req.flush(respuestaToken(false));
  }

  it('sin sesión no añade cabecera', () => {
    cliente.get('/api/v1/salas').subscribe();
    expect(http.expectOne('/api/v1/salas').request.headers.has('Authorization')).toBe(false);
  });

  it('con sesión añade el token a las llamadas a la API, pero no a otras direcciones', () => {
    iniciarSesion();

    cliente.get('/api/v1/auth/yo').subscribe();
    expect(http.expectOne('/api/v1/auth/yo').request.headers.get('Authorization')).toBe(
      'Bearer token-de-prueba',
    );

    cliente.get('https://otro-sitio.example/datos').subscribe();
    expect(
      http.expectOne('https://otro-sitio.example/datos').request.headers.has('Authorization'),
    ).toBe(false);
  });

  it('ante un 401 olvida la sesión y repite la petición sin token (las páginas públicas siguen funcionando)', () => {
    iniciarSesion();
    let datos: unknown;
    cliente.get('/api/v1/salas').subscribe((d) => (datos = d));

    http
      .expectOne((r) => r.url === '/api/v1/salas' && r.headers.has('Authorization'))
      .flush(null, {
        status: 401,
        statusText: 'Unauthorized',
      });
    expect(auth.autenticado()).toBe(false);
    http
      .expectOne((r) => r.url === '/api/v1/salas' && !r.headers.has('Authorization'))
      .flush([{ id: 1 }]);

    expect(datos).toEqual([{ id: 1 }]);
  });

  it('si sin token también da 401, lleva al inicio de sesión', () => {
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);
    iniciarSesion();
    let estado = 0;
    cliente.get('/api/v1/auth/yo').subscribe({ error: (e) => (estado = e.status) });

    http
      .expectOne((r) => r.headers.has('Authorization'))
      .flush(null, { status: 401, statusText: '' });
    http
      .expectOne((r) => !r.headers.has('Authorization'))
      .flush(null, { status: 401, statusText: '' });

    expect(estado).toBe(401);
    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion'], {
      queryParams: { motivo: 'caducada', volver: '/' },
    });
  });

  it('otros errores no cierran la sesión', () => {
    iniciarSesion();
    cliente.get('/api/v1/salas/99').subscribe({ error: () => undefined });
    http.expectOne('/api/v1/salas/99').flush(null, { status: 404, statusText: '' });

    expect(auth.autenticado()).toBe(true);
  });
});
