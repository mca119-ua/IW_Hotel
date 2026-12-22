import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { Sala, Suplemento } from '../../../../catalogo/catalogo.modelos';
import { CatalogoService } from '../../../../catalogo/catalogo.service';
import { AdminSalas } from './admin-salas';

const PROYECTOR: Suplemento = {
  id: 5,
  ambito: 'SALA',
  nombre: 'Catering',
  precio: 12,
  unidad: 'PERSONA',
};
const PONIENTE: Sala = {
  id: 4,
  nombre: 'Sala Poniente',
  aforo: 40,
  descripcion: 'Luz natural',
  superficieM2: 60,
  activa: true,
  equipamiento: ['Proyector', 'Pizarra'],
  servicios: [PROYECTOR],
  tarifas: { baja: 30, media: 40, alta: 50 },
  fotos: [],
};

describe('AdminSalas', () => {
  function crear(sobre: Record<string, unknown> = {}) {
    const catalogo = {
      salas: vi.fn(() =>
        of([PONIENTE, { ...PONIENTE, id: 5, nombre: 'Sala Vieja', activa: false }]),
      ),
      suplementos: vi.fn(() => of([PROYECTOR])),
      crearSala: vi.fn(() => of(PONIENTE)),
      actualizarSala: vi.fn(() => of(PONIENTE)),
      bajaSala: vi.fn(() => of(null)),
      ...sobre,
    };
    TestBed.configureTestingModule({
      providers: [{ provide: CatalogoService, useValue: catalogo }],
    });
    const fixture = TestBed.createComponent(AdminSalas);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const interno = fixture.componentInstance as unknown as Record<string, unknown> & {
      tarifas: { set(v: unknown): void };
    };
    const boton = (texto: string) =>
      [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
        b.textContent?.trim().startsWith(texto),
      )!;
    return { fixture, html, catalogo, interno, boton };
  }

  it('lista las salas con tarifa por hora y las inactivas', () => {
    const { html, catalogo } = crear();
    expect(catalogo.salas).toHaveBeenCalledWith({ incluirInactivas: true });
    expect(catalogo.suplementos).toHaveBeenCalledWith('SALA');
    const filas = [...html.querySelectorAll('tbody tr')].map((f) => f.textContent);
    expect(filas[0]).toContain('Sala Poniente');
    expect(filas[1]).toContain('Inactiva');
    expect(html.textContent).toContain('Precios por hora');
  });

  it('crea una sala con equipamiento, servicios y tarifas', () => {
    const { fixture, html, catalogo, interno, boton } = crear();
    boton('Nueva sala').click();
    fixture.detectChanges();
    Object.assign(interno, {
      nombre: ' Sala Levante ',
      aforo: 30,
      descripcion: 'Formaciones',
      equipamiento: 'Proyector, , Pizarra ',
    });
    interno.tarifas.set({ baja: 20, media: 25, alta: 30 });
    html.querySelector<HTMLInputElement>('input[name="servicio-5"]')!.click();
    boton('Guardar').click();

    expect(catalogo.crearSala).toHaveBeenCalledWith({
      nombre: 'Sala Levante',
      aforo: 30,
      descripcion: 'Formaciones',
      superficieM2: null,
      activa: true,
      equipamiento: ['Proyector', 'Pizarra'],
      servicioIds: [5],
      tarifas: { baja: 20, media: 25, alta: 30 },
    });
  });

  it('no envía una sala sin aforo ni tarifas', () => {
    const { fixture, html, catalogo, boton } = crear();
    boton('Nueva sala').click();
    fixture.detectChanges();
    boton('Guardar').click();
    fixture.detectChanges();
    expect(catalogo.crearSala).not.toHaveBeenCalled();
    expect(html.querySelector('#sala-aforo-error')).not.toBeNull();
    expect(html.querySelector('#sala-baja-error')).not.toBeNull();
  });

  it('al editar carga el equipamiento y los servicios de la sala', () => {
    const { fixture, html, interno, boton } = crear();
    boton('Editar').click();
    fixture.detectChanges();
    expect(interno['equipamiento']).toBe('Proyector, Pizarra');
    expect(html.querySelector<HTMLInputElement>('input[name="servicio-5"]')!.checked).toBe(true);
  });

  it('explica que una sala con reservas se desactiva en lugar de borrarse', () => {
    const { fixture, html, boton } = crear({
      bajaSala: vi.fn(() =>
        of({ resultado: 'DESACTIVADA', mensaje: 'La sala tiene reservas: se ha desactivado.' }),
      ),
    });
    boton('Dar de baja').click();
    fixture.detectChanges();
    boton('Confirmar baja').click();
    fixture.detectChanges();
    expect(html.querySelector('[role="status"]')?.textContent).toContain('se ha desactivado');
  });
});
