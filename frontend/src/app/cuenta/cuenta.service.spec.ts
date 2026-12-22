import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_CUENTA, CuentaService } from './cuenta.service';

describe('CuentaService', () => {
  let servicio: CuentaService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(CuentaService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lee y actualiza el perfil', () => {
    servicio.perfil().subscribe();
    const lectura = http.expectOne(`${API_CUENTA}/perfil`);
    expect(lectura.request.method).toBe('GET');
    lectura.flush({ id: 7, nombre: 'Lucía' });

    servicio.actualizarPerfil({ ciudad: 'Elda', aceptaBoletin: true }).subscribe();
    const cambio = http.expectOne(`${API_CUENTA}/perfil`);
    expect(cambio.request.method).toBe('PATCH');
    expect(cambio.request.body).toEqual({ ciudad: 'Elda', aceptaBoletin: true });
    cambio.flush({ id: 7, ciudad: 'Elda', aceptaBoletin: true });
  });

  it('pide el enlace para cambiar la contraseña', () => {
    servicio.pedirCambioContrasena().subscribe();
    const peticion = http.expectOne(`${API_CUENTA}/perfil/cambio-contrasena`);
    expect(peticion.request.method).toBe('POST');
    peticion.flush(null, { status: 202, statusText: 'Accepted' });
  });

  it('lista las sesiones y las cierra', () => {
    servicio.sesiones().subscribe();
    const lista = http.expectOne(`${API_CUENTA}/perfil/sesiones`);
    expect(lista.request.method).toBe('GET');
    lista.flush([]);

    servicio.cerrarSesion(12).subscribe();
    const una = http.expectOne(`${API_CUENTA}/perfil/sesiones/12`);
    expect(una.request.method).toBe('DELETE');
    una.flush(null);

    servicio.cerrarOtrasSesiones().subscribe();
    const otras = http.expectOne(`${API_CUENTA}/perfil/sesiones`);
    expect(otras.request.method).toBe('DELETE');
    otras.flush(null);
  });

  it('descarga los datos como blob', () => {
    servicio.descargarDatos().subscribe();
    const peticion = http.expectOne(`${API_CUENTA}/perfil/datos`);
    expect(peticion.request.method).toBe('GET');
    expect(peticion.request.responseType).toBe('blob');
    peticion.flush(new Blob(['{}'], { type: 'application/json' }));
  });

  it('elimina la cuenta', () => {
    servicio.eliminarCuenta().subscribe();
    const peticion = http.expectOne(`${API_CUENTA}/perfil`);
    expect(peticion.request.method).toBe('DELETE');
    peticion.flush(null, { status: 204, statusText: 'No Content' });
  });
});
