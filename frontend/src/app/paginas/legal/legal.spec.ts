import { provideHttpClient } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { Title } from '@angular/platform-browser';
import { provideRouter, withComponentInputBinding } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { routes } from '../../app.routes';
import { CLAVE_SESION } from '../../seguridad/auth.service';

describe('Páginas legales', () => {
  async function abrir(url: string): Promise<HTMLElement> {
    TestBed.configureTestingModule({
      providers: [provideRouter(routes, withComponentInputBinding()), provideHttpClient()],
    });
    const harness = await RouterTestingHarness.create(url);
    return harness.routeNativeElement as HTMLElement;
  }

  it.each([
    ['/aviso-legal', 'Aviso legal'],
    ['/privacidad', 'Política de privacidad'],
    ['/cookies', 'Política de cookies'],
  ])('%s se ve sin sesión, con su título y la nota de proyecto académico', async (url, titulo) => {
    const html = await abrir(url);

    expect(html.querySelector('h1')?.textContent).toBe(titulo);
    expect(TestBed.inject(Title).getTitle()).toBe(`${titulo} · Hotel Imperial`);
    expect(html.querySelector('.actualizado')?.textContent).toContain('Última actualización');
    expect(html.querySelector('.nota')).toBeTruthy();
  });

  it('la política de privacidad tiene un índice que lleva a cada apartado', async () => {
    const html = await abrir('/privacidad');
    const enlaces = [...html.querySelectorAll<HTMLAnchorElement>('.indice a')];

    expect(enlaces.length).toBe(7);
    for (const a of enlaces) {
      const ancla = a.getAttribute('href')!.split('#')[1];
      expect(html.querySelector(`#${ancla}`), ancla).toBeTruthy();
    }
    expect(html.textContent).toContain('nunca se envían por correo');
  });

  it('la política de cookies muestra el nombre real con el que se guarda la sesión', async () => {
    const html = await abrir('/cookies');
    expect(html.querySelector('code')?.textContent).toBe(CLAVE_SESION);
    expect(html.textContent).toContain('no usa cookies de analítica ni de publicidad');
  });
});
