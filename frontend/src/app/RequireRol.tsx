import type { ReactNode } from 'react'
import { Navigate } from 'react-router'
import { leerSesion, rutaInicial, type Rol } from '../features/auth/sesion'

// Protege un área según el rol. Sin sesión, va al login; con otro rol, a su propia área.
export function RequireRol({ rol, children }: { rol: Rol; children: ReactNode }) {
  const sesion = leerSesion()
  if (!sesion) return <Navigate to="/login" replace />
  if (sesion.rol !== rol) return <Navigate to={rutaInicial(sesion.rol)} replace />
  return children
}
