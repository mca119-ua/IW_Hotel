import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Observable, Subject, of, throwError } from 'rxjs';
import { RangoInforme, ResumenInformes } from '../../../informes/informes.modelos';
import { InformesService } from '../../../informes/informes.service';
import { AuthService } from '../../../seguridad/auth.service';
import { LUCIA } from '../../../seguridad/datos-prueba';
import { PanelAdmin } from './panel-admin';

const DICIEMBRE: ResumenInformes = {
  desde: '2026-12-01',
  hasta: '2026-12-31',
  ingresos: 48250,
  ocupacion: 74,
  nochesOcupadas: 844,
  nochesDisponibles: 1140,
  reservas: 291,
  reservasCanceladas: 1,
  usoSalas: 61,
  horasSalas: 209,
};
const NOVIEMBRE: ResumenInformes = {
  ...DICIEMBRE,
  desde: '2026-11-01',
  hasta: '2026-11-30',
  ingresos: 38600,
  ocupacion: 69,
  reservas: 300,
  usoSalas: 61,
};
const VACIO: ResumenInformes = {
  ...DICIEMBRE,
  ingresos: 0,
  ocupacion: 0,
  nochesOcupadas: 0,
  reservas: 0,
  reservasCanceladas: 0,
  usoSalas: 0,
  horasSalas: 0,
};

describe('PanelAdmin', () => {
  beforeEach(() => {
    vi.useFakeTimers({ now: new Date(2026, 11, 21, 12), toFake: ['Date'] });
  });

  afterEach(() => vi.useRealTimers());

  function crear(
    actual: Observable<ResumenInformes> = of(DICIEMBRE),
    anterior: Observable<ResumenInformes> = of(NOVIEMBRE),
  ) {
    const respuestas: Record<string, Observable<ResumenInformes>> = {
      '2026-12-01': actual,
      '2026-11-01': anterior,
    };
    const informes = { resumen: vi.fn((rango: RangoInforme) => respuestas[rango.desde]) };
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: InformesService, useValue: informes },
        { provide: AuthService, useValue: { usuario: () => ({ ...LUCIA, nombre: 'Elena' }) } },
      ],
    });
    const fixture = TestBed.createComponent(PanelAdmin);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const texto = () => (html.textContent ?? '').replace(/\s+/g, ' ');
    return { fixture, html, informes, texto };
  }

  it('muestra los cuatro indicadores del mes comparados con el anterior', () => {
    const { html, informes, texto } = crear();

    expect(informes.resumen).toHaveBeenCalledWith({ desde: '2026-12-01', hasta: '2026-12-31' });
    expect(informes.resumen).toHaveBeenCalledWith({ desde: '2026-11-01', hasta: '2026-11-30' });
    expect(texto()).toContain('Hola, Elena');
    expect(texto()).toContain('Diciembre de 2026');
    const indicadores = [...html.querySelectorAll('.indicadores li')].map((li) =>
      li.textContent!.replace(/\s+/g, ' '),
    );
    expect(indicadores).toHaveLength(4);
    expect(indicadores[0]).toMatch(/48\.250,00 €.*▲ 25 % más que en noviembre/);
    expect(indicadores[1]).toMatch(/74 %.*844 de 1\.140 noches.*▲ 5 puntos más que en noviembre/);
    expect(indicadores[2]).toMatch(/291.*1 cancelada.*▼ 3 % menos que en noviembre/);
    expect(indicadores[3]).toMatch(/61 %.*209 horas reservadas.*Igual que en noviembre/);
  });

  it('enlaza con las secciones de administración y con recepción', () => {
    const { html, texto } = crear();

    const rutas = [...html.querySelectorAll('a.acceso')].map((a) => a.getAttribute('href'));
    expect(rutas).toEqual([
      '/admin/catalogo',
      '/admin/usuarios',
      '/admin/informes',
      '/admin/mensajes',
      '/recepcion',
    ]);
    expect(texto()).not.toContain('Próximamente');
  });

  it('sin datos el mes anterior no da porcentajes', () => {
    const { texto } = crear(of(DICIEMBRE), of(VACIO));

    expect(texto()).not.toContain('% más');
    expect(texto()).toContain('74 puntos más que en noviembre');
  });

  it('muestra el mes aunque falle la comparación', () => {
    const { html, texto } = crear(
      of(DICIEMBRE),
      throwError(() => new Error()),
    );

    expect(texto()).toContain('48.250,00');
    expect(html.querySelector('.variacion')).toBeNull();
    expect(texto()).toContain('No se han podido cargar los datos de noviembre');
  });

  it('avisa si todavía no hay actividad', () => {
    const { texto } = crear(of(VACIO));
    expect(texto()).toContain('Todavía no hay reservas, estancias ni ingresos este mes');
  });

  it('indica que está cargando', () => {
    const { texto } = crear(new Subject<ResumenInformes>());
    expect(texto()).toContain('Cargando el resumen');
  });

  it('explica el error y permite reintentar, con los accesos a la vista', () => {
    const { fixture, html, informes, texto } = crear(throwError(() => new Error()));

    expect(html.querySelector('[role="alert"]')?.textContent).toContain('No se ha podido cargar');
    expect(html.querySelectorAll('a.acceso')).toHaveLength(5);

    informes.resumen.mockReturnValue(of(DICIEMBRE));
    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();
    expect(texto()).toContain('48.250,00');
  });
});
