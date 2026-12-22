import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { CatalogoAdmin } from './catalogo-admin';
import { SECCIONES_CATALOGO } from './secciones';

@Component({ selector: 'app-falsa', template: '<p>sección falsa</p>' })
class Falsa {}

describe('CatalogoAdmin', () => {
  const originales = SECCIONES_CATALOGO.map((s) => s.componente);
  beforeEach(() => SECCIONES_CATALOGO.forEach((s) => (s.componente = Falsa)));
  afterEach(() => SECCIONES_CATALOGO.forEach((s, i) => (s.componente = originales[i])));

  async function abrir(url: string) {
    TestBed.configureTestingModule({
      providers: [provideRouter([{ path: 'admin/catalogo', component: CatalogoAdmin }])],
    });
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl(url);
    return harness;
  }

  it('ofrece las ocho secciones y abre habitaciones por defecto', async () => {
    {
      const harness = await abrir('/admin/catalogo');
      const html = harness.routeNativeElement as HTMLElement;
      const pestanas = [...html.querySelectorAll('.pestana')].map((p) => p.textContent?.trim());
      expect(pestanas).toEqual([
        'Habitaciones',
        'Tipos de habitación',
        'Salas',
        'Temporadas',
        'Tarifas',
        'Suplementos',
        'Instalaciones',
        'Fotos',
      ]);
      expect(html.querySelector('.pestana[aria-current="page"]')?.textContent).toContain(
        'Habitaciones',
      );
      expect(html.textContent).toContain('sección falsa');
    }
  });

  it('cambia de sección con ?seccion= y admite secciones nuevas sin tocar la página', async () => {
    SECCIONES_CATALOGO.push({ clave: 'extras', titulo: 'Extras', componente: Falsa });
    try {
      const harness = await abrir('/admin/catalogo?seccion=extras');
      const html = harness.routeNativeElement as HTMLElement;
      expect(html.querySelector('.pestana[aria-current="page"]')?.textContent).toContain('Extras');
      expect(html.textContent).toContain('sección falsa');
    } finally {
      SECCIONES_CATALOGO.pop();
    }
  });

  it('una sección desconocida cae en la primera', async () => {
    const harness = await abrir('/admin/catalogo?seccion=nada');
    const html = harness.routeNativeElement as HTMLElement;
    expect(html.querySelector('.pestana[aria-current="page"]')?.textContent).toContain(
      'Habitaciones',
    );
    expect(TestBed.inject(Router).url).toContain('seccion=nada');
  });
});
