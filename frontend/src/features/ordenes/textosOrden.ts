import type { EstadoOrden } from './ordenesApi'

// Textos de la pantalla Crear OT (CU-06). El aviso de OT creada es el del issue #6.
export const mensajeOrdenCreada = (numero: number) => `OT ${numero} creada.`

// El issue #6 pide confirmar antes de salir ("Salir antes de confirmar descarta todo, previa confirmación") pero no trae
// el texto: es una propuesta, con el mismo estilo que las confirmaciones de baja.
export const CONFIRMACION_SALIR = '¿Salir sin crear la OT? Se descarta todo lo cargado.'

// Listado y detalle (CU-08). Los mensajes entre comillas son los del issue #8.
export const ETIQUETA_ESTADO: Record<EstadoOrden, string> = {
  PENDIENTE: 'Pendiente',
  ASIGNADA: 'Asignada',
  EN_EJECUCION: 'En ejecución',
  FINALIZADA: 'Finalizada',
}
export const SIN_RESULTADOS = 'No hay OT que coincidan con los filtros.'
export const SIN_EVIDENCIA = 'Todavía no hay evidencia.'
export const HASTA_ANTES_DE_DESDE = "La fecha 'hasta' no puede ser anterior a 'desde'."
export const DESDE_INVALIDA = "La fecha 'desde' no es válida."
export const HASTA_INVALIDA = "La fecha 'hasta' no es válida."
// Textos que el issue #8 no trae (propuesta).
export const SIN_TECNICO = 'Sin asignar'
export const SIN_HISTORIAL = 'El equipo no tiene otras OT finalizadas.'
