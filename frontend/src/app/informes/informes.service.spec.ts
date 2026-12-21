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
