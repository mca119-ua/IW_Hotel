import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CLAVE_SESION } from '../../seguridad/auth.service';

@Component({
  imports: [RouterLink],
  selector: 'app-cookies',
  styleUrl: './legal.scss',
  templateUrl: './cookies.html',
})
export class Cookies {
  /** El nombre real con el que se guarda la sesión, para que la política no se desfase. */
  protected readonly clave = CLAVE_SESION;
}
