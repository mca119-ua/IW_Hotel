import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { of } from 'rxjs';
import { PERFIL_DE_PRUEBA, SESIONES_DE_PRUEBA } from '../../../reservas/datos-prueba';
import { CuentaService } from '../../../cuenta/cuenta.service';
import { MiPerfil } from './mi-perfil';

function servicioDePrueba() {
  return {
    perfil: vi.fn(() => of(PERFIL_DE_PRUEBA)),
    sesiones: vi.fn(() => of(SESIONES_DE_PRUEBA)),
    actualizarPerfil: vi.fn(() => of(PERFIL_DE_PRUEBA)),
    pedirCambioContrasena: vi.fn(() => of(undefined)),
    cerrarSesion: vi.fn(() => of(undefined)),
    cerrarOtrasSesiones: vi.fn(() => of(undefined)),
  };
}

function boton(html: HTMLElement, texto: string): HTMLButtonElement {
  return [...html.querySelectorAll<HTMLButtonElement>('button')].find((b) =>
    b.textContent?.includes(texto),
  )!;
}

describe('MiPerfil', () => {
  async function crear(servicio = servicioDePrueba()) {
    await TestBed.configureTestingModule({
      imports: [MiPerfil],
      providers: [provideRouter([]), { provide: CuentaService, useValue: servicio }],
    }).compileComponents();
    const fixture = TestBed.createComponent(MiPerfil);
    fixture.detectChanges();
    return { fixture, html: fixture.nativeElement as HTMLElement, servicio };
  }

  it('carga los datos del perfil y las sesiones abiertas', async () => {
    const { html } = await crear();

    expect(html.querySelector<HTMLInputElement>('#nombre')?.value).toBe('Lucía');
    expect(html.querySelector<HTMLInputElement>('#email')?.value).toBe(
      'lucia.martinez@example.com',
    );
    expect(html.textContent).toContain('Chrome · Windows');
    expect(html.textContent).toContain('Safari · iPhone');
    expect(html.textContent).toContain('Sesión actual');
  });

  it('guarda los cambios del perfil', async () => {
    const { fixture, html, servicio } = await crear();
    const ciudad = html.querySelector<HTMLInputElement>('#ciudad')!;
    ciudad.value = 'Alicante';
    ciudad.dispatchEvent(new Event('input'));
    fixture.detectChanges();

    html.querySelector<HTMLButtonElement>('form button[type="submit"]')!.click();
    fixture.detectChanges();

    expect(servicio.actualizarPerfil).toHaveBeenCalledWith(
      expect.objectContaining({
        nombre: 'Lucía',
        apellidos: 'Martínez Soler',
        ciudad: 'Alicante',
        aceptaBoletin: false,
      }),
    );
    expect(html.textContent).toContain('Tus datos se han guardado');
  });

  it('activa las ofertas desde la casilla', async () => {
    const servicio = servicioDePrueba();
    servicio.actualizarPerfil.mockReturnValue(of({ ...PERFIL_DE_PRUEBA, aceptaBoletin: true }));
    const { fixture, html } = await crear(servicio);

    html.querySelector<HTMLInputElement>('input[type="checkbox"]')!.click();
    fixture.detectChanges();

    expect(servicio.actualizarPerfil).toHaveBeenCalledWith({ aceptaBoletin: true });
    expect(html.textContent).toContain('Recibirás ofertas y novedades');
  });

  it('pide el enlace para cambiar la contraseña', async () => {
    const { fixture, html, servicio } = await crear();

    boton(html, 'Cambiar contraseña por enlace').click();
    fixture.detectChanges();

    expect(servicio.pedirCambioContrasena).toHaveBeenCalled();
    expect(html.textContent).toContain('Te hemos enviado un correo');
  });

  it('cierra una sesión abierta que no es la actual', async () => {
    const { fixture, html, servicio } = await crear();

    boton(html, 'Cerrar sesión').click();
    fixture.detectChanges();

    expect(servicio.cerrarSesion).toHaveBeenCalledWith(12);
    expect(html.textContent).not.toContain('Safari · iPhone');
  });
});
