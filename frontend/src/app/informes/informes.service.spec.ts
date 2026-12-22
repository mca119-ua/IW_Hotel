import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { API_INFORMES, InformesService } from './informes.service';

describe('InformesService', () => {
  it('pide el resumen de un rango de fechas', () => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    TestBed.inject(InformesService)
      .resumen({ desde: '2026-12-01', hasta: '2026-12-31' })
      .subscribe();

    const http = TestBed.inject(HttpTestingController);
    const url = `${API_INFORMES}/resumen?desde=2026-12-01&hasta=2026-12-31`;
    http.expectOne({ method: 'GET', url }).flush({});
    http.verify();
  });
});

describe('InformesService: consultas y exportación', () => {
  function crear() {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    return {
      servicio: TestBed.inject(InformesService),
      http: TestBed.inject(HttpTestingController),
    };
  }
  const RANGO = { desde: '2026-12-01', hasta: '2026-12-31' };

  it('pide cada informe con el rango y la agrupación', () => {
    const { servicio, http } = crear();
    servicio.reservas(RANGO, 'MES').subscribe();
    servicio.ocupacion(RANGO, 'DIA').subscribe();
    servicio.salas(RANGO, 'DIA').subscribe();
    servicio.ingresos(RANGO).subscribe();

    const base = 'desde=2026-12-01&hasta=2026-12-31';
    http.expectOne(`${API_INFORMES}/reservas?${base}&agrupacion=MES`).flush({});
    http.expectOne(`${API_INFORMES}/ocupacion?${base}&agrupacion=DIA`).flush({});
    http.expectOne(`${API_INFORMES}/salas?${base}&agrupacion=DIA`).flush({});
    // Los ingresos siempre van por mes: no llevan agrupación
    http.expectOne(`${API_INFORMES}/ingresos?${base}`).flush({});
    http.verify();
  });

  it('exporta como blob y toma el nombre de Content-Disposition', () => {
    const { servicio, http } = crear();
    let fichero: { blob: Blob; nombre: string } | undefined;
    servicio.exportar('ocupacion', 'csv', RANGO, 'DIA').subscribe((f) => (fichero = f));

    const peticion = http.expectOne(
      `${API_INFORMES}/ocupacion/export?formato=csv&desde=2026-12-01&hasta=2026-12-31&agrupacion=DIA`,
    );
    expect(peticion.request.responseType).toBe('blob');
    peticion.flush(new Blob(['a;b']), {
      headers: {
        'Content-Disposition':
          'attachment; filename="informe-ocupacion-2026-12-01-a-2026-12-31.csv"',
      },
    });

    expect(fichero?.nombre).toBe('informe-ocupacion-2026-12-01-a-2026-12-31.csv');
  });

  it('usa un nombre por defecto si la API no envía Content-Disposition', () => {
    const { servicio, http } = crear();
    let nombre = '';
    servicio.exportar('ingresos', 'pdf', RANGO, 'MES').subscribe((f) => (nombre = f.nombre));
    http.expectOne((r) => r.url === `${API_INFORMES}/ingresos/export`).flush(new Blob(['%PDF']));
    expect(nombre).toBe('informe-ingresos-2026-12-01-a-2026-12-31.pdf');
  });
});
