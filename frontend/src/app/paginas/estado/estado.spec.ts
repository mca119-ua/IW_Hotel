import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Estado } from './estado';

describe('Estado', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Estado],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('muestra el mensaje del backend', async () => {
    const fixture = TestBed.createComponent(Estado);
    const http = TestBed.inject(HttpTestingController);

    http.expectOne('/api/hola').flush({
      mensaje: 'Hola mundo desde el backend del Hotel Imperial',
      springBoot: '4.2.0',
      java: '21',
      baseDatos: 'PostgreSQL 17',
      fecha: '2026-11-24T00:00:00Z',
    });
    await fixture.whenStable();

    const html = fixture.nativeElement as HTMLElement;
    expect(html.querySelector('.ok')?.textContent).toContain('Hola mundo desde el backend');
    http.verify();
  });

  it('avisa si el backend no responde', async () => {
    const fixture = TestBed.createComponent(Estado);
    TestBed.inject(HttpTestingController)
      .expectOne('/api/hola')
      .flush('caído', { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('.error')).toBeTruthy();
  });
});
