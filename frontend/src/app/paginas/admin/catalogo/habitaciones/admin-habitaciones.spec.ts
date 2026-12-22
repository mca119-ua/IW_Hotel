import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Habitacion, TipoHabitacion } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminHabitaciones } from './admin-habitaciones';

const TIPO: TipoHabitacion = {
  id: 2,
  nombre: 'Doble',
  descripcion: '',
  tarifas: { baja: 75, media: 95, alta: 125 },
};

const H501: Habitacion = {
  id: 7,
  numero: 501,
  planta: 5,
  tipo: TIPO,
  plazas: 2,
  vistas: 'Jardín',
  superficieM2: 24,
  activa: true,
  fotos: [],
};
const H502: Habitacion = { ...H501, id: 8, numero: 502, activa: false };

interface Interno {
  form: Record<string, unknown>;
  editando: () => unknown;
  incluirInactivas: boolean;
}

describe('AdminHabitaciones', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      habitaciones: vi.fn(() => of([H501, H502])),
      tiposHabitacion: vi.fn(() => of([TIPO])),
      crearHabitacion: vi.fn(() => of(H501)),
      actualizarHabitacion: vi.fn(() => of(H501)),
      bajaHabitacion: vi.fn(() => of(null)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminHabitaciones);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as Interno;
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('lista las habitaciones, también las inactivas, con su estado', () => {
    const { html, catalogo } = crear();
    expect(catalogo.habitaciones).toHaveBeenCalledWith(
      expect.objectContaining({ incluirInactivas: true }),
    );
    const filas = [...html.querySelectorAll('tbody tr')].map((f) => f.textContent);
    expect(filas).toHaveLength(2);
    expect(filas[0]).toContain('501');
    expect(filas[1]).toContain('Inactiva');
  });

  it('vuelve a pedir la lista al cambiar los filtros', () => {
    const { fixture, catalogo, interno } = crear();
    interno.incluirInactivas = false;
    (fixture.componentInstance as unknown as { cargar(): void }).cargar();
    expect(catalogo.habitaciones).toHaveBeenLastCalledWith({
      incluirInactivas: false,
      tipoId: undefined,
      planta: undefined,
    });
  });

  it('no envía una habitación incompleta y marca los campos', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Nueva habitación').click();
    fixture.detectChanges();
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearHabitacion).not.toHaveBeenCalled();
    expect(html.querySelector('#hab-numero')?.getAttribute('aria-invalid')).toBe('true');
    expect(html.querySelector('#hab-numero-error')?.textContent).toContain('número');
  });

  it('crea una habitación con los datos del formulario', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nueva habitación').click();
    fixture.detectChanges();
    Object.assign(interno.form, {
      numero: 501,
      planta: 5,
      tipoId: 2,
      plazas: 2,
      vistas: ' Jardín ',
    });
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearHabitacion).toHaveBeenCalledWith({
      numero: 501,
      planta: 5,
      tipoId: 2,
      plazas: 2,
      vistas: 'Jardín',
      superficieM2: null,
      activa: true,
    });
    expect(html.querySelector('[role="status"]')?.textContent).toContain('Habitación 501 creada');
    expect(interno.editando()).toBeNull();
  });

  it('conserva lo escrito y explica el error del backend (409)', () => {
    const conflicto = new HttpErrorResponse({
      status: 409,
      error: { detail: 'Ya existe la habitación 501' },
    });
    const { fixture, html, interno, boton } = crear({
      crearHabitacion: vi.fn(() => throwError(() => conflicto)),
    });
    boton('Nueva habitación').click();
    fixture.detectChanges();
    Object.assign(interno.form, { numero: 501, planta: 5, tipoId: 2, plazas: 2 });
    boton('Guardar').click();
    fixture.detectChanges();

    expect(html.querySelector('form [role="alert"]')?.textContent).toContain(
      'Ya existe la habitación 501',
    );
    expect(interno.editando()).toBe('nueva');
    expect(interno.form['numero']).toBe(501);
  });

  it('edita una habitación existente', () => {
    const { fixture, catalogo, interno, boton } = crear();
    boton('Editar').click();
    fixture.detectChanges();
    expect(interno.form['numero']).toBe(501);
    boton('Guardar').click();
    expect(catalogo.actualizarHabitacion).toHaveBeenCalledWith(
      7,
      expect.objectContaining({ numero: 501 }),
    );
  });

  it('pide confirmación y muestra que una baja con reservas es una desactivación', () => {
    const resultado = {
      resultado: 'DESACTIVADA',
      mensaje: 'La habitación tiene reservas o bloqueos: se ha desactivado en lugar de eliminarse.',
    };
    const { fixture, html, catalogo, boton } = crear({
      bajaHabitacion: vi.fn(() => of(resultado)),
    });
    boton('Dar de baja').click();
    fixture.detectChanges();
    expect(catalogo.bajaHabitacion).not.toHaveBeenCalled();
    expect(html.querySelector('[role="alertdialog"]')?.textContent).toContain('desactivará');

    boton('Confirmar baja').click();
    fixture.detectChanges();
    expect(catalogo.bajaHabitacion).toHaveBeenCalledWith(7);
    expect(html.querySelector('[role="status"]')?.textContent).toContain('se ha desactivado');
  });

  it('avisa de que se ha eliminado si no tenía reservas', () => {
    const { fixture, html, boton } = crear();
    boton('Dar de baja').click();
    fixture.detectChanges();
    boton('Confirmar baja').click();
    fixture.detectChanges();
    expect(html.querySelector('[role="status"]')?.textContent).toContain(
      'Se ha eliminado la habitación 501',
    );
  });

  it('explica un error al cargar y permite reintentar', () => {
    const habitaciones = vi
      .fn()
      .mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 500 })))
      .mockReturnValue(of([H501]));
    const { fixture, html } = crear({ habitaciones });
    expect(html.querySelector('[role="alert"]')?.textContent).toContain('No se han podido cargar');
    html.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    fixture.detectChanges();
    expect(html.querySelectorAll('tbody tr')).toHaveLength(1);
  });
});
