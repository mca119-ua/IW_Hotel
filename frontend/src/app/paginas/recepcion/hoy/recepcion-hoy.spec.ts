import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { Observable, of, throwError } from 'rxjs';
import { hoyISO, sumarDias } from '../../../catalogo/formato';
import { bloqueo, panelDia, reservaRecepcion } from '../../../recepcion/datos-prueba';
import { PanelDia } from '../../../recepcion/recepcion.modelos';
import { RecepcionService } from '../../../recepcion/recepcion.service';
import { RecepcionHoy } from './recepcion-hoy';

const HOY = hoyISO();
const AYER = sumarDias(HOY, -1);

const PANEL_HOY = panelDia({
  fecha: HOY,
  llegadas: [reservaRecepcion(), reservaRecepcion({ localizador: 'IMP-2612-AAAAAA' })],
  salidas: [reservaRecepcion({ localizador: 'IMP-2612-BBBBBB' }, { importePendiente: 0 })],
  bloqueos: [bloqueo()],
});
const PANEL_AYER = panelDia({
  fecha: AYER,
  llegadas: [reservaRecepcion()],
  salidas: [reservaRecepcion()],
});

function crearRecepcion(
  paneles: Record<string, PanelDia> = { [HOY]: PANEL_HOY, [AYER]: PANEL_AYER },
) {
  return {
    panel: vi.fn((fecha: string) =>
      paneles[fecha] ? of(paneles[fecha]) : of(panelDia({ fecha })),
    ),
  };
}

describe('RecepcionHoy', () => {
  function crear(recepcion: { panel: ReturnType<typeof vi.fn> } = crearRecepcion()) {
    TestBed.configureTestingModule({
      imports: [RecepcionHoy],
      providers: [provideRouter([]), { provide: RecepcionService, useValue: recepcion }],
    });
    const fixture = TestBed.createComponent(RecepcionHoy);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, recepcion };
  }

  it('muestra llegadas, salidas, ocupación y bloqueos comparados con ayer', () => {
    const { html, recepcion } = crear();

    expect(recepcion.panel).toHaveBeenCalledWith(HOY);
    expect(recepcion.panel).toHaveBeenCalledWith(AYER);
    const indicadores = [...html.querySelectorAll('.indicadores li')].map((li) => li.textContent);
    expect(indicadores[0]).toContain('2');
    expect(indicadores[0]).toContain('+1 que ayer');
    expect(indicadores[1]).toContain('igual que ayer');
    expect(indicadores[2]).toContain('75 %');
    expect(indicadores[3]).toContain('1');

    expect(html.textContent).toContain('Llegadas (2)');
    expect(html.textContent).toContain('IMP-2612-AAAAAA');
    expect(html.textContent).toContain('Lucía Martínez Soler');
    expect(html.textContent).toContain('Habitación 214: Reparación del baño');
    const enlace = html.querySelector<HTMLAnchorElement>(
      'a[href="/recepcion/reservas/IMP-2612-BBBBBB"]',
    );
    expect(enlace).not.toBeNull();
  });

  it('cambia de día y compara con el día anterior', () => {
    const { fixture, html, recepcion } = crear();

    html.querySelectorAll<HTMLButtonElement>('.dia button')[1].click();
    fixture.detectChanges();

    expect(recepcion.panel).toHaveBeenCalledWith(sumarDias(HOY, 1));
    expect(html.textContent).toContain('No hay llegadas este día.');
    expect(html.textContent).toContain('−2 que el día anterior');

    html.querySelector<HTMLButtonElement>('.dia .enlace')!.click();
    fixture.detectChanges();
    expect(html.textContent).toContain('Llegadas (2)');
  });

  it('sigue mostrando el panel si falla el del día anterior', () => {
    const recepcion = {
      panel: vi.fn((fecha: string) =>
        fecha === HOY ? of(PANEL_HOY) : throwError(() => new Error()),
      ),
    };
    const { html } = crear(recepcion);

    expect(html.textContent).toContain('Llegadas (2)');
    expect(html.textContent).not.toContain('que ayer');
  });

  it('avisa del error y permite reintentar', () => {
    const recepcion = { panel: vi.fn((): Observable<PanelDia> => throwError(() => new Error())) };
    const { fixture, html } = crear(recepcion);

    expect(html.textContent).toContain('No se ha podido cargar el panel');
    recepcion.panel.mockImplementation(() => of(PANEL_HOY));
    html.querySelector<HTMLButtonElement>('app-estado-error button')!.click();
    fixture.detectChanges();
    expect(html.textContent).toContain('Llegadas (2)');
  });

  it('lleva la búsqueda rápida a la lista de reservas', () => {
    const { html } = crear();
    const router = TestBed.inject(Router);
    const navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);

    const campo = html.querySelector<HTMLInputElement>('#buscar-reserva')!;
    campo.value = ' Lucía ';
    campo.dispatchEvent(new Event('input'));
    html.querySelector<HTMLFormElement>('form.busqueda')!.dispatchEvent(new Event('submit'));

    expect(navegar).toHaveBeenCalledWith(['/recepcion/reservas'], {
      queryParams: { buscar: 'Lucía' },
    });
  });
});
