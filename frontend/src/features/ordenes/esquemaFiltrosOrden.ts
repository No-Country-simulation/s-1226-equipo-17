import { z } from 'zod'
import { fechaValida } from './esquemaOrden'
import type { EstadoOrden } from './ordenesApi'
import { DESDE_INVALIDA, HASTA_ANTES_DE_DESDE, HASTA_INVALIDA } from './textosOrden'

// Filtros del listado de OT con las reglas y mensajes de la tabla de parámetros del issue #8. El servidor tiene la última
// palabra; acá se avisa antes de consultar.

export interface DatosFiltrosOrden {
  estado: EstadoOrden | ''
  tecnicoId: string
  desde: string
  hasta: string
}

export const FILTROS_VACIOS: DatosFiltrosOrden = { estado: '', tecnicoId: '', desde: '', hasta: '' }

const fecha = (mensaje: string) => z.string().refine((valor) => valor === '' || fechaValida(valor), { message: mensaje })

export const esquemaFiltrosOrden = z
  .object({
    estado: z.enum(['', 'PENDIENTE', 'ASIGNADA', 'EN_EJECUCION', 'FINALIZADA']),
    tecnicoId: z.string(),
    desde: fecha(DESDE_INVALIDA),
    hasta: fecha(HASTA_INVALIDA),
  })
  .superRefine(({ desde, hasta }, ctx) => {
    // Las fechas AAAA-MM-DD se comparan como texto.
    if (desde && hasta && fechaValida(desde) && fechaValida(hasta) && hasta < desde) {
      ctx.addIssue({ code: 'custom', path: ['hasta'], message: HASTA_ANTES_DE_DESDE })
    }
  })
