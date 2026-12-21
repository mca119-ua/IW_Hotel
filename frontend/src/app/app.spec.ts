import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { App } from './app';
import { routes } from './app.routes';

describe('App', () => {
  beforeEach(async () => {
    // Otros ficheros de prueba comparten el almacenamiento y pueden dejar una sesión iniciada
    localStorage.clear();
    sessionStorage.clear();
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClient()],
    }).compileComponents();
  });

  it('muestra el layout principal: cabecera, contenido y pie', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();

    const html = fixture.nativeElement as HTMLElement;
    const enlaces = [...html.querySelectorAll('header nav a')].map((a) => a.textContent?.trim());
    expect(enlaces).toEqual([
      'Habitaciones',
      'Salas',
      'Instalaciones',
      'Contacto',
      'Iniciar sesión',
      'Registrarse',
    ]);
    expect(html.querySelector('main')).toBeTruthy();
    expect(html.querySelector('footer')?.textContent).toContain('Hotel Imperial');
  });

  it('abre y cierra el menú en pantallas estrechas', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    const boton = (fixture.nativeElement as HTMLElement).querySelector<HTMLButtonElement>(
      '.menu-boton',
    )!;

    expect(boton.getAttribute('aria-expanded')).toBe('false');
    boton.click();
    await fixture.whenStable();
    expect(boton.getAttribute('aria-expanded')).toBe('true');
  });

  it('cada sección pendiente muestra su título', async () => {
    const harness = await RouterTestingHarness.create('/salas');

    expect(harness.routeNativeElement?.querySelector('h1')?.textContent).toContain(
      'Salas de conferencias',
    );
  });

  it('avisa si la página no existe', async () => {
    const harness = await RouterTestingHarness.create('/no-existe');

    expect(harness.routeNativeElement?.textContent).toContain('Página no encontrada');
  });
});
