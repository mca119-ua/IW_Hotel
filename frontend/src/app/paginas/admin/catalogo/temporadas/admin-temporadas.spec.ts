import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Temporada } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminTemporadas } from './admin-temporadas';

const TEMPORADAS: Temporada[] = [
  {
    id: 1,
    nivel: 'ALTA',
    nombre: 'Temporada alta',
    periodos: [{ id: 10, nivel: 'ALTA', fechaInicio: '2027-07-01', fechaFin: '2027-08-31' }],
  },
  { id: 2, nivel: 'BAJA', nombre: 'Temporada baja', periodos: [] },
];

describe('AdminTemporadas', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      temporadas: vi.fn(() => of(TEMPORADAS)),
      crearPeriodo: vi.fn(() => of({})),
      actualizarPeriodo: vi.fn(() => of({})),
      borrarPeriodo: vi.fn(() => of(undefined)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminTemporadas);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as { inicio: string; fin: string };
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('muestra las temporadas con sus periodos', () => {
    const { html } = crear();
    expect(html.textContent).toContain('Temporada alta');
    expect(html.querySelectorAll('tbody tr')).toHaveLength(1);
    expect(html.textContent).toContain('Sin periodos');
  });

  it('detecta un solape antes de llamar a la API', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nuevo periodo').click();
    fixture.detectChanges();
    interno.inicio = '2027-08-15';
    interno.fin = '2027-09-15';
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearPeriodo).not.toHaveBeenCalled();
    expect(html.querySelector('#per-error')?.textContent).toContain('Se solapa');
  });

  it('crea un periodo válido', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nuevo periodo').click();
    fixture.detectChanges();
    interno.inicio = '2027-09-01';
    interno.fin = '2027-09-30';
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearPeriodo).toHaveBeenCalledWith({
      nivel: 'ALTA',
      fechaInicio: '2027-09-01',
      fechaFin: '2027-09-30',
    });
    expect(html.querySelector('[role="status"]')?.textContent).toContain('Periodo creado');
  });

  it('conserva las fechas si el backend rechaza el periodo', () => {
    const rechazo = new HttpErrorResponse({ status: 422, error: { detail: 'Se solapa con otro' } });
    const { fixture, html, interno, boton } = crear({
      crearPeriodo: vi.fn(() => throwError(() => rechazo)),
    });
    boton('Nuevo periodo').click();
    fixture.detectChanges();
    interno.inicio = '2027-09-01';
    interno.fin = '2027-09-30';
    boton('Guardar').click();
    fixture.detectChanges();

    expect(html.querySelector('form [role="alert"]')?.textContent).toContain('Se solapa con otro');
    expect(interno.inicio).toBe('2027-09-01');
  });

  it('edita un periodo sin solaparse consigo mismo', () => {
    const { fixture, catalogo, interno, boton } = crear();
    boton('Editar').click();
    fixture.detectChanges();
    interno.fin = '2027-08-30';
    boton('Guardar').click();
    expect(catalogo.actualizarPeriodo).toHaveBeenCalledWith(10, {
      nivel: 'ALTA',
      fechaInicio: '2027-07-01',
      fechaFin: '2027-08-30',
    });
  });

  it('borra un periodo tras confirmar y avisa de que quedan fechas sin precio', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Eliminar').click();
    fixture.detectChanges();
    expect(catalogo.borrarPeriodo).not.toHaveBeenCalled();
    boton('Confirmar').click();
    fixture.detectChanges();
    expect(catalogo.borrarPeriodo).toHaveBeenCalledWith(10);
    expect(html.querySelector('[role="status"]')?.textContent).toContain('sin precio');
  });
});
