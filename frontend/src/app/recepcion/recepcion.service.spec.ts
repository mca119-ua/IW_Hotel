import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { reservaRecepcion } from './datos-prueba';
import { API_RECEPCION, RecepcionService } from './recepcion.service';

describe('RecepcionService', () => {
  let servicio: RecepcionService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(RecepcionService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('pide el panel de un día', () => {
    servicio.panel('2026-12-10').subscribe();
    http.expectOne(`${API_RECEPCION}/panel?fecha=2026-12-10`).flush({});
  });

  it('busca reservas sin enviar los filtros vacíos', () => {
    servicio.buscarReservas({ cliente: 'Lucía', estado: undefined, tipo: 'SALA' }).subscribe();
    const peticion = http.expectOne((r) => r.url === `${API_RECEPCION}/reservas`);
    expect(peticion.request.params.keys().sort()).toEqual(['cliente', 'tipo']);
    peticion.flush([]);
  });

  it('busca una reserva por su localizador exacto', () => {
    let encontrada: unknown;
    servicio.reserva('imp-2612-7kq4zp').subscribe((r) => (encontrada = r));
    http
      .expectOne(`${API_RECEPCION}/reservas?localizador=imp-2612-7kq4zp`)
      .flush([
        reservaRecepcion({ localizador: 'IMP-2612-7KQ4ZPX' }),
        reservaRecepcion({ localizador: 'IMP-2612-7KQ4ZP' }),
      ]);
    expect((encontrada as ReturnType<typeof reservaRecepcion>).reserva.localizador).toBe(
      'IMP-2612-7KQ4ZP',
    );
  });

  it('devuelve null si el localizador no existe', () => {
    let encontrada: unknown = 'sin respuesta';
    servicio.reserva('IMP-0000-000000').subscribe((r) => (encontrada = r));
    http.expectOne(`${API_RECEPCION}/reservas?localizador=IMP-0000-000000`).flush([]);
    expect(encontrada).toBeNull();
  });

  it('simula y aplica un cambio de fechas', () => {
    servicio
      .modificarReserva('IMP-1', { entrada: '2027-01-02', salida: '2027-01-04' }, true)
      .subscribe();
    expect(http.expectOne(`${API_RECEPCION}/reservas/IMP-1?simular=true`).request.method).toBe(
      'PATCH',
    );
    servicio.modificarReserva('IMP-1', { entrada: '2027-01-02', salida: '2027-01-04' }).subscribe();
    http.expectOne(`${API_RECEPCION}/reservas/IMP-1`).flush({});
  });

  it('cancela con o sin motivo', () => {
    servicio.cancelarReserva('IMP-1', 'Avería').subscribe();
    expect(http.expectOne(`${API_RECEPCION}/reservas/IMP-1/cancelar`).request.body).toEqual({
      motivo: 'Avería',
    });
    servicio.cancelarReserva('IMP-1').subscribe();
    expect(http.expectOne(`${API_RECEPCION}/reservas/IMP-1/cancelar`).request.body).toEqual({});
  });

  it('registra un cobro parcial o de todo lo pendiente', () => {
    servicio.registrarCobro('IMP-1', 100).subscribe();
    expect(http.expectOne(`${API_RECEPCION}/reservas/IMP-1/pagos`).request.body).toEqual({
      importe: 100,
    });
    servicio.registrarCobro('IMP-1').subscribe();
    expect(http.expectOne(`${API_RECEPCION}/reservas/IMP-1/pagos`).request.body).toEqual({});
  });

  it('consulta clientes, alojados y cobros pendientes', () => {
    servicio.clientes('lucia').subscribe();
    http.expectOne(`${API_RECEPCION}/clientes?buscar=lucia`).flush([]);
    servicio.clientesAlojados().subscribe();
    http.expectOne(`${API_RECEPCION}/clientes/alojados`).flush([]);
    servicio.pagosPendientes().subscribe();
    http.expectOne(`${API_RECEPCION}/pagos/pendientes`).flush([]);
  });

  it('bloquea y desbloquea espacios', () => {
    const peticion = {
      espacioId: 214,
      desde: '2027-07-10T15:00:00+02:00',
      hasta: '2027-07-12T12:00:00+02:00',
      motivo: 'Pintura',
    };
    servicio.crearBloqueo(peticion).subscribe();
    const crear = http.expectOne(`${API_RECEPCION}/bloqueos`);
    expect(crear.request.method).toBe('POST');
    expect(crear.request.body).toEqual(peticion);

    servicio.desbloquear(5).subscribe();
    expect(http.expectOne(`${API_RECEPCION}/bloqueos/5`).request.method).toBe('DELETE');
  });
});
