import { TestBed } from '@angular/core/testing';
import { By } from '@angular/platform-browser';
import { Router, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { BuscadorDisponibilidad } from '../../catalogo/componentes/buscador-disponibilidad/buscador-disponibilidad';
import { CatalogoService } from '../../catalogo/catalogo.service';
import { Inicio } from './inicio';

const TIPOS = [
  {
    id: 1,
    nombre: 'Doble vista jardín',
    descripcion: 'Habitación doble tranquila con vistas al jardín.',
    tarifas: { baja: 75, media: 95, alta: 125 },
  },
];

const HABITACIONES = [
  {
    id: 7,
    numero: 101,
    planta: 1,
    tipo: TIPOS[0],
    plazas: 2,
    vistas: 'Jardín',
    superficieM2: 24,
    activa: true,
    fotos: [
      {
        id: 3,
        url: '/img/catalogo/bano.jpg',
        tipo: null,
        tamanoBytes: null,
        orden: 1,
        principal: false,
      },
      {
        id: 2,
        url: '/img/catalogo/doble-vista-jardin.jpg',
        tipo: null,
        tamanoBytes: null,
        orden: 0,
        principal: true,
      },
    ],
  },
];

const SALAS = [
  {
    id: 1,
    nombre: 'Sala Atlántico',
    aforo: 120,
    descripcion: 'Nuestra sala más grande.',
    superficieM2: 180,
    activa: true,
    equipamiento: ['Proyector 4K', 'Wifi'],
    servicios: [],
    tarifas: { baja: 60, media: 60, alta: 60 },
    fotos: [],
  },
];

const INSTALACIONES = [
  {
    id: 1,
    nombre: 'Recepción 24 horas',
    descripcion: 'Check-in desde las 15:00.',
    horario: 'Abierta todo el día',
    acceso: 'PUBLICO',
    orden: 1,
    activa: true,
    fotos: [],
  },
];

function catalogoDePrueba(extra: Record<string, unknown> = {}) {
  return {
    tiposHabitacion: () => of(TIPOS),
    habitaciones: () => of(HABITACIONES),
    salas: () => of(SALAS),
    instalaciones: () => of(INSTALACIONES),
    ...extra,
  };
}

describe('Inicio', () => {
  function preparar(catalogo = catalogoDePrueba()) {
    TestBed.configureTestingModule({
      imports: [Inicio],
      providers: [{ provide: CatalogoService, useValue: catalogo }, provideRouter([])],
    });
    const router = TestBed.inject(Router);
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    const fixture = TestBed.createComponent(Inicio);
    fixture.detectChanges();
    return { fixture, navegar };
  }

  it('muestra los tipos, salas e instalaciones que devuelve la API', () => {
    const { fixture } = preparar();
    const texto = (fixture.nativeElement as HTMLElement).textContent;

    expect(texto).toContain('Doble vista jardín');
    expect(texto).toContain('Desde');
    expect(texto).toContain('75');
    expect(texto).toContain('Sala Atlántico');
    expect(texto).toContain('120 personas');
    expect(texto).toContain('Recepción 24 horas');
    expect(texto).toContain('Abierto al público');
  });

  it('pone en cada tipo de habitación la foto principal de sus habitaciones', () => {
    const { fixture } = preparar();
    const img = (fixture.nativeElement as HTMLElement).querySelector(
      'img[alt="Doble vista jardín"]',
    );

    expect(img?.getAttribute('src')).toBe('/img/catalogo/doble-vista-jardin.jpg');
  });

  it('muestra los tipos con la foto por defecto si fallan las habitaciones', () => {
    const { fixture } = preparar(
      catalogoDePrueba({ habitaciones: () => throwError(() => new Error('sin conexión')) }),
    );
    const html = fixture.nativeElement as HTMLElement;

    expect(html.textContent).toContain('Doble vista jardín');
    expect(html.querySelector('img[alt="Doble vista jardín"]')?.getAttribute('src')).toBe(
      'img/sin-foto.svg',
    );
  });

  it('lleva la búsqueda a los resultados con los parámetros elegidos', () => {
    const { fixture, navegar } = preparar();
    const buscador = fixture.debugElement.query(By.directive(BuscadorDisponibilidad))
      .componentInstance as BuscadorDisponibilidad;

    buscador.buscar.emit({
      modo: 'habitacion',
      entrada: '2027-06-28',
      salida: '2027-07-02',
      huespedes: 2,
    });

    expect(navegar).toHaveBeenCalledWith(['/disponibilidad'], {
      queryParams: {
        tipo: 'habitacion',
        entrada: '2027-06-28',
        salida: '2027-07-02',
        huespedes: '2',
      },
    });
  });

  it('muestra un error reintentable si falla la carga del catálogo', () => {
    let intentos = 0;
    const catalogo = catalogoDePrueba({
      tiposHabitacion: () => {
        intentos++;
        return throwError(() => new Error('sin conexión'));
      },
    });
    const { fixture } = preparar(catalogo);
    const el = fixture.nativeElement as HTMLElement;

    expect(el.textContent).toContain('No se ha podido cargar el catálogo');

    el.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();

    expect(intentos).toBe(2);
  });
});
