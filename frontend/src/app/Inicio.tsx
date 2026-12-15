import { Navigate } from 'react-router'
import { leerSesion, rutaInicial } from '../features/auth/sesion'

// "/" lleva a la pantalla inicial según el rol, o al login si no hay sesión.
export function Inicio() {
  const sesion = leerSesion()
  return <Navigate to={sesion ? rutaInicial(sesion.rol) : '/login'} replace />
}
