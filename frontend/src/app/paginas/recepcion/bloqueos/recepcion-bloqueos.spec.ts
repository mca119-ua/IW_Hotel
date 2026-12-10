import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { CatalogoService } from '../../../catalogo/catalogo.service';
import { hoyISO } from '../../../catalogo/formato';
import { SALA_PONIENTE, bloqueo, panelDia } from '../../../recepcion/datos-prueba';
import { periodoBloqueo } from '../../../recepcion/formato-recepcion';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { MAR, habitacion } from '../../habitaciones/datos-prueba';
import { RecepcionBloqueos } from './recepcion-bloqueos';

const HOY = hoyISO();

function crearRecepcion() {
  return {
    panel: vi.fn(() => of(panelDia({ bloqueos: [bloqueo()] }))),
    crearBloqueo: vi.fn(() =>
      of(bloqueo({ id: 6, nombreEspacio: 'Habitación 305', motivo: 'Pintura' })),
    ),
    desbloquear: vi.fn(() => of(undefined)),
  };
}

function crearCatalogo() {
  return {
    habitaciones: vi.fn(() =>
      of([habitacion(305, MAR, 2, 'Mar', 28), habitacion(214, MAR, 2, 'Mar', 28)]),
    ),
    salas: vi.fn(() => of([SALA_PONIENTE])),
  };
}

describe('RecepcionBloqueos', () => {
  function crear(recepcion = crearRecepcion(), catalogo = crearCatalogo()) {
    TestBed.configureTestingModule({
      imports: [RecepcionBloqueos],
      providers: [
        provideRouter([]),
        { provide: RecepcionService, useValue: recepcion },
        { provide: CatalogoService, useValue: catalogo },
      ],
    });
    const fixture = TestBed.createComponent(RecepcionBloqueos);
    fixture.detectChanges();
    const html = fixture.nativeElement as HTMLElement;
    const cambiar = (selector: string, valor: string, evento = 'change') => {
      const campo = html.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
      campo.value = valor;
      campo.dispatchEvent(new Event(evento));
      fixture.detectChanges();
    };
    const enviar = () => {
      html.querySelector('form')!.dispatchEvent(new Event('submit'));
      fixture.detectChanges();
    };
    const pulsar = (texto: string) => {
      [...html.querySelectorAll('button')].find((b) => b.textContent?.trim() === texto)!.click();
      fixture.detectChanges();
    };
    return { fixture, html, recepcion, cambiar, enviar, pulsar };
  }

  it('lista los bloqueos activos del día y los espacios que se pueden bloquear', () => {
    const { html, recepcion } = crear();

    expect(recepcion.panel).toHaveBeenCalledWith(HOY);
    expect(html.querySelector('h2')?.textContent).toContain('Bloqueos activos hoy');
    expect(html.textContent).toContain('Habitación 214');
    expect(html.textContent).toContain('Reparación del baño');
    expect(html.textContent).toContain('por María Gil');

    const opciones = [...html.querySelectorAll('#espacio option')].map((o) =>
      o.textContent?.trim(),
    );
    expect(opciones).toEqual([
      'Elige un espacio',
      'Habitación 214 (Doble vista mar)',
      'Habitación 305 (Doble vista mar)',
      'Sala Poniente',
    ]);
  });

  it('consulta los bloqueos de otro día', () => {
    const { html, recepcion, cambiar } = crear();
    recepcion.panel.mockReturnValue(of(panelDia()));

    cambiar('#fecha-bloqueos', '2027-01-15');

    expect(recepcion.panel).toHaveBeenLastCalledWith('2027-01-15');
    expect(html.textContent).toContain('No hay espacios bloqueados ese día.');
  });

  it('valida el formulario antes de enviarlo', () => {
    const { html, recepcion, cambiar, enviar } = crear();

    cambiar('#hasta', HOY);
    enviar();

    expect(html.textContent).toContain('Elige el espacio');
    expect(html.textContent).toContain('al menos una noche');
    expect(html.textContent).toContain('Indica el motivo');
    expect(recepcion.crearBloqueo).not.toHaveBeenCalled();
  });

  it('bloquea una habitación como una estancia', () => {
    const { html, recepcion, cambiar, enviar } = crear();

    cambiar('#espacio', '305');
    cambiar('#desde', '2027-07-10');
    cambiar('#hasta', '2027-07-12');
    cambiar('#motivo', ' Pintura ', 'input');
    enviar();

    expect(recepcion.crearBloqueo).toHaveBeenCalledWith({
      espacioId: 305,
      ...periodoBloqueo('HABITACION', '2027-07-10', '2027-07-12'),
      motivo: 'Pintura',
    });
    expect(html.querySelector('.exito')?.textContent).toContain('Habitación 305 bloqueado');
    expect(recepcion.panel).toHaveBeenCalledTimes(2);
  });

  it('bloquea una sala los días completos', () => {
    const { html, recepcion, cambiar, enviar } = crear();

    cambiar('#espacio', '301');
    expect(html.textContent).toContain('Las salas se bloquean los días completos');
    cambiar('#desde', '2027-07-10');
    cambiar('#hasta', '2027-07-10');
    cambiar('#motivo', 'Evento privado', 'input');
    enviar();

    expect(recepcion.crearBloqueo).toHaveBeenCalledWith({
      espacioId: 301,
      ...periodoBloqueo('SALA', '2027-07-10', '2027-07-10'),
      motivo: 'Evento privado',
    });
  });

  it('lista las reservas que impiden el bloqueo sin perder lo escrito', () => {
    const recepcion = crearRecepcion();
    recepcion.crearBloqueo.mockReturnValue(
      throwError(
        () =>
          new HttpErrorResponse({
            status: 409,
            error: {
              status: 409,
              detail: 'El espacio tiene reservas activas.',
              reservasAfectadas: [
                {
                  localizador: 'IMP-2612-7KQ4ZP',
                  estado: 'CONFIRMADA',
                  inicio: '2027-07-10T15:00:00+02:00',
                  fin: '2027-07-12T12:00:00+02:00',
                  cliente: 'Lucía Martínez Soler',
                },
              ],
            },
          }),
      ),
    );
    const { html, cambiar, enviar } = crear(recepcion);

    cambiar('#espacio', '305');
    cambiar('#desde', '2027-07-10');
    cambiar('#hasta', '2027-07-12');
    cambiar('#motivo', 'Pintura', 'input');
    enviar();

    const conflicto = html.querySelector('.conflicto')!;
    expect(conflicto.textContent).toContain('No se puede bloquear Habitación 305');
    expect(conflicto.textContent).toContain('tiene 1 reserva activa');
    expect(conflicto.textContent).toContain('Lucía Martínez Soler');
    expect(conflicto.querySelector('a')?.getAttribute('href')).toBe(
      '/recepcion/reservas/IMP-2612-7KQ4ZP',
    );
    expect(html.querySelector<HTMLInputElement>('#motivo')!.value).toBe('Pintura');
  });

  it('desbloquea un espacio tras confirmarlo', () => {
    const { html, recepcion, pulsar } = crear();

    pulsar('Desbloquear');
    expect(html.textContent).toContain('¿Desbloquear?');
    pulsar('Sí, desbloquear');

    expect(recepcion.desbloquear).toHaveBeenCalledWith(5);
    expect(html.querySelector('.exito')?.textContent).toContain('Habitación 214 desbloqueado');
  });

  it('avisa si no se pueden cargar los bloqueos', () => {
    const recepcion = crearRecepcion();
    recepcion.panel.mockReturnValue(throwError(() => new Error()));
    const { html } = crear(recepcion);
    expect(html.textContent).toContain('No se han podido cargar los bloqueos');
  });
});
