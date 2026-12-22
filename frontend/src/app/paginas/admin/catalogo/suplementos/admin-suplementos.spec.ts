import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Suplemento } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminSuplementos } from './admin-suplementos';

const MEDIA: Suplemento = {
  id: 1,
  ambito: 'HABITACION',
  nombre: 'Media pensión',
  precio: 60,
  unidad: 'NOCHE',
};
const CATERING: Suplemento = {
  id: 5,
  ambito: 'SALA',
  nombre: 'Catering',
  precio: 12.5,
  unidad: 'PERSONA',
};

describe('AdminSuplementos', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      suplementos: vi.fn(() => of([MEDIA, CATERING])),
      crearSuplemento: vi.fn(() => of(MEDIA)),
      actualizarSuplemento: vi.fn(() => of(MEDIA)),
      borrarSuplemento: vi.fn(() => of(undefined)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminSuplementos);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as Record<string, unknown>;
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('lista los suplementos y avisa de que los precios congelados no cambian', () => {
    const { html, catalogo } = crear();
    expect(catalogo.suplementos).toHaveBeenCalledWith(undefined);
    const filas = [...html.querySelectorAll('tbody tr')].map((f) => f.textContent);
    expect(filas[0]).toContain('Media pensión');
    expect(filas[0]).toContain('habitación');
    expect(filas[1]).toContain('Catering');
    expect(html.textContent).toContain('congelados en reservas');
  });

  it('filtra los suplementos por ámbito', () => {
    const { catalogo, interno } = crear();
    interno['filtroAmbito'] = 'SALA';
    (interno['cargar'] as () => void)();
    expect(catalogo.suplementos).toHaveBeenLastCalledWith('SALA');
  });

  it('crea un suplemento con nombre recortado, precio, ámbito y unidad', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nuevo suplemento').click();
    fixture.detectChanges();
    Object.assign(interno, {
      ambito: 'SALA',
      nombre: ' Catering ',
      precio: 12.5,
      unidad: 'PERSONA',
    });
    boton('Guardar').click();

    expect(catalogo.crearSuplemento).toHaveBeenCalledWith({
      ambito: 'SALA',
      nombre: 'Catering',
      precio: 12.5,
      unidad: 'PERSONA',
    });
    expect(html).toBeTruthy();
  });

  it('no envía un suplemento sin nombre o con precio negativo', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nuevo suplemento').click();
    fixture.detectChanges();
    Object.assign(interno, { nombre: '  ', precio: -1 });
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearSuplemento).not.toHaveBeenCalled();
    expect(html.querySelector('#sup-nombre-error')).not.toBeNull();
    expect(html.querySelector('#sup-precio-error')?.textContent).toContain('negativo');
  });

  it('muestra el error del backend y conserva lo escrito al editar', () => {
    const { fixture, html, interno, boton } = crear({
      actualizarSuplemento: vi.fn(() =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 409,
              error: { detail: 'Ya existe un suplemento con ese nombre en ese ámbito.' },
            }),
        ),
      ),
    });
    boton('Editar').click();
    fixture.detectChanges();
    interno['nombre'] = 'Otro nombre';
    boton('Guardar').click();
    fixture.detectChanges();

    expect(html.querySelector('[role="alert"]')?.textContent).toContain(
      'Ya existe un suplemento con ese nombre',
    );
    expect((interno['editando'] as () => unknown)()).toBe(1);
    expect(interno['nombre']).toBe('Otro nombre');
  });

  it('pide confirmación y borra un suplemento', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Borrar').click();
    fixture.detectChanges();
    expect(catalogo.borrarSuplemento).not.toHaveBeenCalled();
    boton('Confirmar borrado').click();
    fixture.detectChanges();

    expect(catalogo.borrarSuplemento).toHaveBeenCalledWith(1);
    expect(html.querySelector('[role="status"]')?.textContent).toContain('eliminado');
  });

  it('explica por qué no se puede borrar un suplemento usado en reservas', () => {
    const { fixture, html, boton } = crear({
      borrarSuplemento: vi.fn(() =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 409,
              error: { detail: 'El suplemento se ha usado en reservas y no se puede borrar.' },
            }),
        ),
      ),
    });
    boton('Borrar').click();
    fixture.detectChanges();
    boton('Confirmar borrado').click();
    fixture.detectChanges();

    expect(html.querySelector('.mensaje.mal[role="alert"]')?.textContent).toContain(
      'se ha usado en reservas',
    );
  });
});
