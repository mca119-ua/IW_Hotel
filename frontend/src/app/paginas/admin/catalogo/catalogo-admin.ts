import { NgComponentOutlet } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { map } from 'rxjs';
import { SECCIONES_CATALOGO } from './secciones';

/**
 * Mantenimiento del catálogo del webmaster (CU-11; RF-08, RF-11, RF-27, RF-28): pestañas
 * (`?seccion=`) con habitaciones, tipos, salas, temporadas y tarifas. Las secciones salen de
 * SECCIONES_CATALOGO.
 */
@Component({
  selector: 'app-catalogo-admin',
  imports: [NgComponentOutlet, RouterLink],
  templateUrl: './catalogo-admin.html',
  styleUrl: './catalogo-admin.scss',
})
export class CatalogoAdmin {
  protected readonly secciones = SECCIONES_CATALOGO;
  private readonly clave = toSignal(
    inject(ActivatedRoute).queryParamMap.pipe(map((p) => p.get('seccion'))),
    { initialValue: null },
  );
  protected readonly actual = computed(
    () => this.secciones.find((s) => s.clave === this.clave()) ?? this.secciones[0],
  );
}
