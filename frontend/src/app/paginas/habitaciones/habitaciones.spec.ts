import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Temporada } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { euros, hoyISO } from '../../catalogo/formato';
import { HABITACIONES, TIPOS } from './datos-prueba';
import { Habitaciones } from './habitaciones';

/** Temporadas en las que hoy cae en temporada alta. */
const TEMPORADAS: Temporada[] = [
  {
    id: 3,
    nivel: 'ALTA',
    nombre: 'Alta',
    periodos: [{ id: 1, nivel: 'ALTA', fechaInicio: hoyISO(), fechaFin: hoyISO() }],
  },
];

function crearCatalogo(extra: Record<string, unknown> = {}) {
  return {
    tiposHabitacion: vi.fn(() => of(TIPOS)),
    habitaciones: vi.fn(() => of(HABITACIONES)),
    temporadas: vi.fn(() => of(TEMPORADAS)),
    ...extra,
  };
}

describe('Habitaciones', () => {
  function crear(catalogo = crearCatalogo()) {
    TestBed.configureTestingModule({
      imports: [Habitaciones],
      providers: [provideRouter([]), { provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(Habitaciones);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, catalogo };
  }

  function cambiar(html: HTMLElement, selector: string, valor: string): void {
    const select = html.querySelector<HTMLSelectElement>(selector)!;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  }

  function tarjetas(html: HTMLElement): string[] {
    return [...html.querySelectorAll<HTMLElement>('.rejilla h3')].map(
      (titulo) => titulo.textContent?.trim() ?? '',
    );
  }

  it('muestra los tipos con sus características y el precio de la temporada actual', () => {
    const { html } = crear();
    const suite = [...html.querySelectorAll<HTMLElement>('app-tarjeta-espacio')][2];

    expect(tarjetas(html)).toEqual(['Doble vista jardín', 'Doble vista mar', 'Suite vista mar']);
    expect(html.textContent).toContain('3 tipos de habitación');
    expect(suite.textContent).toContain('2–3 plazas · Mar · 48–52 m²');
    expect(suite.textContent).toContain('Planta 4');
    // Temporada alta: 240 + 30.
    expect(suite.textContent).toContain(`Desde ${euros(270)} / noche`);
    expect(html.textContent).toContain('IVA incluido, en temporada alta');
  });

  it('sin temporadas anuncia el precio más bajo', () => {
    const { html } = crear(crearCatalogo({ temporadas: vi.fn(() => throwError(() => 'error')) }));

    expect(tarjetas(html)).toHaveLength(3);
    expect(html.textContent).toContain(`Desde ${euros(75)} / noche`);
  });

  it('enlaza cada tipo con su detalle', () => {
    const { html } = crear();
    const enlaces = [...html.querySelectorAll<HTMLAnchorElement>('a.ver')];

    expect(enlaces.map((a) => a.getAttribute('href'))).toEqual([
      '/habitaciones/1',
      '/habitaciones/2',
      '/habitaciones/4',
    ]);
  });

  it('filtra por plazas, vistas y planta', () => {
    const { fixture, html } = crear();

    cambiar(html, '#plazas', '3');
    fixture.detectChanges();
    expect(tarjetas(html)).toEqual(['Suite vista mar']);
    expect(html.textContent).toContain('1 tipo de habitación');

    cambiar(html, '#plazas', '');
    cambiar(html, '#vistas', 'Jardín');
    fixture.detectChanges();
    expect(tarjetas(html)).toEqual(['Doble vista jardín']);

    cambiar(html, '#vistas', '');
    cambiar(html, '#planta', '4');
    fixture.detectChanges();
    expect(tarjetas(html)).toEqual(['Doble vista mar', 'Suite vista mar']);
  });

  it('muestra el estado vacío y permite quitar los filtros', () => {
    const { fixture, html } = crear();

    cambiar(html, '#vistas', 'Jardín');
    cambiar(html, '#planta', '4');
    fixture.detectChanges();

    expect(html.textContent).toContain('No hay habitaciones con esos filtros');

    const quitar = [...html.querySelectorAll<HTMLButtonElement>('button')].find((boton) =>
      boton.textContent?.includes('Quitar filtros'),
    )!;
    quitar.click();
    fixture.detectChanges();

    expect(tarjetas(html)).toHaveLength(3);
  });

  it('el buscador lleva a los resultados de disponibilidad', () => {
    const { html } = crear();
    const navegar = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true);

    expect(html.querySelector('[role="tablist"]')).toBeNull();
    html.querySelector('form')!.dispatchEvent(new Event('submit'));

    expect(navegar).toHaveBeenCalledWith(['/disponibilidad'], {
      queryParams: expect.objectContaining({ tipo: 'habitacion', huespedes: '2' }),
    });
  });

  it('muestra el estado de carga mientras llega la respuesta', () => {
    const { html } = crear(crearCatalogo({ habitaciones: vi.fn(() => of()) }));

    expect(html.textContent).toContain('Cargando las habitaciones');
  });

  it('muestra un error reintentable si falla la carga', () => {
    const catalogo = crearCatalogo({
      habitaciones: vi.fn(() => throwError(() => new Error('sin conexión'))),
    });
    const { fixture, html } = crear(catalogo);

    expect(html.textContent).toContain('No se han podido cargar las habitaciones');

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();

    expect(catalogo.habitaciones).toHaveBeenCalledTimes(2);
  });
});
