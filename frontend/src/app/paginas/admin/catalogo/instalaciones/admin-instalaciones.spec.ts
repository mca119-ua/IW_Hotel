import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { of, throwError } from 'rxjs';
import { Instalacion } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminInstalaciones } from './admin-instalaciones';

const PISCINA: Instalacion = {
  id: 2,
  nombre: 'Piscina exterior',
  descripcion: 'Piscina con solárium.',
  horario: 'De junio a septiembre, 10:00 – 20:00',
  acceso: 'PUBLICO',
  orden: 1,
  activa: true,
  fotos: [],
};
const SPA: Instalacion = {
  ...PISCINA,
  id: 3,
  nombre: 'Spa',
  acceso: 'SOLO_ALOJADOS',
  orden: 2,
  activa: false,
};

describe('AdminInstalaciones', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      instalaciones: vi.fn(() => of([PISCINA, SPA])),
      crearInstalacion: vi.fn(() => of(PISCINA)),
      actualizarInstalacion: vi.fn((id: number, peticion: Record<string, unknown>) =>
        of({ ...PISCINA, ...peticion, id }),
      ),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminInstalaciones);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as Record<string, unknown>;
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('lista las instalaciones incluidas las ocultas', () => {
    const { html, catalogo } = crear();
    expect(catalogo.instalaciones).toHaveBeenCalledWith(true);
    const filas = [...html.querySelectorAll('tbody tr')].map((f) => f.textContent);
    expect(filas[0]).toContain('Piscina exterior');
    expect(filas[0]).toContain('Visible');
    expect(filas[1]).toContain('Spa');
    expect(filas[1]).toContain('Oculta');
    expect(html.textContent).toContain('no la borra');
  });

  it('crea una instalación con sus datos de escaparate', () => {
    const { fixture, catalogo, interno, boton } = crear();
    boton('Nueva instalación').click();
    fixture.detectChanges();
    Object.assign(interno, {
      nombre: ' Gimnasio ',
      descripcion: ' ',
      horario: ' 24 horas ',
      acceso: 'SOLO_ALOJADOS',
      orden: 4,
      activa: true,
    });
    boton('Guardar').click();

    expect(catalogo.crearInstalacion).toHaveBeenCalledWith({
      nombre: 'Gimnasio',
      descripcion: null,
      horario: '24 horas',
      acceso: 'SOLO_ALOJADOS',
      orden: 4,
      activa: true,
    });
  });

  it('no envía una instalación sin nombre o con orden negativo', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nueva instalación').click();
    fixture.detectChanges();
    Object.assign(interno, { nombre: '', orden: -1 });
    boton('Guardar').click();
    fixture.detectChanges();

    expect(catalogo.crearInstalacion).not.toHaveBeenCalled();
    expect(html.querySelector('#inst-nombre-error')).not.toBeNull();
    expect(html.querySelector('#inst-orden-error')).not.toBeNull();
  });

  it('oculta una instalación con un PUT sin borrarla (RF-29)', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Ocultar').click();
    fixture.detectChanges();

    expect(catalogo.actualizarInstalacion).toHaveBeenCalledWith(
      2,
      expect.objectContaining({ nombre: 'Piscina exterior', activa: false }),
    );
    expect(html.querySelector('[role="status"]')?.textContent).toContain('no se ha borrado');
  });

  it('vuelve a mostrar una instalación oculta', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Mostrar').click();
    fixture.detectChanges();

    expect(catalogo.actualizarInstalacion).toHaveBeenCalledWith(
      3,
      expect.objectContaining({ nombre: 'Spa', activa: true }),
    );
    expect(html.querySelector('[role="status"]')?.textContent).toContain('visible de nuevo');
  });

  it('muestra el error del backend y conserva el formulario', () => {
    const { fixture, html, interno, boton } = crear({
      actualizarInstalacion: vi.fn(() =>
        throwError(
          () =>
            new HttpErrorResponse({
              status: 422,
              error: { detail: 'El nombre no es válido.' },
            }),
        ),
      ),
    });
    boton('Editar').click();
    fixture.detectChanges();
    interno['nombre'] = 'Otro nombre';
    boton('Guardar').click();
    fixture.detectChanges();

    expect(html.querySelector('[role="alert"]')?.textContent).toContain('El nombre no es válido');
    expect((interno['editando'] as () => unknown)()).toBe(2);
    expect(interno['nombre']).toBe('Otro nombre');
  });
});
