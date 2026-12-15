export type Rol = 'ADMIN' | 'TECNICO'

export interface Sesion {
  token: string
  rol: Rol
  nombre: string
}

const CLAVE = 'fieldflow.sesion'

// localStorage puede fallar (modo privado, almacenamiento lleno): nunca rompe la app.
export function leerSesion(): Sesion | null {
  try {
    const crudo = localStorage.getItem(CLAVE)
    return crudo ? (JSON.parse(crudo) as Sesion) : null
  } catch {
    return null
  }
}

export function guardarSesion(sesion: Sesion): void {
  try {
    localStorage.setItem(CLAVE, JSON.stringify(sesion))
  } catch {
    /* sin almacenamiento: la sesión dura lo que la pestaña */
  }
}

export function cerrarSesion(): void {
  try {
    localStorage.removeItem(CLAVE)
  } catch {
    /* nada que hacer */
  }
}

export function rutaInicial(rol: Rol): string {
  return rol === 'ADMIN' ? '/admin/ordenes' : '/tecnico/mis-ot'
}
