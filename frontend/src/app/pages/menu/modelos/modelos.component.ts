import { Component, computed, inject, signal } from '@angular/core';
import { MatButton } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatTableModule } from '@angular/material/table';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { HttpErrorResponse } from '@angular/common/http';
import { Observable } from 'rxjs';
import {
  ConfirmarDialogComponent,
  ConfirmarDialogData,
} from '../../../components/confirmar-dialog/confirmar-dialog.component';
import { ModeloDialogComponent, ModeloDialogData } from '../../../components/modelo-dialog/modelo-dialog.component';
import { ETIQUETA_TIPO_MODELO, Marca, Modelo, ModeloRequest, TipoModelo } from '../../../models/Opciones';
import { AuthService } from '../../../services/auth.service';
import { MarcaService } from '../../../services/marca.service';
import { ModeloService } from '../../../services/modelo.service';

// Todos los registros de una misma marca + nombre se muestran en una sola fila
export interface GrupoModelo {
  clave: string;
  nombre: string;
  marca: string;
  modelos: Modelo[];
}

const DURACION_MENSAJE_MS = 3500;

const TAMANIO_DIALOGO = { width: '480px', maxWidth: '92vw' };

const MSG = {
  errorCarga: 'No se pudieron cargar los modelos.',
  errorCargaMarcas: 'No se pudieron cargar las marcas.',
  errorOperacion: 'No se pudo completar la operación. Revisá los datos e intentá nuevamente.',
  errorEliminar: 'No se pudo eliminar el modelo. Verificá que no tenga vehículos asociados.',
  creado: 'Modelo creado.',
  actualizado: 'Modelo actualizado.',
  eliminado: 'Modelo eliminado.',
};

@Component({
  imports: [MatTableModule, MatButton, MatFormFieldModule, MatSelectModule],
  selector: 'app-modelos',
  styleUrl: './modelos.component.scss',
  templateUrl: './modelos.component.html',
})
export class ModelosComponent {
  private readonly modeloService = inject(ModeloService);
  private readonly marcaService = inject(MarcaService);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);

  protected readonly isAdmin = this.auth.isAdmin;
  protected readonly columnas = ['nombre', 'marca', 'anio', 'tipo', 'activo', 'acciones'];
  protected readonly etiquetaTipoModelo = ETIQUETA_TIPO_MODELO;

  readonly modelos = signal<Modelo[]>([]);
  readonly marcas = signal<Marca[]>([]);
  readonly cargando = signal(false);
  readonly error = signal('');
  readonly mensaje = signal('');

  // Selección de año y de tipo que el usuario eligió en cada fila (por clave de grupo)
  private readonly anioElegidoPorGrupo = signal<Record<string, number>>({});
  private readonly tipoElegidoPorGrupo = signal<Record<string, TipoModelo>>({});

  protected readonly grupos = computed<GrupoModelo[]>(() => {
    const gruposPorClave = new Map<string, GrupoModelo>();
    for (const modelo of this.modelos()) {
      const clave = `${modelo.marcaId}|${modelo.nombre.trim().toLowerCase()}`;
      const grupoExistente = gruposPorClave.get(clave);
      if (grupoExistente) {
        grupoExistente.modelos.push(modelo);
      } else {
        gruposPorClave.set(clave, { clave, nombre: modelo.nombre, marca: modelo.marca, modelos: [modelo] });
      }
    }
    return [...gruposPorClave.values()];
  });

  constructor() {
    this.cargar();
    this.marcaService.listar().subscribe({
      next: marcas => this.marcas.set(marcas),
      error: () => this.error.set(MSG.errorCargaMarcas),
    });
  }

  cargar(): void {
    this.cargando.set(true);
    this.modeloService.listar().subscribe({
      next: modelos => {
        this.modelos.set(modelos);
        this.cargando.set(false);
      },
      error: () => {
        this.error.set(MSG.errorCarga);
        this.cargando.set(false);
      },
    });
  }

  abrirCrear(): void {
    this.error.set('');
    this.dialog
      .open<ModeloDialogComponent, ModeloDialogData, ModeloRequest>(ModeloDialogComponent, {
        ...TAMANIO_DIALOGO,
        data: { modelo: null, marcas: this.marcas() },
      })
      .afterClosed()
      .subscribe(datos => {
        if (!datos) return;
        this.ejecutar(this.modeloService.crear(datos), MSG.creado);
      });
  }

  abrirEditar(modelo: Modelo): void {
    this.error.set('');
    this.dialog
      .open<ModeloDialogComponent, ModeloDialogData, ModeloRequest>(ModeloDialogComponent, {
        ...TAMANIO_DIALOGO,
        data: { modelo, marcas: this.marcas() },
      })
      .afterClosed()
      .subscribe(datos => {
        if (!datos) return;
        this.ejecutar(this.modeloService.actualizar(modelo.id, datos), MSG.actualizado);
      });
  }

  abrirBorrar(modelo: Modelo): void {
    this.error.set('');
    this.dialog
      .open<ConfirmarDialogComponent, ConfirmarDialogData, boolean>(ConfirmarDialogComponent, {
        ...TAMANIO_DIALOGO,
        data: {
          titulo: 'Eliminar modelo',
          mensaje: `¿Seguro que querés eliminar el modelo ${modelo.marca} ${modelo.nombre}? Esta acción no se puede deshacer.`,
          accion: 'Eliminar',
        },
      })
      .afterClosed()
      .subscribe(confirmado => {
        if (!confirmado) return;
        this.ejecutar(this.modeloService.eliminar(modelo.id), MSG.eliminado, MSG.errorEliminar);
      });
  }

  // Años registrados para el grupo (de mayor a menor)
  protected aniosDelGrupo(grupo: GrupoModelo): number[] {
    const aniosUnicos = new Set(grupo.modelos.flatMap(modelo => modelo.anios));
    return [...aniosUnicos].sort((anioA, anioB) => anioB - anioA);
  }

  protected anioElegido(grupo: GrupoModelo): number {
    const anioGuardado = this.anioElegidoPorGrupo()[grupo.clave];
    const aniosDelGrupo = this.aniosDelGrupo(grupo);
    return anioGuardado !== undefined && aniosDelGrupo.includes(anioGuardado) ? anioGuardado : aniosDelGrupo[0];
  }

  // Tipos vinculados al año elegido
  protected tiposDelAnio(grupo: GrupoModelo): TipoModelo[] {
    const anioSeleccionado = this.anioElegido(grupo);
    return grupo.modelos
      .filter(modelo => modelo.anios.includes(anioSeleccionado))
      .map(modelo => modelo.tipoModelo);
  }

  protected tipoElegido(grupo: GrupoModelo): TipoModelo | undefined {
    const tiposDelAnio = this.tiposDelAnio(grupo);
    const tipoGuardado = this.tipoElegidoPorGrupo()[grupo.clave];
    return tipoGuardado && tiposDelAnio.includes(tipoGuardado) ? tipoGuardado : tiposDelAnio[0];
  }

  // Registro concreto (marca + nombre + tipo) que corresponde a lo elegido en los desplegables
  protected modeloElegido(grupo: GrupoModelo): Modelo {
    const tipoSeleccionado = this.tipoElegido(grupo);
    return grupo.modelos.find(modelo => modelo.tipoModelo === tipoSeleccionado) ?? grupo.modelos[0];
  }

  protected elegirAnio(grupo: GrupoModelo, anio: number): void {
    this.anioElegidoPorGrupo.update(elegidos => ({ ...elegidos, [grupo.clave]: anio }));
  }

  protected elegirTipo(grupo: GrupoModelo, tipo: TipoModelo): void {
    this.tipoElegidoPorGrupo.update(elegidos => ({ ...elegidos, [grupo.clave]: tipo }));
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
