import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { misReservasDePrueba, reservaDePrueba } from '../../reservas/datos-prueba';
import { ReservasService } from '../../reservas/reservas.service';
import { LUCIA } from '../../seguridad/datos-prueba';
import { AuthService } from '../../seguridad/auth.service';
import { Panel } from './panel';

describe('Panel', () => {
  async function crear(
    area: 'cliente' | 'recepcion',
    servicio: { misReservas: ReturnType<typeof vi.fn> },
  ) {
    await TestBed.configureTestingModule({
      imports: [Panel],
      providers: [
        provideRouter([]),
        { provide: ReservasService, useValue: servicio },
        { provide: AuthService, useValue: { usuario: () => LUCIA } },
      ],
    }).compileComponents();
    const fixture = TestBed.createComponent(Panel);
    fixture.componentRef.setInput('area', area);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement };
  }

  it('muestra la próxima estancia y el resumen de reservas del cliente', async () => {
    const servicio = {
      misReservas: vi.fn(() =>
        of(
          misReservasDePrueba({
            futuras: [reservaDePrueba()],
            pasadas: [reservaDePrueba({ localizador: 'IMP-2501-AAAAAA' })],
          }),
        ),
      ),
    };
    const { html } = await crear('cliente', servicio);

    expect(servicio.misReservas).toHaveBeenCalled();
    expect(html.textContent).toContain('Hola, Lucía');
    expect(html.textContent).toContain('Habitación 101');
    expect(html.textContent).toContain('IMP-2612-7KQ4ZP');
    expect(html.textContent).toContain('Próximas');
    expect(html.textContent).toContain('1');
  });

  it('no pide reservas en las zonas que no son de cliente', async () => {
    const servicio = { misReservas: vi.fn(() => of(misReservasDePrueba())) };
    const { html } = await crear('recepcion', servicio);

    expect(servicio.misReservas).not.toHaveBeenCalled();
    expect(html.textContent).not.toContain('Tu próxima estancia');
  });
});
