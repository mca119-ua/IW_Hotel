import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Foto, Instalacion } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { Instalaciones } from './instalaciones';

function foto(id: number, url: string, principal: boolean): Foto {
  return { id, url, tipo: null, tamanoBytes: null, orden: id, principal };
}

function instalacion(
  id: number,
  nombre: string,
  horario: string,
  acceso: Instalacion['acceso'],
  extra: Partial<Instalacion> = {},
): Instalacion {
  return {
    id,
    nombre,
    descripcion: `Descripción de ${nombre}.`,
    horario,
    acceso,
    orden: id,
    activa: true,
    fotos: [],
    ...extra,
  };
}

const INSTALACIONES: Instalacion[] = [
  instalacion(1, 'Recepción 24 horas', 'Abierta todo el día', 'PUBLICO'),
  instalacion(2, 'Restaurante Imperial', 'Todos los días 7:30 – 23:00', 'PUBLICO', {
    fotos: [foto(1, '/api/v1/fotos/1/imagen', false), foto(2, '/api/v1/fotos/2/imagen', true)],
  }),
  instalacion(3, 'Gimnasio y spa', 'Todos los días 7:00 – 22:00', 'SOLO_ALOJADOS'),
];

const SALAS = [
  { id: 41, nombre: 'Sala Atlántico', fotos: [foto(9, '/img/catalogo/sala-atlantico.jpg', true)] },
];

describe('Instalaciones', () => {
  function crear(
    catalogo: Record<string, unknown> = { instalaciones: vi.fn(() => of(INSTALACIONES)) },
  ) {
    catalogo = { salas: vi.fn(() => of(SALAS)), ...catalogo };
    TestBed.configureTestingModule({
      imports: [Instalaciones],
      providers: [
        provideRouter([
          { path: 'salas', children: [] },
          { path: 'disponibilidad', children: [] },
        ]),
        { provide: CatalogoService, useValue: catalogo },
      ],
    });
    const fixture = TestBed.createComponent(Instalaciones);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, catalogo };
  }

  /** Títulos de las tarjetas, en el orden en que se ven. */
  function titulos(html: HTMLElement): string[] {
    return [...html.querySelectorAll<HTMLElement>('.rejilla h3')].map(
      (titulo) => titulo.textContent?.trim() ?? '',
    );
  }

  it('muestra las instalaciones en el orden de la API y después las salas', () => {
    const { html } = crear();

    expect(titulos(html)).toEqual([
      'Recepción 24 horas',
      'Restaurante Imperial',
      'Gimnasio y spa',
      'Salas de conferencias',
    ]);
  });

  it('muestra el horario, la descripción y a quién va dirigida cada una', () => {
    const { html } = crear();
    const tarjetas = [...html.querySelectorAll<HTMLElement>('.rejilla app-tarjeta-espacio')];

    expect(tarjetas[1].textContent).toContain('Todos los días 7:30 – 23:00');
    expect(tarjetas[1].textContent).toContain('Descripción de Restaurante Imperial.');
    expect(tarjetas[1].textContent).toContain('Abierto al público');
    expect(tarjetas[2].textContent).toContain('Solo clientes alojados');
  });

  it('usa la foto principal o, si no hay fotos, la provisional', () => {
    const { html } = crear();
    const imagenes = [...html.querySelectorAll<HTMLImageElement>('.rejilla img')];

    expect(imagenes[0].getAttribute('src')).toBe('img/sin-foto.svg');
    expect(imagenes[1].getAttribute('src')).toBe('/api/v1/fotos/2/imagen');
  });

  it('no muestra las instalaciones ocultas aunque la API las devuelva', () => {
    const conOculta = [
      ...INSTALACIONES,
      instalacion(4, 'Terraza panorámica', 'Abierta de abril a octubre', 'PUBLICO', {
        activa: false,
      }),
    ];
    const { html } = crear({ instalaciones: vi.fn(() => of(conOculta)) });

    expect(html.textContent).not.toContain('Terraza panorámica');
  });

  it('pone en la tarjeta de salas la foto de la primera sala', () => {
    const { html } = crear();

    expect(html.querySelector('.tarjeta-salas img')?.getAttribute('src')).toBe(
      '/img/catalogo/sala-atlantico.jpg',
    );
  });

  it('deja la foto por defecto en la tarjeta de salas si fallan las salas', () => {
    const { html } = crear({
      instalaciones: vi.fn(() => of(INSTALACIONES)),
      salas: vi.fn(() => throwError(() => new Error('sin conexión'))),
    });

    expect(titulos(html)).toContain('Salas de conferencias');
    expect(html.querySelector('.tarjeta-salas img')?.getAttribute('src')).toBe('img/sin-foto.svg');
  });

  it('enlaza con el catálogo de salas y con la búsqueda de disponibilidad', () => {
    const { html } = crear();

    expect(html.querySelector('a.ver-salas')?.getAttribute('href')).toBe('/salas');
    const buscar = html.querySelector<HTMLAnchorElement>('.banda a')!;
    expect(buscar.textContent).toContain('Buscar disponibilidad');
    expect(buscar.getAttribute('href')).toBe('/disponibilidad');
  });

  it('muestra el estado de carga mientras llega la respuesta', () => {
    const { html } = crear({ instalaciones: vi.fn(() => of()) });

    expect(html.textContent).toContain('Cargando las instalaciones');
  });

  it('muestra un error reintentable si falla la carga', () => {
    const catalogo = { instalaciones: vi.fn(() => throwError(() => new Error('sin conexión'))) };
    const { fixture, html } = crear(catalogo);

    expect(html.textContent).toContain('No se han podido cargar las instalaciones');
    expect(html.querySelector('.rejilla')).toBeNull();

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();

    expect(catalogo.instalaciones).toHaveBeenCalledTimes(2);
  });
});
