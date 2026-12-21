import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { MensajeContacto } from '../../contacto/contacto.service';
import { MensajesContacto } from './mensajes-contacto';

const ANA: MensajeContacto = {
  id: 5,
  nombre: 'Ana Ruiz',
  email: 'ana.ruiz@example.com',
  mensaje: '¿Hay aparcamiento?\nGracias.',
  enviadoEn: '2026-12-08T23:30:00Z',
};

describe('MensajesContacto', () => {
  function crear() {
    TestBed.configureTestingModule({
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(MensajesContacto);
    fixture.detectChanges();
    const http = TestBed.inject(HttpTestingController);
    const pedir = () => http.expectOne({ method: 'GET', url: '/api/v1/contacto' });
    return { fixture, html: fixture.nativeElement as HTMLElement, pedir };
  }

  it('lista los mensajes en el orden de la API, con remitente, correo, fecha y texto', () => {
    const { fixture, html, pedir } = crear();
    expect(html.textContent).toContain('Cargando los mensajes');

    pedir().flush([ANA, { ...ANA, id: 4, nombre: 'Pablo Rey' }]);
    fixture.detectChanges();

    const nombres = [...html.querySelectorAll('.mensajes h2')].map((h) => h.textContent);
    expect(nombres).toEqual(['Ana Ruiz', 'Pablo Rey']);
    expect(html.textContent).toContain('2 mensajes');
    expect(html.textContent).toContain('ana.ruiz@example.com');
    expect(html.querySelector('.texto')?.textContent).toBe(ANA.mensaje);
    // Las 23:30 UTC ya son del día siguiente en el hotel
    expect(html.querySelector('time')?.textContent).toContain('9 dic 2026');
    expect(html.querySelector('.mensajes a')?.getAttribute('href')).toContain(
      'mailto:ana.ruiz%40example.com',
    );
  });

  it('avisa si no hay mensajes', () => {
    const { fixture, html, pedir } = crear();
    pedir().flush([]);
    fixture.detectChanges();
    expect(html.textContent).toContain('Todavía no hay ningún mensaje');
  });

  it('explica el error y permite reintentar', () => {
    const { fixture, html, pedir } = crear();
    pedir().flush(null, { status: 500, statusText: 'Error' });
    fixture.detectChanges();
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('No se han podido cargar');

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    pedir().flush([ANA]);
    fixture.detectChanges();
    expect(html.textContent).toContain('1 mensaje,');
  });
});
