import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting()],
    }).compileComponents();
  });

  it('muestra el mensaje del backend', async () => {
    const fixture = TestBed.createComponent(App);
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
    expect(html.querySelector('h1')?.textContent).toContain('Hotel Imperial');
    expect(html.querySelector('.ok')?.textContent).toContain('Hola mundo desde el backend');
    http.verify();
  });

  it('avisa si el backend no responde', async () => {
    const fixture = TestBed.createComponent(App);
    TestBed.inject(HttpTestingController)
      .expectOne('/api/hola')
      .flush('caído', { status: 503, statusText: 'Service Unavailable' });
    await fixture.whenStable();

    expect((fixture.nativeElement as HTMLElement).querySelector('.error')).toBeTruthy();
  });
});
