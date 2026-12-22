import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import {
  BusquedaHabitaciones,
  DisponibilidadHabitaciones,
  Habitacion,
  Suplemento,
  Temporada,
} from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { euros, hoyISO, sumarDias } from '../../catalogo/formato';
import { MAR, SUITE, habitacion } from '../habitaciones/datos-prueba';
import { DetalleHabitacion } from './detalle-habitacion';

const HOY = hoyISO();

/** Hoy cae en temporada alta. */
const TEMPORADAS: Temporada[] = [
  {
    id: 3,
    nivel: 'ALTA',
    nombre: 'Alta',
    periodos: [{ id: 1, nivel: 'ALTA', fechaInicio: HOY, fechaFin: HOY }],
  },
];

const HABITACIONES_MAR: Habitacion[] = [
  habitacion(210, MAR, 2, 'Mar', 28, {
    fotos: [
      { id: 1, url: '/fotos/1', tipo: null, tamanoBytes: null, orden: 0, principal: true },
      { id: 2, url: '/fotos/2', tipo: null, tamanoBytes: null, orden: 1, principal: false },
    ],
  }),
  habitacion(305, MAR, 2, 'Mar', 28),
  habitacion(401, MAR, 2, 'Mar', 28),
];

const REGIMENES: Suplemento[] = [
  { id: 1, ambito: 'HABITACION', nombre: 'Solo alojamiento', precio: 0, unidad: 'NOCHE' },
  { id: 2, ambito: 'HABITACION', nombre: 'Alojamiento y desayuno', precio: 24, unidad: 'NOCHE' },
];

/** Estancia de tres noches que cruza de temporada media a alta. */
function disponibilidad(busqueda: BusquedaHabitaciones): DisponibilidadHabitaciones {
  return {
    entrada: busqueda.entrada,
    salida: busqueda.salida,
    noches: 3,
    huespedes: busqueda.huespedes ?? 1,
    resultados: [
      {
        tipo: MAR,
        plazas: 2,
        vistas: 'Mar',
        superficieM2: 28,
        habitacionesDisponibles: 13,
        precioTotal: 395,
        precioMedioNoche: 131.67,
        desglose: [
          { fecha: busqueda.entrada, temporada: 'MEDIA', precio: 120 },
          { fecha: sumarDias(busqueda.entrada, 1), temporada: 'MEDIA', precio: 120 },
          { fecha: sumarDias(busqueda.entrada, 2), temporada: 'ALTA', precio: 155 },
        ],
        foto: null,
      },
    ],
  };
}

function crearCatalogo(extra: Record<string, unknown> = {}) {
  return {
    tipoHabitacion: vi.fn(() => of(MAR)),
    habitaciones: vi.fn(() => of(HABITACIONES_MAR)),
    suplementos: vi.fn(() => of(REGIMENES)),
    temporadas: vi.fn(() => of(TEMPORADAS)),
    disponibilidadHabitaciones: vi.fn((b: BusquedaHabitaciones) => of(disponibilidad(b))),
    ...extra,
  };
}

function errorHttp(status: number, detail?: string): HttpErrorResponse {
  return new HttpErrorResponse({ status, error: detail ? { status, detail } : null });
}

describe('DetalleHabitacion', () => {
  function crear(catalogo = crearCatalogo(), id = String(MAR.id)) {
    TestBed.configureTestingModule({
      imports: [DetalleHabitacion],
      providers: [provideRouter([]), { provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(DetalleHabitacion);
    fixture.componentRef.setInput('id', id);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, catalogo };
  }

  function cambiarFecha(html: HTMLElement, selector: string, valor: string): void {
    const campo = html.querySelector<HTMLInputElement>(selector)!;
    campo.value = valor;
    campo.dispatchEvent(new Event('change'));
  }

  it('muestra el tipo con sus características, tarifas y régimen', () => {
    const { html, catalogo } = crear();

    expect(catalogo.tipoHabitacion).toHaveBeenCalledWith(MAR.id);
    expect(catalogo.habitaciones).toHaveBeenCalledWith({ tipoId: MAR.id });
    expect(html.querySelector('h1')?.textContent).toContain('Doble vista mar');
    expect(html.textContent).toContain('2 plazas · Mar · 28 m²');
    expect(html.textContent).toContain('Plantas 2, 3 y 4');
    expect(html.textContent).toContain('Alojamiento y desayuno');
    expect(html.textContent).toContain(`+${euros(24)} / noche`);

    const filas = [...html.querySelectorAll<HTMLTableRowElement>('tbody tr')];
    expect(filas.map((fila) => fila.querySelector('td')?.textContent?.trim())).toEqual([
      euros(100),
      euros(120),
      euros(150),
    ]);
    // La temporada actual (alta) se resalta y da el «desde».
    expect(filas[2].classList).toContain('actual');
    expect(filas[2].textContent).toContain('Actual');
    expect(html.querySelector('.desde')?.textContent).toContain(euros(150));
  });

  it('cambia la foto principal al elegir una miniatura', () => {
    const { fixture, html } = crear();
    const principal = () => html.querySelector<HTMLImageElement>('.foto-principal')!;

    expect(principal().getAttribute('src')).toBe('/fotos/1');

    html.querySelectorAll<HTMLButtonElement>('.miniaturas button')[1].click();
    fixture.detectChanges();

    expect(principal().getAttribute('src')).toBe('/fotos/2');
  });

  it('sin fotos usa la provisional y no muestra miniaturas', () => {
    const { html } = crear(
      crearCatalogo({ habitaciones: vi.fn(() => of([habitacion(419, SUITE, 3, 'Mar', 52)])) }),
    );

    expect(html.querySelector('.foto-principal')?.getAttribute('src')).toBe('img/sin-foto.svg');
    expect(html.querySelector('.miniaturas')).toBeNull();
  });

  it('comprueba la disponibilidad al abrir y estima el total cruzando temporadas', () => {
    const { html, catalogo } = crear();

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenCalledWith({
      entrada: HOY,
      salida: sumarDias(HOY, 3),
      huespedes: 2,
      tipoId: MAR.id,
    });
    const desglose = html.querySelector('.desglose')!.textContent!.replace(/[ \n\t]+/g, ' ');
    expect(desglose).toContain(`2 noches × ${euros(120)}`);
    expect(desglose).toContain(euros(240));
    expect(desglose).toContain(`1 noche × ${euros(155)}`);
    expect(html.querySelector('.total')?.textContent).toContain(euros(395));
    expect(html.textContent).toContain('Quedan 13 habitaciones de este tipo');
  });

  it('«Reservar» lleva a la reserva con las fechas y el tipo', () => {
    const { html } = crear();
    const reservar = html.querySelector<HTMLAnchorElement>('a.reservar')!;
    const url = new URL(reservar.href);

    expect(url.pathname).toBe('/reserva');
    expect(Object.fromEntries(url.searchParams)).toEqual({
      tipo: 'habitacion',
      entrada: HOY,
      salida: sumarDias(HOY, 3),
      huespedes: '2',
      tipoHabitacionId: String(MAR.id),
    });
  });

  it('vuelve a consultar al cambiar las fechas', () => {
    const { fixture, html, catalogo } = crear();

    cambiarFecha(html, '#salida', sumarDias(HOY, 5));
    fixture.detectChanges();

    expect(catalogo.disponibilidadHabitaciones).toHaveBeenLastCalledWith(
      expect.objectContaining({ entrada: HOY, salida: sumarDias(HOY, 5) }),
    );
  });

  it('con fechas no válidas explica el error, no consulta y no borra lo elegido', () => {
    const { fixture, html, catalogo } = crear();
    const entrada = sumarDias(HOY, 4);

    cambiarFecha(html, '#salida', sumarDias(HOY, 6));
    cambiarFecha(html, '#entrada', entrada);
    cambiarFecha(html, '#salida', entrada);
    fixture.detectChanges();

    expect(html.textContent).toContain('La salida debe ser posterior a la entrada');
    expect(catalogo.disponibilidadHabitaciones).toHaveBeenCalledTimes(3);
    expect(html.querySelector<HTMLInputElement>('#entrada')!.value).toBe(entrada);
    expect(html.querySelector<HTMLInputElement>('#salida')!.value).toBe(entrada);
    expect(html.querySelector('a.reservar')).toBeNull();
  });

  it('sin disponibilidad lo explica y mantiene las fechas elegidas', () => {
    const vacia = vi.fn((b: BusquedaHabitaciones) => of({ ...disponibilidad(b), resultados: [] }));
    const { html } = crear(crearCatalogo({ disponibilidadHabitaciones: vacia }));

    expect(html.textContent).toContain('No quedan habitaciones de este tipo para esas fechas');
    expect(html.querySelector<HTMLInputElement>('#entrada')!.value).toBe(HOY);
    expect(html.querySelector('a.reservar')).toBeNull();
  });

  it('muestra el motivo que da la API cuando rechaza las fechas', () => {
    const rechazo = vi.fn(() =>
      throwError(() => errorHttp(422, 'No hay temporada definida para esas fechas.')),
    );
    const { html } = crear(crearCatalogo({ disponibilidadHabitaciones: rechazo }));

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'No hay temporada definida para esas fechas.',
    );
  });

  it('un id inexistente muestra «no encontrada»', () => {
    const { html, catalogo } = crear(
      crearCatalogo({ tipoHabitacion: vi.fn(() => throwError(() => errorHttp(404))) }),
      '99',
    );

    expect(html.querySelector('h1')?.textContent).toContain('Habitación no encontrada');
    expect(html.querySelector('a[href="/habitaciones"]')).not.toBeNull();
    expect(catalogo.disponibilidadHabitaciones).not.toHaveBeenCalled();
  });

  it('un id que no es un número también es «no encontrada», sin llamar a la API', () => {
    const { html, catalogo } = crear(crearCatalogo(), 'abc');

    expect(html.querySelector('h1')?.textContent).toContain('Habitación no encontrada');
    expect(catalogo.tipoHabitacion).not.toHaveBeenCalled();
  });

  it('muestra un error reintentable si falla la carga', () => {
    const catalogo = crearCatalogo({
      tipoHabitacion: vi.fn(() => throwError(() => errorHttp(500))),
    });
    const { fixture, html } = crear(catalogo);

    expect(html.textContent).toContain('No se ha podido cargar la habitación');

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();

    expect(catalogo.tipoHabitacion).toHaveBeenCalledTimes(2);
  });
});
