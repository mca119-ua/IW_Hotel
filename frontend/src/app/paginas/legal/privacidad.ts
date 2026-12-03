import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';

/** Política de privacidad: la enlazan las casillas del registro (#15) y del contacto (#26) (RNF-08). */
@Component({
  imports: [RouterLink],
  selector: 'app-privacidad',
  styleUrl: './legal.scss',
  templateUrl: './privacidad.html',
})
export class Privacidad {}
