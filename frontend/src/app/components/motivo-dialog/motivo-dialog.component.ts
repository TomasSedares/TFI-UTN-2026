import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface MotivoDialogData {
  titulo: string;
  descripcion: string;
  advertencia?: string;
  etiquetaConfirmar: string;
  // Si es true también se piden los días (extender una reserva)
  pedirDias: boolean;
}

export interface MotivoDialogResultado {
  motivo: string;
  dias?: number;
}

const DIAS_MINIMOS = 1;
const DIAS_MAXIMOS = 14;
const LARGO_MAXIMO_MOTIVO = 300;

const MSG = {
  motivoObligatorio: 'Escribí el motivo.',
  diasInvalidos: `Los días tienen que estar entre ${DIAS_MINIMOS} y ${DIAS_MAXIMOS}.`,
};

@Component({
  selector: 'app-motivo-dialog',
  imports: [FormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatButton],
  template: `
    <h2 mat-dialog-title>{{ data.titulo }}</h2>
    <form class="dialog-form" (ngSubmit)="confirmar()">
      <mat-dialog-content>
        <p class="dialog-description">{{ data.descripcion }}</p>
        @if (data.advertencia) { <p class="dialog-description"><strong>{{ data.advertencia }}</strong></p> }

        @if (data.pedirDias) {
          <mat-form-field appearance="outline">
            <mat-label>Días de extensión (1 a 14)</mat-label>
            <input matInput type="number" [min]="diasMinimos" [max]="diasMaximos" name="dias" [(ngModel)]="dias" required>
          </mat-form-field>
        }

        <mat-form-field appearance="outline">
          <mat-label>Motivo</mat-label>
          <textarea matInput name="motivo" rows="3" [maxlength]="largoMaximoMotivo" [(ngModel)]="motivo" required></textarea>
        </mat-form-field>

        @if (error()) { <p class="form-error">{{ error() }}</p> }
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button type="button" matButton="outlined" class="button-outline" (click)="cerrar()">Volver</button>
        <button matButton="filled" class="button-dark" type="submit">{{ data.etiquetaConfirmar }}</button>
      </mat-dialog-actions>
    </form>
  `,
})
export class MotivoDialogComponent {
  protected readonly data = inject<MotivoDialogData>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<MotivoDialogComponent, MotivoDialogResultado>>(MatDialogRef);

  protected readonly diasMinimos = DIAS_MINIMOS;
  protected readonly diasMaximos = DIAS_MAXIMOS;
  protected readonly largoMaximoMotivo = LARGO_MAXIMO_MOTIVO;

  protected motivo = '';
  protected dias: number | null = 7;
  protected readonly error = signal('');

  protected confirmar(): void {
    const motivoSinEspacios = this.motivo.trim();
    if (!motivoSinEspacios) {
      this.error.set(MSG.motivoObligatorio);
      return;
    }

    if (!this.data.pedirDias) {
      this.dialogRef.close({ motivo: motivoSinEspacios });
      return;
    }

    const diasIngresados = Number(this.dias);
    if (!Number.isInteger(diasIngresados) || diasIngresados < DIAS_MINIMOS || diasIngresados > DIAS_MAXIMOS) {
      this.error.set(MSG.diasInvalidos);
      return;
    }
    this.dialogRef.close({ motivo: motivoSinEspacios, dias: diasIngresados });
  }

  protected cerrar(): void {
    this.dialogRef.close();
  }
}
