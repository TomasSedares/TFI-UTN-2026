import { Component, computed, inject, signal } from '@angular/core';
import { VehiculoService } from '../../services/vehiculo-service.service';
import { FiltrosVehiculo, Pagina, Vehiculo } from '../../models/Vehiculo';
import { VehiculoCardComponent } from '../../components/vehiculo-card/vehiculo-card.component';
import { Router } from '@angular/router';
import { MatIconModule } from '@angular/material/icon';
import { FiltrosComponent } from '../../components/filtros/filtros.component';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatButtonModule } from '@angular/material/button';

@Component({
  imports: [VehiculoCardComponent, MatIconModule, MatButtonModule, FiltrosComponent, MatPaginatorModule],
  selector: 'app-catalogo',
  styleUrl: './catalogo.component.scss',
  templateUrl: './catalogo.component.html',
})
export class CatalogoComponent {
  private readonly vehiculosSrv = inject(VehiculoService);
  private readonly router = inject(Router);

  readonly vehiculos = signal<Pagina<Vehiculo> | null>(null);
  readonly vehiculosList = computed(() => this.vehiculos()?.content);

  marcas = toSignal(this.vehiculosSrv.getMarcas(), { initialValue: [] });
  modelos = toSignal(this.vehiculosSrv.getModelos(), { initialValue: [] });
  combustibles = toSignal(this.vehiculosSrv.getCombustibles(), { initialValue: [] });
  transmisiones = toSignal(this.vehiculosSrv.getTransmisiones(), { initialValue: [] });

  filtros = signal<FiltrosVehiculo>({});
  pageIndex = signal(0);
  readonly pageSize = signal(9);

  // Opacidad del encabezado (1 = visible, 0 = oculto): baja al scrollear la grilla hacia abajo
  readonly opacidadEncabezado = signal(1);
  private readonly distanciaParaOcultarEncabezado = 120;

  // Solo mobile: muestra/oculta el panel de filtros.
  filtrosAbiertos = signal(false);

  constructor() {
    this.cargar();
  }

  private cargar(): void {
    this.vehiculosSrv
      .obtenerTodos(this.pageIndex(), this.pageSize(), this.filtros())
      .subscribe({
        next: res => this.vehiculos.set(res),
        error: err => console.log(err),
      });
  }

  onFiltrar(f: FiltrosVehiculo): void {
    this.filtros.set(f);
    this.pageIndex.set(0); 
    this.cargar();
  }

  onPagina(e: PageEvent): void {
    this.pageIndex.set(e.pageIndex);
    this.cargar();
  }

  onScrollGrilla(evento: Event): void {
    const distanciaScrolleada = (evento.target as HTMLElement).scrollTop;
    const opacidad = 1 - distanciaScrolleada / this.distanciaParaOcultarEncabezado;
    this.opacidadEncabezado.set(Math.min(1, Math.max(0, opacidad)));
  }

  irDetalle(id: number) {
    this.router.navigate(['/vehiculos', id]);
  }
}
