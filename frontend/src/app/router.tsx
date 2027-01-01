import { createBrowserRouter, Navigate, type RouteObject } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { ClienteDetallePage } from '../features/clientes/ClienteDetallePage'
import { CategoriasPage } from '../features/catalogo/CategoriasPage'
import { TiposServicioPage } from '../features/catalogo/TiposServicioPage'
import { ClientesPage } from '../features/clientes/ClientesPage'
import { SedeDetallePage } from '../features/clientes/SedeDetallePage'
import { CrearOrdenPage } from '../features/ordenes/CrearOrdenPage'
import { OrdenDetallePage } from '../features/ordenes/OrdenDetallePage'
import { OrdenesPage } from '../features/ordenes/OrdenesPage'
import { TecnicosPage } from '../features/tecnicos/TecnicosPage'
import { Pendiente } from '../shared/components/Pendiente'
import { Inicio } from './Inicio'
import { AdminLayout, ConfiguracionLayout, TecnicoLayout } from './layouts'
import { RequireRol } from './RequireRol'

// Las rutas se exportan aparte para probarlas con un router en memoria.
export const rutas: RouteObject[] = [
  { path: '/', element: <Inicio /> },
  { path: '/login', element: <LoginPage /> },
  {
    path: '/admin',
    element: (
      <RequireRol rol="ADMIN">
        <AdminLayout />
      </RequireRol>
    ),
    children: [
      { index: true, element: <Navigate to="ordenes" replace /> },
      { path: 'ordenes', element: <OrdenesPage /> },
      { path: 'ordenes/nueva', element: <CrearOrdenPage /> },
      { path: 'ordenes/:ordenId', element: <OrdenDetallePage /> },
      { path: 'clientes', element: <ClientesPage /> },
      { path: 'clientes/:clienteId', element: <ClienteDetallePage /> },
      { path: 'sedes/:sedeId', element: <SedeDetallePage /> },
      { path: 'equipos/:equipoId/historial', element: <Pendiente titulo="Historial del equipo" cu="CU-09" /> },
      { path: 'tecnicos', element: <TecnicosPage /> },
      {
        path: 'configuracion',
        element: <ConfiguracionLayout />,
        children: [
          { index: true, element: <Navigate to="categorias" replace /> },
          { path: 'categorias', element: <CategoriasPage /> },
          { path: 'tipos-servicio', element: <TiposServicioPage /> },
        ],
      },
    ],
  },
  {
    path: '/tecnico',
    element: (
      <RequireRol rol="TECNICO">
        <TecnicoLayout />
      </RequireRol>
    ),
    children: [
      { index: true, element: <Navigate to="mis-ot" replace /> },
      { path: 'mis-ot', element: <Pendiente titulo="Mis OT" cu="CU-10, CU-12" /> },
      { path: 'ot/:id', element: <Pendiente titulo="Ejecutar OT" cu="CU-11" /> },
    ],
  },
  { path: '*', element: <Inicio /> },
]

export const router = createBrowserRouter(rutas)
