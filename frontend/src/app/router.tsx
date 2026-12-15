import { createBrowserRouter, Navigate } from 'react-router'
import { LoginPage } from '../features/auth/LoginPage'
import { Pendiente } from '../shared/components/Pendiente'
import { Inicio } from './Inicio'
import { AdminLayout, TecnicoLayout } from './layouts'
import { RequireRol } from './RequireRol'

export const router = createBrowserRouter([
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
      { path: 'ordenes', element: <Pendiente titulo="Órdenes de trabajo" cu="CU-06, CU-07, CU-08" /> },
      { path: 'clientes', element: <Pendiente titulo="Clientes" cu="CU-02, CU-03, CU-04, CU-09" /> },
      { path: 'tecnicos', element: <Pendiente titulo="Técnicos" cu="CU-05" /> },
      { path: 'configuracion', element: <Pendiente titulo="Configuración" cu="CU-13, CU-14" /> },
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
])
