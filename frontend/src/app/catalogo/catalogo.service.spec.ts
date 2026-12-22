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

describe('CatalogoService: mantenimiento (webmaster)', () => {
  let servicio: CatalogoService;
  let http: HttpTestingController;
  const TARIFAS = { baja: 75, media: 95, alta: 125 };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(CatalogoService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide también las inactivas de habitaciones y salas', () => {
    servicio.habitaciones({ incluirInactivas: true }).subscribe();
    http.expectOne(`${API_CATALOGO}/habitaciones?incluirInactivas=true`).flush([]);
    servicio.salas({ incluirInactivas: true }).subscribe();
    http.expectOne(`${API_CATALOGO}/salas?incluirInactivas=true`).flush([]);
  });

  it('crea, edita y da de baja habitaciones', () => {
    const cuerpo = {
      numero: 501,
      planta: 5,
      tipoId: 2,
      plazas: 2,
      vistas: null,
      superficieM2: 24,
      activa: true,
    };
    servicio.crearHabitacion(cuerpo).subscribe();
    const crear = http.expectOne(`${API_CATALOGO}/habitaciones`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body).toEqual(cuerpo);
    crear.flush({});

    servicio.actualizarHabitacion(7, cuerpo).subscribe();
    const editar = http.expectOne(`${API_CATALOGO}/habitaciones/7`);
    expect(editar.request.method).toBe('PUT');
    editar.flush({});

    let baja: unknown = 'sin respuesta';
    servicio.bajaHabitacion(7).subscribe((r) => (baja = r));
    const borrar = http.expectOne(`${API_CATALOGO}/habitaciones/7`);
    expect(borrar.request.method).toBe('DELETE');
    borrar.flush(null, { status: 204, statusText: 'No Content' });
    expect(baja).toBeNull();

    servicio.bajaHabitacion(8).subscribe((r) => (baja = r));
    http
      .expectOne(`${API_CATALOGO}/habitaciones/8`)
      .flush({ resultado: 'DESACTIVADA', mensaje: 'Desactivada' });
    expect(baja).toEqual({ resultado: 'DESACTIVADA', mensaje: 'Desactivada' });
  });

  it('mantiene los tipos de habitación y sus tarifas', () => {
    const cuerpo = { nombre: 'Triple', descripcion: null, tarifas: TARIFAS };
    servicio.crearTipoHabitacion(cuerpo).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/tipos-habitacion`).request.method).toBe('POST');
    http.match(() => true).forEach((r) => r.flush({}));

    servicio.actualizarTipoHabitacion(3, cuerpo).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/tipos-habitacion/3`).request.method).toBe('PUT');
    http.match(() => true).forEach((r) => r.flush({}));

    servicio.cambiarTarifasTipo(3, TARIFAS).subscribe();
    const tarifas = http.expectOne(`${API_CATALOGO}/tipos-habitacion/3/tarifas`);
    expect(tarifas.request.method).toBe('PUT');
    expect(tarifas.request.body).toEqual(TARIFAS);
    tarifas.flush(TARIFAS);

    servicio.borrarTipoHabitacion(3).subscribe();
    const borrar = http.expectOne(`${API_CATALOGO}/tipos-habitacion/3`);
    expect(borrar.request.method).toBe('DELETE');
    borrar.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('mantiene las salas, sus tarifas y su baja', () => {
    const cuerpo = {
      nombre: 'Sala Levante',
      aforo: 40,
      descripcion: 'Luz natural',
      superficieM2: null,
      activa: true,
      equipamiento: ['Proyector'],
      servicioIds: [5],
      tarifas: TARIFAS,
    };
    servicio.crearSala(cuerpo).subscribe();
    const crear = http.expectOne(`${API_CATALOGO}/salas`);
    expect(crear.request.method).toBe('POST');
    crear.flush({});

    servicio.actualizarSala(4, cuerpo).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/salas/4`).request.method).toBe('PUT');
    http.match(() => true).forEach((r) => r.flush({}));

    servicio.cambiarTarifasSala(4, TARIFAS).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/salas/4/tarifas`).request.method).toBe('PUT');
    http.match(() => true).forEach((r) => r.flush(TARIFAS));

    servicio.bajaSala(4).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/salas/4`).request.method).toBe('DELETE');
    http.match(() => true).forEach((r) => r.flush(null, { status: 204, statusText: 'No Content' }));
  });

  it('crea, edita y borra periodos de temporada', () => {
    const cuerpo = { nivel: 'ALTA' as const, fechaInicio: '2027-07-01', fechaFin: '2027-08-31' };
    servicio.crearPeriodo(cuerpo).subscribe();
    const crear = http.expectOne(`${API_CATALOGO}/temporadas/periodos`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body).toEqual(cuerpo);
    crear.flush({});

    servicio.actualizarPeriodo(9, cuerpo).subscribe();
    expect(http.expectOne(`${API_CATALOGO}/temporadas/periodos/9`).request.method).toBe('PUT');
    http.match(() => true).forEach((r) => r.flush({}));

    servicio.borrarPeriodo(9).subscribe();
    const borrar = http.expectOne(`${API_CATALOGO}/temporadas/periodos/9`);
    expect(borrar.request.method).toBe('DELETE');
    borrar.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('mantiene los suplementos', () => {
    const cuerpo = {
      ambito: 'HABITACION' as const,
      nombre: 'Media pensión',
      precio: 60,
      unidad: 'NOCHE' as const,
    };
    servicio.crearSuplemento(cuerpo).subscribe();
    const crear = http.expectOne(`${API_CATALOGO}/suplementos`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body).toEqual(cuerpo);
    crear.flush({});

    servicio.actualizarSuplemento(2, cuerpo).subscribe();
    const editar = http.expectOne(`${API_CATALOGO}/suplementos/2`);
    expect(editar.request.method).toBe('PUT');
    expect(editar.request.body).toEqual(cuerpo);
    editar.flush({});

    servicio.borrarSuplemento(2).subscribe();
    const borrar = http.expectOne(`${API_CATALOGO}/suplementos/2`);
    expect(borrar.request.method).toBe('DELETE');
    borrar.flush(null, { status: 204, statusText: 'No Content' });
  });

  it('mantiene las instalaciones y su visibilidad', () => {
    const cuerpo = {
      nombre: 'Piscina',
      descripcion: 'Exterior',
      horario: '10:00 – 20:00',
      acceso: 'PUBLICO' as const,
      orden: 6,
      activa: true,
    };
    servicio.crearInstalacion(cuerpo).subscribe();
    const crear = http.expectOne(`${API_CATALOGO}/instalaciones`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body).toEqual(cuerpo);
    crear.flush({});

    servicio.actualizarInstalacion(6, { ...cuerpo, activa: false }).subscribe();
    const editar = http.expectOne(`${API_CATALOGO}/instalaciones/6`);
    expect(editar.request.method).toBe('PUT');
    expect(editar.request.body.activa).toBe(false);
    editar.flush({});
  });

  it('consulta, sube, edita y borra fotos', () => {
    servicio.fotosEspacio(15).subscribe();
    http.expectOne(`${API_CATALOGO}/espacios/15/fotos`).flush([]);

    servicio.fotosInstalacion(2).subscribe();
    http.expectOne(`${API_CATALOGO}/instalaciones/2/fotos`).flush([]);

    const fichero = new File([new Uint8Array([1, 2, 3])], 'foto.jpg', { type: 'image/jpeg' });
    servicio.subirFotoEspacio(15, fichero, { orden: 2, principal: true }).subscribe();
    const subir = http.expectOne(
      (r) => r.url === `${API_CATALOGO}/espacios/15/fotos` && r.method === 'POST',
    );
    expect(subir.request.params.get('orden')).toBe('2');
    expect(subir.request.params.get('principal')).toBe('true');
    expect(subir.request.body instanceof FormData).toBe(true);
    expect((subir.request.body as FormData).get('fichero')).toBe(fichero);
    subir.flush({});

    servicio.subirFotoInstalacion(2, fichero).subscribe();
    const subirInstalacion = http.expectOne(`${API_CATALOGO}/instalaciones/2/fotos`);
    expect(subirInstalacion.request.params.has('orden')).toBe(false);
    expect(subirInstalacion.request.body instanceof FormData).toBe(true);
    subirInstalacion.flush({});

    servicio.actualizarFoto(12, { orden: 3, principal: false }).subscribe();
    const actualizar = http.expectOne(`${API_CATALOGO}/fotos/12`);
    expect(actualizar.request.method).toBe('PUT');
    expect(actualizar.request.body).toEqual({ orden: 3, principal: false });
    actualizar.flush({});

    servicio.borrarFoto(12).subscribe();
    const borrar = http.expectOne(`${API_CATALOGO}/fotos/12`);
    expect(borrar.request.method).toBe('DELETE');
    borrar.flush(null, { status: 204, statusText: 'No Content' });
  });
});
