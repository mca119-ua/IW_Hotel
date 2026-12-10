import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { SesionGuardada } from '../auth.modelos';
import { API_LOGOUT, API_TOKEN, AuthService, CLAVE_SESION } from '../auth.service';
import { respuestaToken } from '../datos-prueba';
import { API_ACTIVIDAD } from '../inactividad.service';
import { AvisoInactividad } from './aviso-inactividad';

/**
 * La API da 180 s de inactividad máxima; la web cierra un minuto antes (120 s, por la precisión
 * del servidor) y avisa en el último minuto: el aviso sale a los 60 s sin actividad.
 */
const INACTIVIDAD_API = 180;

function guardarSesion(recordar = false, inactividad: number | null = INACTIVIDAD_API): void {
  const r = respuestaToken(recordar);
  const sesion: SesionGuardada = {
    token: r.accessToken,
    usuario: r.usuario,
    sesion: { ...r.sesion, inactividadMaximaSegundos: recordar ? null : inactividad },
  };
  sessionStorage.setItem(CLAVE_SESION, JSON.stringify(sesion));
}

describe('AvisoInactividad', () => {
  let fixture: ComponentFixture<AvisoInactividad>;
  let html: HTMLElement;
  let http: HttpTestingController;
  let navegar: ReturnType<typeof vi.spyOn>;

  async function crear(): Promise<void> {
    TestBed.configureTestingModule({
      imports: [AvisoInactividad],
      providers: [
        provideRouter([
          { path: 'iniciar-sesion', children: [] },
          { path: 'mi-cuenta/reservas', children: [] },
        ]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/mi-cuenta/reservas');
    navegar = vi.spyOn(router, 'navigate').mockResolvedValue(true);
    fixture = TestBed.createComponent(AvisoInactividad);
    html = fixture.nativeElement as HTMLElement;
    fixture.detectChanges();
  }

  /** Avanza el reloj y refresca la vista. */
  function pasan(segundos: number): void {
    vi.advanceTimersByTime(segundos * 1000);
    fixture.detectChanges();
  }

  function dialogo(): HTMLElement | null {
    return html.querySelector('[role="alertdialog"]');
  }

  function boton(texto: string): HTMLButtonElement {
    return [...html.querySelectorAll('button')].find((b) => b.textContent?.includes(texto))!;
  }

  function tecla(key: string, shiftKey = false): void {
    document.dispatchEvent(new KeyboardEvent('keydown', { key, shiftKey, bubbles: true }));
    fixture.detectChanges();
  }

  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
    sessionStorage.clear();
  });

  afterEach(() => {
    http.verify();
    fixture?.destroy();
    vi.useRealTimers();
  });

  it('avisa un minuto antes del cierre con la cuenta atrás', async () => {
    guardarSesion();
    await crear();

    pasan(59);
    expect(dialogo()).toBeNull();

    pasan(1);
    expect(dialogo()).not.toBeNull();
    expect(dialogo()!.getAttribute('aria-modal')).toBe('true');
    expect(dialogo()!.textContent).toContain('¿Sigues ahí?');
    expect(html.querySelector('.cuenta')!.textContent).toBe('60');

    pasan(15);
    expect(html.querySelector('.cuenta')!.textContent).toBe('45');
  });

  it('al llegar a cero cierra la sesión y lleva al login para volver a la página', async () => {
    guardarSesion();
    await crear();
    const auth = TestBed.inject(AuthService);

    pasan(120);

    http.expectOne(API_LOGOUT).flush(null);
    expect(auth.autenticado()).toBe(false);
    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion'], {
      queryParams: { motivo: 'inactividad', volver: '/mi-cuenta/reservas' },
    });
    fixture.detectChanges();
    expect(dialogo()).toBeNull();
  });

  it('«Seguir conectado» renueva la sesión en el servidor y vuelve a empezar', async () => {
    guardarSesion();
    await crear();

    pasan(90);
    boton('Seguir conectado').click();
    fixture.detectChanges();

    http.expectOne(API_ACTIVIDAD).flush({});
    expect(dialogo()).toBeNull();

    pasan(59);
    expect(dialogo()).toBeNull();
    pasan(1);
    expect(dialogo()).not.toBeNull();
  });

  it('«Cerrar sesión» cierra en el momento', async () => {
    guardarSesion();
    await crear();

    pasan(70);
    boton('Cerrar sesión').click();

    http.expectOne(API_LOGOUT).flush(null);
    expect(navegar).toHaveBeenCalledWith(['/iniciar-sesion'], {
      queryParams: { motivo: 'inactividad', volver: '/mi-cuenta/reservas' },
    });
  });

  it('es accesible: recibe el foco, lo atrapa y Escape equivale a seguir conectado', async () => {
    guardarSesion();
    await crear();

    pasan(60);
    const seguir = boton('Seguir conectado');
    const cerrar = boton('Cerrar sesión');
    expect(document.activeElement).toBe(seguir);

    tecla('Tab', true);
    expect(document.activeElement).toBe(cerrar);
    tecla('Tab');
    expect(document.activeElement).toBe(seguir);

    tecla('Escape');
    http.expectOne(API_ACTIVIDAD).flush({});
    expect(dialogo()).toBeNull();
  });

  it('la actividad avisa al servidor (como mucho una vez por minuto) y aplaza el aviso', async () => {
    // 300 s en la API: cierre a los 240 s y aviso a los 180 s sin actividad.
    guardarSesion(false, 300);
    await crear();

    pasan(30);
    tecla('a');
    http.expectNone(API_ACTIVIDAD);

    pasan(30);
    document.dispatchEvent(new MouseEvent('mousedown', { bubbles: true }));
    http.expectOne(API_ACTIVIDAD).flush({});

    pasan(179);
    expect(dialogo()).toBeNull();
    pasan(1);
    expect(dialogo()).not.toBeNull();
  });

  it('con el aviso abierto, mover el ratón no lo cierra: hay que responder', async () => {
    guardarSesion();
    await crear();

    pasan(65);
    document.dispatchEvent(new MouseEvent('mousemove', { bubbles: true }));
    fixture.detectChanges();

    http.expectNone(API_ACTIVIDAD);
    expect(dialogo()).not.toBeNull();
  });

  it('con «Recordarme 30 días» no se cierra por inactividad', async () => {
    guardarSesion(true);
    await crear();

    pasan(600);

    expect(dialogo()).toBeNull();
    http.expectNone(API_LOGOUT);
  });

  it('sin sesión no hace nada, y empieza a contar al iniciarla', async () => {
    await crear();

    pasan(600);
    expect(dialogo()).toBeNull();

    TestBed.inject(AuthService).iniciarSesion('lucia.martinez@example.com', 'x', false).subscribe();
    const r = respuestaToken(false);
    http
      .expectOne(API_TOKEN)
      .flush({ ...r, sesion: { ...r.sesion, inactividadMaximaSegundos: INACTIVIDAD_API } });
    fixture.detectChanges();

    pasan(60);
    expect(dialogo()).not.toBeNull();
  });
});
