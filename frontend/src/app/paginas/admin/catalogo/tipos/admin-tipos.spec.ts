import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { TipoHabitacion } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminTipos } from './admin-tipos';

const DOBLE: TipoHabitacion = {
  id: 2,
  nombre: 'Doble',
  descripcion: 'Dos camas',
  tarifas: { baja: 75, media: 95, alta: 125 },
};

describe('AdminTipos', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      tiposHabitacion: vi.fn(() => of([DOBLE])),
      crearTipoHabitacion: vi.fn(() => of(DOBLE)),
      actualizarTipoHabitacion: vi.fn(() => of(DOBLE)),
      borrarTipoHabitacion: vi.fn(() => of(undefined)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminTipos);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as {
      nombre: string;
      tarifas: { set(v: unknown): void };
    };
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('lista los tipos con sus tarifas y avisa de que no afectan a reservas hechas', () => {
    const { html } = crear();
    expect(html.querySelector('tbody tr')?.textContent).toContain('Doble');
    expect(html.textContent).toContain('no modifica las reservas ya hechas');
  });

  it('exige nombre y las tres tarifas', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Nuevo tipo').click();
    fixture.detectChanges();
    boton('Guardar').click();
    fixture.detectChanges();
    expect(catalogo.crearTipoHabitacion).not.toHaveBeenCalled();
    expect(html.querySelector('#tipo-nombre-error')).not.toBeNull();
    expect(html.querySelector('#tipo-baja-error')?.textContent).toContain('Indica el precio');
  });

  it('crea un tipo con sus tarifas', () => {
    const { fixture, catalogo, interno, boton } = crear();
    boton('Nuevo tipo').click();
    fixture.detectChanges();
    interno.nombre = 'Triple';
    interno.tarifas.set({ baja: 80, media: 100, alta: 130 });
    boton('Guardar').click();
    expect(catalogo.crearTipoHabitacion).toHaveBeenCalledWith({
      nombre: 'Triple',
      descripcion: null,
      tarifas: { baja: 80, media: 100, alta: 130 },
    });
  });

  it('al editar carga los datos y avisa tras guardar de que las reservas no cambian', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Editar').click();
    fixture.detectChanges();
    expect(interno.nombre).toBe('Doble');
    boton('Guardar').click();
    fixture.detectChanges();
    expect(catalogo.actualizarTipoHabitacion).toHaveBeenCalledWith(2, expect.anything());
    expect(html.querySelector('[role="status"]')?.textContent).toContain(
      'no modifica las reservas',
    );
  });

  it('muestra el 409 al borrar un tipo con habitaciones', () => {
    const conflicto = new HttpErrorResponse({
      status: 409,
      error: { detail: 'Hay habitaciones de ese tipo' },
    });
    const { fixture, html, boton } = crear({
      borrarTipoHabitacion: vi.fn(() => throwError(() => conflicto)),
    });
    boton('Eliminar').click();
    fixture.detectChanges();
    boton('Confirmar').click();
    fixture.detectChanges();
    expect(html.querySelector('.mensaje.mal')?.textContent).toContain(
      'Hay habitaciones de ese tipo',
    );
  });

  it('elimina un tipo sin habitaciones', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Eliminar').click();
    fixture.detectChanges();
    boton('Confirmar').click();
    fixture.detectChanges();
    expect(catalogo.borrarTipoHabitacion).toHaveBeenCalledWith(2);
    expect(html.querySelector('[role="status"]')?.textContent).toContain('eliminado');
  });
});
