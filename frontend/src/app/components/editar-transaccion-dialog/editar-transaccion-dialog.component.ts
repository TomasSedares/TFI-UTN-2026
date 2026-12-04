import { Component, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButton } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import {
  EditarTransaccion,
  ETIQUETA_METODO_PAGO,
  MetodoPago,
  Transaccion,
} from '../../models/Transacciones';

@Component({
  selector: 'app-editar-transaccion-dialog',
  imports: [FormsModule, MatDialogModule, MatFormFieldModule, MatInputModule, MatSelectModule, MatButton],
  templateUrl: './editar-transaccion-dialog.component.html',
})
export class EditarTransaccionDialogComponent {
  protected readonly transaccion = inject<Transaccion>(MAT_DIALOG_DATA);
  private readonly dialogRef = inject<MatDialogRef<EditarTransaccionDialogComponent, EditarTransaccion>>(MatDialogRef);

  protected readonly metodosPago = Object.values(MetodoPago);
  protected readonly etiquetaMetodoPago = ETIQUETA_METODO_PAGO;
  protected metodoPago: MetodoPago = this.transaccion.metodoPago ?? MetodoPago.EFECTIVO;
  protected observaciones = this.transaccion.observaciones ?? '';

  protected confirmar(): void {
    this.dialogRef.close({ observaciones: this.observaciones.trim(), metodoPago: this.metodoPago });
  }

  protected cerrar(): void {
    this.dialogRef.close();
  }
}
