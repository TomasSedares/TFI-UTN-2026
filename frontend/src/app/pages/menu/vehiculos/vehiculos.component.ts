import { Component, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatTableModule } from '@angular/material/table';
import { Observable, concat, forkJoin, of, switchMap, toArray } from 'rxjs';
import {
  ConfirmarDialogComponent,
  ConfirmarDialogData,
} from '../../../components/confirmar-dialog/confirmar-dialog.component';
import {
  VehiculoDialogComponent,
  VehiculoDialogData,
  VehiculoDialogResultado,
} from '../../../components/vehiculo-dialog/vehiculo-dialog.component';
import { Imagen } from '../../../models/Imagen';
import { ImagenService } from '../../../services/imagen.service';
import { Marca, Modelo } from '../../../models/Opciones';
import { ETIQUETA_ESTADO_VEHICULO, EstadoVehiculo, Pagina, VehiculoGestion } from '../../../models/Vehiculo';
import { AuthService } from '../../../services/auth.service';
import { MarcaService } from '../../../services/marca.service';
import { ModeloService } from '../../../services/modelo.service';
import { VehiculoService } from '../../../services/vehiculo-service.service';
import { TransaccionService } from '../../../services/transaccion.service';
import { EstadoTransaccion, ETIQUETA_ESTADO, Transaccion } from '../../../models/Transacciones';
import {
  MotivoDialogComponent,
  MotivoDialogData,
  MotivoDialogResultado,
} from '../../../components/motivo-dialog/motivo-dialog.component';

const DURACION_MENSAJE_MS = 3500;

const CANTIDAD_MAXIMA_EN_TRANSACCION = 100;

type Seccion = 'stock' | 'transaccion';

const TAMANIO_DIALOGO = { width: '480px', maxWidth: '92vw' };

const TAMANIO_DIALOGO_VEHICULO = { width: '720px', maxWidth: '92vw' };

const MSG = {
  errorCarga: 'No se pudieron cargar los vehículos.',
  errorCargaEnTransaccion: 'No se pudieron cargar los vehículos en transacción.',
  errorCargaImagenes: 'No se pudieron cargar las imágenes del vehículo.',
  errorCargaOpciones: 'No se pudieron cargar las marcas y modelos.',
  errorOperacion: 'No se pudo completar la operación. Revisá los datos e intentá nuevamente.',
  errorEliminar: 'No se pudo eliminar el vehículo. Intentá nuevamente más tarde.',
  creado: 'Vehículo cargado.',
  repuesto: 'Vehículo puesto nuevamente en venta.',
  actualizado: 'Vehículo actualizado.',
  eliminado: 'Vehículo eliminado.',
};

@Component({
  imports: [MatTableModule, MatPaginatorModule, MatButton],
  selector: 'app-vehiculos',
  styleUrl: './vehiculos.component.scss',
  templateUrl: './vehiculos.component.html',
})
export class VehiculosComponent {
  private readonly vehiculoService = inject(VehiculoService);
  private readonly marcaService = inject(MarcaService);
  private readonly modeloService = inject(ModeloService);
  private readonly imagenService = inject(ImagenService);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);
  private readonly transaccionService = inject(TransaccionService);

  protected readonly isAdmin = this.auth.isAdmin;
  protected readonly EstadoVehiculo = EstadoVehiculo;
  protected readonly columnas = ['vehiculo', 'anio', 'precioVenta', 'stock', 'estado', 'acciones'];

  protected readonly columnasEnTransaccion = ['vehiculo', 'anio', 'cliente', 'estado', 'abonado', 'vence', 'acciones'];

  // Sección 1: vehículos que hay (stock). Sección 2: vehículos con una reserva o seña en curso
  readonly seccion = signal<Seccion>('stock');
  readonly enTransaccion = signal<Transaccion[]>([]);

  readonly vehiculos = signal<Pagina<VehiculoGestion> | null>(null);
  readonly marcas = signal<Marca[]>([]);
  readonly modelos = signal<Modelo[]>([]);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly mensaje = signal('');

  readonly pageSize = 10;
  pageIndex = 0;

  constructor() {
    this.cargar();
    this.cargarEnTransaccion();
    this.marcaService.listar().subscribe({
      next: marcas => this.marcas.set(marcas),
      error: () => this.error.set(MSG.errorCargaOpciones),
    });
    this.modeloService.listar().subscribe({
      next: modelos => this.modelos.set(modelos),
      error: () => this.error.set(MSG.errorCargaOpciones),
    });
  }

  cargar(): void {
    this.cargando.set(true);
    this.vehiculoService.listarGestion(this.pageIndex, this.pageSize).subscribe({
      next: pagina => {
        this.vehiculos.set(pagina);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(MSG.errorCarga);
        this.cargando.set(false);
      },
    });
  }

  cargarEnTransaccion(): void {
    forkJoin([EstadoTransaccion.RESERVA, EstadoTransaccion.SENIADO].map(estadoTransaccion =>
      this.transaccionService.listar(0, CANTIDAD_MAXIMA_EN_TRANSACCION, { estadoTransaccion }),
    )).subscribe({
      next: ([reservas, senias]) => this.enTransaccion.set([...reservas.content, ...senias.content]),
      error: () => this.error.set(MSG.errorCargaEnTransaccion),
    });
  }

  cambiarSeccion(seccion: Seccion): void {
    this.seccion.set(seccion);
    this.cargar();
    this.cargarEnTransaccion();
  }

  // Cancela la reserva o seña con un motivo y libera la unidad (la seña no se reintegra); queda en el historial
  abrirReponer(transaccion: Transaccion): void {
    this.error.set('');
    const esSenia = transaccion.estadoTransaccion === EstadoTransaccion.SENIADO;
    this.dialog
      .open<MotivoDialogComponent, MotivoDialogData, MotivoDialogResultado>(MotivoDialogComponent, {
        ...TAMANIO_DIALOGO,
        data: {
          titulo: 'Volver a poner en venta',
          descripcion: `${transaccion.marca} ${transaccion.modelo} ${transaccion.vehiculo_anio} · ${transaccion.cliente_email}. `
            + `Se cancela la ${esSenia ? 'seña' : 'reserva'} y la unidad vuelve a estar disponible.`,
          advertencia: esSenia && transaccion.total_pagado > 0
            ? `La seña abonada ($ ${this.formatearPrecio(transaccion.total_pagado)}) no se reintegra.`
            : undefined,
          etiquetaConfirmar: 'Volver a poner en venta',
          pedirDias: false,
        },
      })
      .afterClosed()
      .subscribe(resultado => {
        if (!resultado) return;
        this.transaccionService.reponerEnVenta(transaccion.id, { motivo: resultado.motivo }).subscribe({
          next: () => {
            this.mostrarMensaje(MSG.repuesto);
            this.cargar();
            this.cargarEnTransaccion();
          },
          error: (respuesta: HttpErrorResponse) => this.error.set(respuesta.error?.message ?? MSG.errorOperacion),
        });
      });
  }

  protected etiquetaOperacion(transaccion: Transaccion): string {
    return ETIQUETA_ESTADO[transaccion.estadoTransaccion];
  }

  protected vencimiento(transaccion: Transaccion): string {
    if (transaccion.estadoTransaccion === EstadoTransaccion.SENIADO) return 'Sin vencimiento';
    return transaccion.fecha_vencimiento ? new Date(transaccion.fecha_vencimiento).toLocaleDateString('es-AR') : '—';
  }

  cambiarPagina(evento: PageEvent): void {
    this.pageIndex = evento.pageIndex;
    this.cargar();
  }

  abrirCrear(): void {
    this.abrirFormulario(null, []);
  }

  abrirEditar(vehiculo: VehiculoGestion): void {
    this.error.set('');
    this.imagenService.listarPorVehiculo(vehiculo.id).subscribe({
      next: imagenes => this.abrirFormulario(vehiculo, imagenes),
      error: () => this.error.set(MSG.errorCargaImagenes),
    });
  }

  private abrirFormulario(vehiculo: VehiculoGestion | null, imagenesExistentes: Imagen[]): void {
    this.error.set('');
    this.dialog
      .open<VehiculoDialogComponent, VehiculoDialogData, VehiculoDialogResultado>(VehiculoDialogComponent, {
        ...TAMANIO_DIALOGO_VEHICULO,
        data: { vehiculo, marcas: this.marcas(), modelos: this.modelos(), imagenesExistentes },
      })
      .afterClosed()
      .subscribe(resultado => {
        if (!resultado) return;

        const guardado$ = !vehiculo
          ? this.vehiculoService.crear(resultado.vehiculo)
          : this.vehiculoService.actualizar(vehiculo.id, resultado.vehiculo);

        // Primero se guarda el vehículo y después sus imágenes (necesitan el id del vehículo)
        const solicitud$ = guardado$.pipe(
          switchMap(vehiculoGuardado => this.guardarImagenes(vehiculoGuardado.id, resultado)),
        );
        this.ejecutar(solicitud$, vehiculo ? MSG.actualizado : MSG.creado);
      });
  }

  // Elimina las quitadas, crea las nuevas (la principal al final) y actualiza la principal existente si cambió
  private guardarImagenes(vehiculoId: number, resultado: VehiculoDialogResultado): Observable<unknown> {
    const nuevasSecundarias = resultado.imagenesNuevas.filter(imagen => !imagen.esPrincipal);
    const nuevasPrincipales = resultado.imagenesNuevas.filter(imagen => imagen.esPrincipal);

    const operaciones: Observable<unknown>[] = [
      ...resultado.idsImagenesAEliminar.map(imagenId => this.imagenService.eliminar(imagenId)),
      ...[...nuevasSecundarias, ...nuevasPrincipales].map(imagen =>
        this.imagenService.crear({ url: imagen.url, esPrincipal: imagen.esPrincipal, vehiculoId }),
      ),
    ];

    const principalExistente = resultado.imagenPrincipalExistente;
    if (principalExistente?.id) {
      operaciones.push(
        this.imagenService.actualizar(principalExistente.id, { url: principalExistente.url, esPrincipal: true, vehiculoId }),
      );
    }

    return operaciones.length ? concat(...operaciones).pipe(toArray()) : of([]);
  }

  abrirBorrar(vehiculo: VehiculoGestion): void {
    this.error.set('');
    this.dialog
      .open<ConfirmarDialogComponent, ConfirmarDialogData, boolean>(ConfirmarDialogComponent, {
        ...TAMANIO_DIALOGO,
        data: {
          titulo: 'Eliminar vehículo',
          mensaje: `¿Seguro que querés eliminar el vehículo ${vehiculo.marcaNombre} ${vehiculo.modeloNombre} ${vehiculo.anio}? Esta acción no se puede deshacer.`,
          accion: 'Eliminar',
        },
      })
      .afterClosed()
      .subscribe(confirmado => {
        if (!confirmado) return;
        this.ejecutar(this.vehiculoService.eliminar(vehiculo.id), MSG.eliminado, MSG.errorEliminar);
      });
  }

  // Con reservas o señas vigentes hay una operación en curso y no se edita; sin stock se puede reponer
  protected puedeEditar(vehiculo: VehiculoGestion): boolean {
    return vehiculo.unidadesApartadas === 0;
  }

  protected etiquetaEstado(vehiculo: VehiculoGestion): string {
    return ETIQUETA_ESTADO_VEHICULO[vehiculo.estado];
  }

  protected formatearPrecio(precio: number): string {
    return new Intl.NumberFormat('es-AR', { maximumFractionDigits: 0 }).format(precio);
  }

  private ejecutar(solicitud: Observable<unknown>, exito: string, fallo = MSG.errorOperacion): void {
    solicitud.subscribe({
      next: () => {
        this.mostrarMensaje(exito);
        this.cargar();
      },
      error: (respuesta: HttpErrorResponse) => this.error.set(respuesta.error?.message ?? fallo),
    });
  }

  private mostrarMensaje(texto: string): void {
    this.mensaje.set(texto);
    setTimeout(() => this.mensaje.set(''), DURACION_MENSAJE_MS);
  }
}
