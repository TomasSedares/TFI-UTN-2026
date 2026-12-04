import { Routes } from '@angular/router';
import { roleGuard } from '../../guards/role.guard';
import { ROL } from '../../models/Usuario';

export const routes: Routes = [
  {
    path: '',
    loadComponent: () =>
      import('./menu.component').then((m) => m.MenuComponent),
    children: [
      {
        path: 'dashboard',
        loadComponent: () =>
          import('./dashboard/dashboard.component').then((m) => m.DashboardComponent),
      },
      {
        path: 'marcas',
        loadComponent: () =>
          import('./marcas/marcas.component').then((m) => m.MarcasComponent),
      },
      {
        path: 'modelos',
        loadComponent: () =>
          import('./modelos/modelos.component').then((m) => m.ModelosComponent),
      },
      {
        path: 'transacciones',
        loadComponent: () =>
          import('./transacciones/transacciones.component').then((m) => m.TransaccionesComponent),
      },
      {
        path: 'solicitudes',
        loadComponent: () =>
          import('./solicitudes/solicitudes.component').then((m) => m.SolicitudesComponent),
      },
      {
        path: 'usuarios',
        canActivate: [roleGuard],
        data: {roles: [ROL.ADMINISTRADOR]},
        loadComponent: () =>
          import('./usuarios/usuarios.component').then((m) => m.UsuariosComponent),
      },
      {
        path: 'comisiones',
        canActivate: [roleGuard],
        data: {roles: [ROL.ADMINISTRADOR]},
        loadComponent: () =>
          import('./comisiones/comisiones.component').then((m) => m.ComisionesComponent),
      },
      {
        path: 'historial-transacciones',
        canActivate: [roleGuard],
        data: {roles: [ROL.ADMINISTRADOR]},
        loadComponent: () =>
          import('./historial-transacciones/historial-transacciones.component').then((m) => m.HistorialTransaccionesComponent),
      },
      {
        path: 'vehiculos',
        loadComponent: () =>
          import('./vehiculos/vehiculos.component').then((m) => m.VehiculosComponent),
      },
    ],
  },
];
