import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { VehiculoService } from '../../services/vehiculo-service.service';
import { ETIQUETA_ESTADO_VEHICULO, EstadoVehiculo, Vehiculo } from '../../models/Vehiculo';
import { RouterLink } from '@angular/router';
import { MatIcon } from '@angular/material/icon';
import { CurrencyPipe } from '@angular/common';
import { MatButtonModule } from '@angular/material/button';
import { AuthService } from '../../services/auth.service';
import { MatDialog } from '@angular/material/dialog';
import { SolicitarDialogComponent, SolicitarDialogData } from '../../components/solicitar-dialog/solicitar-dialog.component';
import type { Solicitud } from '../../models/Solicitudes';

@Component({
  imports: [RouterLink, MatIcon, CurrencyPipe, MatButtonModule],
  selector: 'app-vehiculo-detalle',
  styleUrl: './vehiculo-detalle.component.scss',
  templateUrl: './vehiculo-detalle.component.html',
})
export class VehiculoDetalleComponent {
  private readonly vehiculoSrv = inject(VehiculoService);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);

  protected readonly EstadoVehiculo = EstadoVehiculo;
  protected readonly etiquetaEstado = ETIQUETA_ESTADO_VEHICULO;

  id = input.required<string>();
  logged = this.auth.isLoggedIn;
  vehiculo = signal<Vehiculo | null>(null);
  indice = signal(0);

  solicitudEnviada = signal(false);

  // Formulario con los datos del cliente, la fecha de visita y el pago simulado de la reserva o seña
  solicitarVehiculo() {
    const vehiculoElegido = this.vehiculo();
    if (!vehiculoElegido) return;

    this.dialog
      .open<SolicitarDialogComponent, SolicitarDialogData, Solicitud>(SolicitarDialogComponent, {
        width: '520px',
        maxWidth: '92vw',
        data: { vehiculo: vehiculoElegido },
      })
      .afterClosed()
      .subscribe((solicitud) => {
        if (solicitud) this.solicitudEnviada.set(true);
      });
  }

  imagenes = computed(() => {
    const v = this.vehiculo();
    if (!v) return [];
    // principal primero, sin duplicados
    return [...new Set([v.imagenPrincipalUrl, ...(v.imagenes ?? [])])].filter(Boolean);
  });

  imagenActual = computed(() => this.imagenes()[this.indice()]);

  siguiente() {
    const n = this.imagenes().length;
    if (n) this.indice.update(i => (i + 1) % n);
  }

  anterior() {
    const n = this.imagenes().length;
    if (n) this.indice.update(i => (i - 1 + n) % n);
  }

  constructor() {
    effect(() => {
      const idActual = this.id();

      if (idActual) {
        this.vehiculoSrv.obtenerPorId(idActual).subscribe({
          next: res => {
            console.log('Vehículo recuperado:', res);
            this.vehiculo.set(res);
          },
          error: err => console.error('Error al traer vehículo', err)
        });
      }
    });
  }
}
