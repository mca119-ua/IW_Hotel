import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_CATALOGO, CatalogoService } from './catalogo.service';

describe('CatalogoService', () => {
  let servicio: CatalogoService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(CatalogoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('lista los tipos de habitación', () => {
    servicio.tiposHabitacion().subscribe();
    const peticion = http.expectOne(`${API_CATALOGO}/tipos-habitacion`);
    expect(peticion.request.method).toBe('GET');
    peticion.flush([]);
  });

  it('filtra habitaciones por tipo, planta y vistas', () => {
    servicio.habitaciones({ tipoId: 3, planta: 2, vistas: 'Mar' }).subscribe();

    const peticion = http.expectOne((r) => r.url === `${API_CATALOGO}/habitaciones`);
    expect(peticion.request.params.get('tipoId')).toBe('3');
    expect(peticion.request.params.get('planta')).toBe('2');
    expect(peticion.request.params.get('vistas')).toBe('Mar');
    expect(peticion.request.params.has('plazasMin')).toBe(false);
    peticion.flush([]);
  });

  it('repite el equipamiento al filtrar salas', () => {
    servicio.salas({ aforoMin: 30, equipamiento: ['Proyector', 'Pizarra'] }).subscribe();

    const peticion = http.expectOne((r) => r.url === `${API_CATALOGO}/salas`);
    expect(peticion.request.params.get('aforoMin')).toBe('30');
    expect(peticion.request.params.getAll('equipamiento')).toEqual(['Proyector', 'Pizarra']);
    peticion.flush([]);
  });

  it('busca disponibilidad de habitaciones con las fechas', () => {
    servicio
      .disponibilidadHabitaciones({ entrada: '2027-06-28', salida: '2027-07-02', huespedes: 2 })
      .subscribe();

    const peticion = http.expectOne((r) => r.url === `${API_CATALOGO}/disponibilidad/habitaciones`);
    expect(peticion.request.params.get('entrada')).toBe('2027-06-28');
    expect(peticion.request.params.get('salida')).toBe('2027-07-02');
    expect(peticion.request.params.get('huespedes')).toBe('2');
    peticion.flush({
      entrada: '2027-06-28',
      salida: '2027-07-02',
      noches: 4,
      huespedes: 2,
      resultados: [],
    });
  });

  it('busca disponibilidad de salas por día completo', () => {
    servicio
      .disponibilidadSalas({ fecha: '2027-03-10', diaCompleto: true, asistentes: 30 })
      .subscribe();

    const peticion = http.expectOne((r) => r.url === `${API_CATALOGO}/disponibilidad/salas`);
    expect(peticion.request.params.get('fecha')).toBe('2027-03-10');
    expect(peticion.request.params.get('diaCompleto')).toBe('true');
    expect(peticion.request.params.get('asistentes')).toBe('30');
    peticion.flush({
      fecha: '2027-03-10',
      horaInicio: null,
      horaFin: null,
      diaCompleto: true,
      horasFacturadas: 8,
      asistentes: 30,
      resultados: [],
    });
  });

  it('solo pide las instalaciones ocultas cuando se indica', () => {
    servicio.instalaciones().subscribe();
    http
      .expectOne(
        (r) => r.url === `${API_CATALOGO}/instalaciones` && !r.params.has('incluirOcultas'),
      )
      .flush([]);

    servicio.instalaciones(true).subscribe();
    http
      .expectOne(
        (r) =>
          r.url === `${API_CATALOGO}/instalaciones` && r.params.get('incluirOcultas') === 'true',
      )
      .flush([]);
  });

  it('consulta periodos, suplementos y tarifas', () => {
    servicio.periodos('2027-01-01', '2027-12-31').subscribe();
    http
      .expectOne(
        (r) =>
          r.url === `${API_CATALOGO}/temporadas/periodos` && r.params.get('desde') === '2027-01-01',
      )
      .flush([]);

    servicio.suplementos('SALA').subscribe();
    http
      .expectOne(
        (r) => r.url === `${API_CATALOGO}/suplementos` && r.params.get('ambito') === 'SALA',
      )
      .flush([]);

    servicio.tarifas().subscribe();
    http.expectOne(`${API_CATALOGO}/tarifas`).flush([]);
  });

  it('consulta un recurso por id y sus tarifas', () => {
    servicio.tipoHabitacion(3).subscribe();
    http.expectOne(`${API_CATALOGO}/tipos-habitacion/3`).flush({});

    servicio.tarifasTipoHabitacion(3).subscribe();
    http
      .expectOne(`${API_CATALOGO}/tipos-habitacion/3/tarifas`)
      .flush({ baja: 75, media: 95, alta: 125 });

    servicio.habitacion(15).subscribe();
    http.expectOne(`${API_CATALOGO}/habitaciones/15`).flush({});

    servicio.sala(41).subscribe();
    http.expectOne(`${API_CATALOGO}/salas/41`).flush({});

    servicio.tarifasSala(41).subscribe();
    http.expectOne(`${API_CATALOGO}/salas/41/tarifas`).flush({ baja: 30, media: 40, alta: 50 });

    servicio.instalacion(2).subscribe();
    http.expectOne(`${API_CATALOGO}/instalaciones/2`).flush({});

    servicio.temporadas().subscribe();
    http.expectOne(`${API_CATALOGO}/temporadas`).flush([]);
  });
});
