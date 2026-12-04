import { CommonModule } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatTableModule } from '@angular/material/table';
import { ScrollSuperiorDirective } from '../../../directives/scroll-superior.directive';
import {
  EstadoSolicitud,
  ETIQUETA_ESTADO_SOLICITUD,
  ETIQUETA_TIPO_PAGO_SOLICITUD,
  ETIQUETA_TIPO_SOLICITUD,
  Solicitud,
} from '../../../models/Solicitudes';
import { ETIQUETA_METODO_PAGO } from '../../../models/Transacciones';
import { AuthService } from '../../../services/auth.service';
import { SolicitudService } from '../../../services/solicitud.service';

type FiltroEstado = EstadoSolicitud | 'TODAS';

const DURACION_MENSAJE_MS = 3500;

const MSG = {
  errorCarga: 'No se pudieron cargar las solicitudes.',
  errorAceptar: 'No se pudo aceptar la solicitud.',
  aceptada: 'Solicitud aceptada. Le avisamos al cliente por mail.',
};

@Component({
  selector: 'app-solicitudes',
  imports: [CommonModule, MatTableModule, MatButton, ScrollSuperiorDirective],
  templateUrl: './solicitudes.component.html',
  styleUrl: '../transacciones/transacciones.component.scss',
})
export class SolicitudesComponent {
  private readonly solicitudService = inject(SolicitudService);
  private readonly auth = inject(AuthService);

  protected readonly esVendedor = this.auth.isVendedor;
  protected readonly filtros: { valor: FiltroEstado; etiqueta: string }[] = [
    { valor: 'PENDIENTE', etiqueta: 'Pendientes' },
    { valor: 'ACEPTADA', etiqueta: 'Aceptadas' },
    { valor: 'CANCELADA', etiqueta: 'Canceladas' },
    { valor: 'TODAS', etiqueta: 'Todas' },
  ];
  protected readonly columnas = ['tipo', 'solicitante', 'contacto', 'fecha', 'detalle', 'estado', 'acciones'];

  protected readonly todas = signal<Solicitud[]>([]);
  protected readonly filtroActivo = signal<FiltroEstado>('PENDIENTE');
  protected readonly cargando = signal(true);
  protected readonly mensaje = signal('');
  protected readonly error = signal('');

  protected readonly visibles = computed(() => {
    const filtro = this.filtroActivo();
    return filtro === 'TODAS' ? this.todas() : this.todas().filter((solicitud) => solicitud.estado === filtro);
  });

  constructor() {
    this.cargar();
  }

  protected nombreDelTipo(solicitud: Solicitud): string {
    return ETIQUETA_TIPO_SOLICITUD[solicitud.tipo];
  }

  protected nombreDelEstado(solicitud: Solicitud): string {
    return ETIQUETA_ESTADO_SOLICITUD[solicitud.estado];
  }

  protected nombreDelMetodo(solicitud: Solicitud): string {
    return solicitud.metodoPago ? ETIQUETA_METODO_PAGO[solicitud.metodoPago] : '';
  }

  protected nombreDelPago(solicitud: Solicitud): string {
    return solicitud.tipoPago ? ETIQUETA_TIPO_PAGO_SOLICITUD[solicitud.tipoPago] : '';
  }

  protected filtrar(filtro: FiltroEstado): void {
    this.filtroActivo.set(filtro);
  }

  protected aceptar(solicitud: Solicitud): void {
    this.error.set('');
    this.solicitudService.aceptar(solicitud.id).subscribe({
      next: () => {
        this.mostrarMensaje(MSG.aceptada);
        this.cargar();
      },
      error: (respuesta: HttpErrorResponse) => this.error.set(respuesta.error?.message ?? MSG.errorAceptar),
    });
  }

  private cargar(): void {
    this.cargando.set(true);
    this.solicitudService.listar().subscribe({
      next: (solicitudes) => {
        this.todas.set(solicitudes);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(MSG.errorCarga);
        this.cargando.set(false);
      },
    });
  }

  private mostrarMensaje(texto: string): void {
    this.mensaje.set(texto);
    setTimeout(() => this.mensaje.set(''), DURACION_MENSAJE_MS);
  }
}
