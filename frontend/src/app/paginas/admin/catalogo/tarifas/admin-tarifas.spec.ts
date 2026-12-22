import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Sala, TipoHabitacion } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminTarifas } from './admin-tarifas';

const DOBLE: TipoHabitacion = {
  id: 2,
  nombre: 'Doble',
  descripcion: '',
  tarifas: { baja: 75, media: 95, alta: 125 },
};
const SALA = {
  id: 4,
  nombre: 'Sala Poniente',
  activa: true,
  tarifas: { baja: 30, media: 40, alta: 50 },
} as Sala;

describe('AdminTarifas', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      tiposHabitacion: vi.fn(() => of([DOBLE])),
      salas: vi.fn(() => of([SALA])),
      cambiarTarifasTipo: vi.fn(() => of(DOBLE.tarifas)),
      cambiarTarifasSala: vi.fn(() => of(SALA.tarifas)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminTarifas);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as { tarifas: { set(v: unknown): void } };
    const boton = (texto: string, indice = 0) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].filter((b) =>
        b.textContent?.trim().startsWith(texto),
      )[indice];
    return { fixture, html, catalogo, interno, boton };
  }

  it('muestra la matriz de tipos y salas por temporada con el aviso de las reservas', () => {
    const { html } = crear();
    const filas = [...html.querySelectorAll('tbody tr')].map((f) => f.textContent);
    expect(filas).toHaveLength(2);
    expect(filas[0]).toContain('Doble');
    expect(filas[1]).toContain('Sala Poniente');
    expect(html.textContent).toContain('no modifica las reservas ya hechas');
  });

  it('cambia la tarifa de un tipo', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Editar', 0).click();
    fixture.detectChanges();
    interno.tarifas.set({ baja: 80, media: 95, alta: 125 });
    boton('Guardar tarifas').click();
    fixture.detectChanges();

    expect(catalogo.cambiarTarifasTipo).toHaveBeenCalledWith(2, { baja: 80, media: 95, alta: 125 });
    expect(html.querySelector('[role="status"]')?.textContent).toContain('Tarifas de «Doble»');
  });

  it('cambia la tarifa por hora de una sala', () => {
    const { fixture, catalogo, boton } = crear();
    boton('Editar', 1).click();
    fixture.detectChanges();
    boton('Guardar tarifas').click();
    expect(catalogo.cambiarTarifasSala).toHaveBeenCalledWith(4, SALA.tarifas);
  });

  it('no envía precios vacíos o negativos', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Editar', 0).click();
    fixture.detectChanges();
    interno.tarifas.set({ baja: null, media: -5, alta: 125 });
    boton('Guardar tarifas').click();
    fixture.detectChanges();
    expect(catalogo.cambiarTarifasTipo).not.toHaveBeenCalled();
    expect(html.querySelector('#matriz-baja-error')).not.toBeNull();
    expect(html.querySelector('#matriz-media-error')?.textContent).toContain('negativo');
  });

  it('conserva los precios escritos si falla el guardado', () => {
    const fallo = new HttpErrorResponse({ status: 403 });
    const { fixture, html, interno, boton } = crear({
      cambiarTarifasTipo: vi.fn(() => throwError(() => fallo)),
    });
    boton('Editar', 0).click();
    fixture.detectChanges();
    interno.tarifas.set({ baja: 80, media: 95, alta: 125 });
    boton('Guardar tarifas').click();
    fixture.detectChanges();

    expect(html.querySelector('form [role="alert"]')?.textContent).toContain('No tienes permiso');
    expect(html.querySelector<HTMLInputElement>('#matriz-baja')?.value).toBe('80');
  });
});
