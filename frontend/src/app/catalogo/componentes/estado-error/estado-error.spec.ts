import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { EstadoError } from './estado-error';

@Component({
  imports: [EstadoError],
  template: `<app-estado-error
    mensaje="No se ha podido cargar"
    (reintentar)="reintentos = reintentos + 1"
  />`,
})
class Anfitrion {
  reintentos = 0;
}

describe('EstadoError', () => {
  it('muestra el mensaje y emite al pulsar Reintentar', async () => {
    await TestBed.configureTestingModule({ imports: [Anfitrion] }).compileComponents();
    const fixture = TestBed.createComponent(Anfitrion);
    fixture.detectChanges();

    const el = fixture.nativeElement as HTMLElement;
    expect(el.textContent).toContain('No se ha podido cargar');

    el.querySelector<HTMLButtonElement>('button')!.click();
    expect(fixture.componentInstance.reintentos).toBe(1);
  });

  it('oculta el botón cuando no es reintentable', async () => {
    await TestBed.configureTestingModule({ imports: [EstadoError] }).compileComponents();
    const fixture = TestBed.createComponent(EstadoError);
    fixture.componentRef.setInput('reintentable', false);
    fixture.detectChanges();

    expect((fixture.nativeElement as HTMLElement).querySelector('button')).toBeNull();
  });
});
