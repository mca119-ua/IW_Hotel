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
