import { Component, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { TransaccionService } from '../../services/transaccion.service';
import { HttpErrorResponse } from '@angular/common/http';
import { MatDialog } from '@angular/material/dialog';
import { ConfirmarDialogComponent, ConfirmarDialogData } from '../../components/confirmar-dialog/confirmar-dialog.component';
import { EstadoTransaccion } from '../../models/Transacciones';
import { SolicitudService } from '../../services/solicitud.service';
import { ETIQUETA_ESTADO_SOLICITUD, ETIQUETA_TIPO_SOLICITUD, type Solicitud } from '../../models/Solicitudes';
import {
  ETIQUETA_ESTADO,
  ETIQUETA_METODO_PAGO,
  SIN_OBSERVACIONES,
  type Transaccion,
} from '../../models/Transacciones';

@Component({
  imports: [DatePipe, RouterLink, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  selector: 'app-tramites',
  styleUrl: './tramites.component.scss',
  templateUrl: './tramites.component.html',
})
export class TramitesComponent {
  private readonly transaccionService = inject(TransaccionService);
  private readonly solicitudService = inject(SolicitudService);
  private readonly dialog = inject(MatDialog);

  readonly mensaje = signal('');

  protected puedeDarDeBajaTramite(tramite: Transaccion): boolean {
    return tramite.estadoTransaccion === EstadoTransaccion.RESERVA || tramite.estadoTransaccion === EstadoTransaccion.SENIADO;
  }

  protected puedeDarDeBajaSolicitud(solicitud: Solicitud): boolean {
    return solicitud.estado !== 'CANCELADA';
  }

  protected darDeBajaTramite(tramite: Transaccion, evento: Event): void {
    evento.stopPropagation();
    this.confirmarBaja(`el trámite #${tramite.id}`, () => this.transaccionService.darDeBaja(tramite.id));
  }

  protected darDeBajaSolicitud(solicitud: Solicitud): void {
    this.confirmarBaja('esta solicitud', () => this.solicitudService.cancelar(solicitud.id));
  }

  // Pide confirmación (avisando que lo abonado no se devuelve) y recarga la lista
  private confirmarBaja(descripcion: string, ejecutarBaja: () => import('rxjs').Observable<unknown>): void {
    this.dialog
      .open<ConfirmarDialogComponent, ConfirmarDialogData, boolean>(ConfirmarDialogComponent, {
        width: '480px',
        maxWidth: '92vw',
        data: {
          titulo: 'Dar de baja',
          mensaje: `¿Seguro que querés dar de baja ${descripcion}? Si ya pagaste una reserva o seña, no se reintegra.`,
          accion: 'Dar de baja',
        },
      })
      .afterClosed()
      .subscribe((confirmado) => {
        if (!confirmado) return;
        ejecutarBaja().subscribe({
          next: () => {
            this.mensaje.set('Trámite dado de baja.');
            setTimeout(() => this.mensaje.set(''), 3500);
            this.cargar();
          },
          error: (respuesta: HttpErrorResponse) =>
            this.error.set(respuesta.error?.message ?? 'No se pudo dar de baja el trámite.'),
        });
      });
  }

  readonly solicitudes = signal<Solicitud[]>([]);

  nombreDelTipo(solicitud: Solicitud): string {
    return ETIQUETA_TIPO_SOLICITUD[solicitud.tipo];
  }

  nombreDelEstado(solicitud: Solicitud): string {
    return ETIQUETA_ESTADO_SOLICITUD[solicitud.estado];
  }

  readonly etiquetaEstado = ETIQUETA_ESTADO;
  readonly etiquetaMetodoPago = ETIQUETA_METODO_PAGO;
  readonly sinObservaciones = SIN_OBSERVACIONES;

  readonly tramites = signal<Transaccion[]>([]);
  readonly cargando = signal(true);
  readonly error = signal<string | null>(null);

  constructor() {
    this.cargar();
  }

  cargar(): void {
    this.cargando.set(true);
    this.error.set(null);
    this.solicitudService.misSolicitudes().subscribe({ next: (solicitudes) => this.solicitudes.set(solicitudes) });
    this.transaccionService.misTramites().subscribe({
      next: (tramites) => {
        this.tramites.set(tramites);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set('No se pudieron cargar tus trámites. Intentá de nuevo.');
        this.cargando.set(false);
      },
    });
  }

  nombreVendedor(tramite: Transaccion): string{
    return tramite.vendedor_nombre ?`${tramite.vendedor_nombre} ${tramite.vendedor_apellido}` : 'Sin asignar';
  }

  emailVendedor(tramite: Transaccion): string{
    return tramite.vendedor_email ?`${tramite.vendedor_email}` : 'Sin asignar';
  }
}
