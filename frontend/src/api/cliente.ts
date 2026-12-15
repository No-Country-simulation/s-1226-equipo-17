import { leerSesion } from '../features/auth/sesion'

// Formato de error común de la API (ver CLAUDE.md, "Convenciones de la API").
export interface ErrorApi {
  codigo: string
  mensaje: string
  campos?: Record<string, string>
}

export class ApiError extends Error {
  readonly status: number
  readonly error: ErrorApi

  constructor(status: number, error: ErrorApi) {
    super(error.mensaje)
    this.status = status
    this.error = error
  }
}

const BASE = import.meta.env.VITE_API_URL ?? ''

export async function api<T>(ruta: string, opciones: RequestInit = {}): Promise<T> {
  const sesion = leerSesion()
  const headers = new Headers(opciones.headers)
  if (opciones.body && !headers.has('Content-Type')) headers.set('Content-Type', 'application/json')
  if (sesion) headers.set('Authorization', `Bearer ${sesion.token}`)

  const respuesta = await fetch(`${BASE}${ruta}`, { ...opciones, headers })

  if (!respuesta.ok) {
    const error = (await respuesta.json().catch(() => null)) as ErrorApi | null
    throw new ApiError(
      respuesta.status,
      error ?? { codigo: 'ERROR_INTERNO', mensaje: 'Ocurrió un error inesperado. Intenta nuevamente.' },
    )
  }
  return respuesta.status === 204 ? (undefined as T) : ((await respuesta.json()) as T)
}
