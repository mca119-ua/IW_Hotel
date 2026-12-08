import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { Sala, Suplemento } from '../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { AuthService } from '../../seguridad/auth.service';
import { Salas } from './salas';

function sala(
  id: number,
  nombre: string,
  aforo: number,
  superficieM2: number,
  precio: number,
  equipamiento: string[],
): Sala {
  return {
    id,
    nombre,
    aforo,
    descripcion: `Descripción de ${nombre}.`,
    superficieM2,
    activa: true,
    equipamiento,
    servicios: [],
    tarifas: { baja: precio, media: precio, alta: precio },
    fotos: [
      {
        id,
        url: '/img/sin-foto.svg',
        tipo: null,
        tamanoBytes: null,
        orden: 0,
        principal: true,
      },
    ],
  };
}

const SALAS: Sala[] = [
  sala(1, 'Sala Atlántico', 120, 180, 60, ['Proyector 4K', 'Escenario', 'Wifi']),
  sala(2, 'Sala Poniente', 60, 90, 40, ['Proyector', 'Pizarra', 'Climatización']),
  sala(3, 'Sala Mirador', 20, 35, 20, ['Pantalla', 'Mesa de juntas']),
];

const SERVICIOS: Suplemento[] = [
  { id: 5, ambito: 'SALA', nombre: 'Solo sala', precio: 0, unidad: 'HORA' },
  { id: 6, ambito: 'SALA', nombre: 'Con cátering', precio: 12, unidad: 'PERSONA' },
  { id: 7, ambito: 'SALA', nombre: 'Con asistentes', precio: 25, unidad: 'HORA' },
];

function crearCatalogo(extra: Record<string, unknown> = {}) {
  return {
    salas: vi.fn(() => of(SALAS)),
    suplementos: vi.fn(() => of(SERVICIOS)),
    ...extra,
  };
}

describe('Salas', () => {
  async function crear(catalogo = crearCatalogo(), usuario: unknown = null) {
    TestBed.configureTestingModule({
      imports: [Salas],
      providers: [
        provideRouter([{ path: 'iniciar-sesion', children: [] }]),
        { provide: CatalogoService, useValue: catalogo },
        { provide: AuthService, useValue: { usuario: () => usuario } },
      ],
    });
    const fixture = TestBed.createComponent(Salas);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, catalogo };
  }

  function cambiar(html: HTMLElement, selector: string, valor: string): void {
    const select = html.querySelector<HTMLSelectElement>(selector)!;
    select.value = valor;
    select.dispatchEvent(new Event('change'));
  }

  /** Títulos de las tarjetas visibles (sin la tabla de tarifas, que lista todas). */
  function tarjetas(html: HTMLElement): string[] {
    return [...html.querySelectorAll<HTMLElement>('.rejilla h3')].map(
      (titulo) => titulo.textContent?.trim() ?? '',
    );
  }

  it('muestra las salas con aforo, equipamiento, precios y servicios', async () => {
    const { html } = await crear();

    expect(html.textContent).toContain('Sala Atlántico');
    expect(html.textContent).toContain('Aforo hasta 120 personas');
    expect(html.textContent).toContain('Proyector 4K');
    expect(html.textContent).toContain('60');
    expect(html.textContent).toContain('480');
    expect(html.textContent).toContain('Con cátering');
    expect(html.textContent).toContain('12');
    expect(html.textContent).toContain('Solo sala');
    expect(html.textContent).toContain('Incluido');
  });

  it('filtra por aforo mínimo', async () => {
    const { fixture, html } = await crear();

    cambiar(html, '#aforo', '100');
    fixture.detectChanges();

    expect(tarjetas(html)).toEqual(['Sala Atlántico']);
    expect(html.textContent).toContain('1 sala disponible');
  });

  it('filtra por equipamiento', async () => {
    const { fixture, html } = await crear();

    cambiar(html, '#equipo', 'Pizarra');
    fixture.detectChanges();

    expect(tarjetas(html)).toEqual(['Sala Poniente']);
  });

  it('muestra el estado vacío y permite quitar los filtros', async () => {
    const { fixture, html } = await crear();

    cambiar(html, '#aforo', '100');
    cambiar(html, '#equipo', 'Pizarra');
    fixture.detectChanges();

    expect(html.textContent).toContain('No hay salas que cumplan esos filtros');

    const quitar = [...html.querySelectorAll<HTMLButtonElement>('button')].find((boton) =>
      boton.textContent?.includes('Quitar filtros'),
    )!;
    quitar.click();
    fixture.detectChanges();

    expect(html.textContent).toContain('Sala Atlántico');
    expect(html.textContent).toContain('Sala Mirador');
  });

  it('muestra un error reintentable si falla la carga', async () => {
    const catalogo = crearCatalogo({
      salas: vi.fn(() => throwError(() => new Error('sin conexión'))),
    });
    const { fixture, html } = await crear(catalogo);

    expect(html.textContent).toContain('No se han podido cargar las salas');

    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();

    expect(catalogo.salas).toHaveBeenCalledTimes(2);
  });

  it('lleva al login cuando no hay sesión', async () => {
    const { html } = await crear();

    const reservar = html.querySelector<HTMLAnchorElement>('a.reservar')!;
    expect(reservar.textContent).toContain('Reservar sala');
    expect(reservar.getAttribute('href')).toBe('/iniciar-sesion');
  });

  it('muestra «Próximamente» cuando ya hay sesión', async () => {
    const { html } = await crear(crearCatalogo(), { nombre: 'Marcos', rol: 'CLIENTE' });

    expect(html.querySelector('a.reservar')).toBeNull();
    const boton = html.querySelector<HTMLButtonElement>('button.reservar')!;
    expect(boton.textContent).toContain('Próximamente');
    expect(boton.disabled).toBe(true);
  });
});
