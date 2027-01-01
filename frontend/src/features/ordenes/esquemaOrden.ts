import { z } from 'zod'
import type { CrearOrdenRequest } from './ordenesApi'

// Mismas reglas y mensajes que el issue #6 (secciones del formulario y tabla de POST /api/ordenes); el servidor tiene la
// última palabra. "Hoy" es el de America/Argentina/Buenos_Aires, como en el backend (CU-06, L5).

const MAXIMO_INSTRUCCIONES = 2000
const ZONA = 'America/Argentina/Buenos_Aires'

/** Valores del formulario, todos como texto ('' = sin elegir). El técnico no es un campo: lo elige el botón de la sección 3. */
export interface DatosOrdenFormulario {
  clienteId: string
  sedeId: string
  equipoId: string
  tipoServicioId: string
  fechaProgramada: string
  instrucciones: string
}

export const FORMULARIO_VACIO: DatosOrdenFormulario = {
  clienteId: '',
  sedeId: '',
  equipoId: '',
  tipoServicioId: '',
  fechaProgramada: '',
  instrucciones: '',
}

/** La fecha de hoy en Buenos Aires, como AAAA-MM-DD. */
export function hoyEnBuenosAires(ahora: Date = new Date()): string {
  // en-CA escribe las fechas como AAAA-MM-DD.
  return new Intl.DateTimeFormat('en-CA', { timeZone: ZONA, year: 'numeric', month: '2-digit', day: '2-digit' }).format(ahora)
}

/** AAAA-MM-DD y una fecha que existe (2026-02-30 no). */
export function fechaValida(texto: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(texto)) return false
  const [anio, mes, dia] = texto.split('-').map(Number)
  const fecha = new Date(Date.UTC(anio, mes - 1, dia))
  return fecha.getUTCFullYear() === anio && fecha.getUTCMonth() === mes - 1 && fecha.getUTCDate() === dia
}

const elegido = (mensaje: string) => z.string().refine((valor) => valor !== '', { message: mensaje })

/** Esquema del formulario completo. `hoy` (AAAA-MM-DD) es la fecha mínima. Cada regla va en su campo. */
export function esquemaOrden(hoy: string) {
  return z.object({
    clienteId: z.string(),
    sedeId: z.string(),
    equipoId: elegido('Elige un equipo.'),
    tipoServicioId: elegido('Elige un tipo de servicio.'),
    fechaProgramada: z.string().superRefine((valor, ctx) => {
      const fecha = valor.trim()
      const mensaje =
        fecha === ''
          ? 'La fecha es obligatoria.'
          : !fechaValida(fecha)
            ? 'La fecha no es válida.'
            : fecha < hoy
              ? 'La fecha no puede ser anterior a hoy.'
              : null
      if (mensaje) ctx.addIssue({ code: 'custom', message: mensaje })
    }),
    // El backend recorta antes de validar: se cuenta lo mismo que se guarda.
    instrucciones: z.string().refine((valor) => valor.trim().length <= MAXIMO_INSTRUCCIONES, {
      message: 'Las instrucciones no pueden superar 2000 caracteres.',
    }),
  })
}

/** Lo que se envía a la API. Sin técnico ("Dejar sin asignar"), `tecnicoId` no viaja. */
export function aCrearOrdenRequest(valores: DatosOrdenFormulario, tecnicoId?: string): CrearOrdenRequest {
  return {
    equipoId: valores.equipoId,
    tipoServicioId: valores.tipoServicioId,
    fechaProgramada: valores.fechaProgramada.trim(),
    instrucciones: valores.instrucciones.trim() || null,
    ...(tecnicoId ? { tecnicoId } : {}),
  }
}
