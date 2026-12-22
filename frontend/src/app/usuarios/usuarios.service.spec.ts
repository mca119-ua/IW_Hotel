import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { PeticionUsuario } from './usuarios.modelos';
import { API_USUARIOS, UsuariosService } from './usuarios.service';

const PETICION: PeticionUsuario = {
  nombre: 'Nuria',
  apellidos: 'Campos',
  email: 'nuria@hotel.example',
  rol: 'RECEPCION',
  telefono: '',
  fechaNacimiento: null,
  nacionalidad: '',
  paisResidencia: '',
  codigoPostal: '',
  ciudad: '',
};

describe('UsuariosService', () => {
  function crear() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    return {
      servicio: TestBed.inject(UsuariosService),
      http: TestBed.inject(HttpTestingController),
    };
  }

  it('lista con los filtros que tienen valor', () => {
    const { servicio, http } = crear();
    servicio.listar({ rol: 'CLIENTE', buscar: '  lucía ' }).subscribe();
    servicio.listar({ estado: 'DESACTIVADO', buscar: '  ' }).subscribe();

    http
      .expectOne({ method: 'GET', url: `${API_USUARIOS}?rol=CLIENTE&buscar=luc%C3%ADa` })
      .flush([]);
    http.expectOne({ method: 'GET', url: `${API_USUARIOS}?estado=DESACTIVADO` }).flush([]);
    http.verify();
  });

  it('crea, modifica, cambia el estado, envía el enlace y borra', () => {
    const { servicio, http } = crear();
    servicio.crear(PETICION).subscribe();
    servicio.actualizar(4, PETICION).subscribe();
    servicio.cambiarEstado(4, 'DESACTIVADO').subscribe();
    servicio.enviarEnlace(4).subscribe();
    servicio.borrar(4).subscribe();

    expect(http.expectOne({ method: 'POST', url: API_USUARIOS }).request.body).toEqual(PETICION);
    expect(http.expectOne({ method: 'PUT', url: `${API_USUARIOS}/4` }).request.body).toEqual(
      PETICION,
    );
    expect(
      http.expectOne({ method: 'PATCH', url: `${API_USUARIOS}/4/estado` }).request.body,
    ).toEqual({
      estado: 'DESACTIVADO',
    });
    http.expectOne({ method: 'POST', url: `${API_USUARIOS}/4/enlace` });
    http.expectOne({ method: 'DELETE', url: `${API_USUARIOS}/4` });
    http.verify();
  });
});
