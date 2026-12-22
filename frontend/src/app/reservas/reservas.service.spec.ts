import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_RESERVAS, ReservasService } from './reservas.service';

describe('ReservasService', () => {
  let servicio: ReservasService;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    servicio = TestBed.inject(ReservasService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('crea una reserva por POST', () => {
    servicio
      .crear({ tipoHabitacionId: 2, entrada: '2027-06-29', salida: '2027-07-02', personas: 2 })
      .subscribe();
    const peticion = http.expectOne(`${API_RESERVAS}/reservas`);
    expect(peticion.request.method).toBe('POST');
    expect(peticion.request.body).toEqual({
      tipoHabitacionId: 2,
      entrada: '2027-06-29',
      salida: '2027-07-02',
      personas: 2,
    });
    peticion.flush({ localizador: 'IMP-2612-7KQ4ZP' });
  });

  it('consulta si hay pago con tarjeta y paga una reserva', () => {
    servicio.pagoTarjeta().subscribe();
    http.expectOne({ method: 'GET', url: `${API_RESERVAS}/pagos/tarjeta` }).flush({});

    servicio.pagar('IMP-2612-7KQ4ZP', 'RECHAZADA').subscribe();
    const pago = http.expectOne(`${API_RESERVAS}/reservas/IMP-2612-7KQ4ZP/pago`);
    expect(pago.request.method).toBe('POST');
    expect(pago.request.body).toEqual({ tarjeta: 'RECHAZADA' });
    pago.flush({});
  });

  it('consulta las reservas propias y filtra por localizador', () => {
    servicio.misReservas('IMP-26').subscribe();
    const peticion = http.expectOne(`${API_RESERVAS}/mis-reservas?localizador=IMP-26`);
    expect(peticion.request.method).toBe('GET');
    peticion.flush({ futuras: [], pasadas: [], canceladas: [] });
  });

  it('no envía el localizador vacío al listar', () => {
    servicio.misReservas().subscribe();
    const peticion = http.expectOne(`${API_RESERVAS}/mis-reservas`);
    peticion.flush({ futuras: [], pasadas: [], canceladas: [] });
  });

  it('simula un cambio de fechas con ?simular=true', () => {
    servicio
      .modificar('IMP-2612-7KQ4ZP', { entrada: '2027-06-30', salida: '2027-07-03' }, true)
      .subscribe();
    const peticion = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP?simular=true`);
    expect(peticion.request.method).toBe('PATCH');
    expect(peticion.request.body).toEqual({ entrada: '2027-06-30', salida: '2027-07-03' });
    peticion.flush({ aplicada: false, diferencia: 30 });
  });

  it('aplica un cambio de fechas sin simular', () => {
    servicio.modificar('IMP-2612-7KQ4ZP', { fecha: '2027-07-11', diaCompleto: true }).subscribe();
    const peticion = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP`);
    expect(peticion.request.method).toBe('PATCH');
    peticion.flush({ aplicada: true });
  });

  it('cancela con y sin motivo', () => {
    servicio.cancelar('IMP-2612-7KQ4ZP').subscribe();
    const sinMotivo = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP/cancelar`);
    expect(sinMotivo.request.method).toBe('POST');
    expect(sinMotivo.request.body).toBeNull();
    sinMotivo.flush({});

    servicio.cancelar('IMP-2612-7KQ4ZP', 'Cambio de planes').subscribe();
    const conMotivo = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP/cancelar`);
    expect(conMotivo.request.body).toEqual({ motivo: 'Cambio de planes' });
    conMotivo.flush({});
  });

  it('descarga el justificante y el calendario como blob', () => {
    servicio.justificante('IMP-2612-7KQ4ZP').subscribe();
    const pdf = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP/justificante`);
    expect(pdf.request.responseType).toBe('blob');
    pdf.flush(new Blob(['pdf'], { type: 'application/pdf' }));

    servicio.calendario('IMP-2612-7KQ4ZP').subscribe();
    const ics = http.expectOne(`${API_RESERVAS}/mis-reservas/IMP-2612-7KQ4ZP/calendario`);
    expect(ics.request.responseType).toBe('blob');
    ics.flush(new Blob(['ics'], { type: 'text/calendar' }));
  });
});
