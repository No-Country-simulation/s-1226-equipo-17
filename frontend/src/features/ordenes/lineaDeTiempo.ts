import type { ItemChecklistOrden, OrdenDetalle } from './ordenesApi'
import { ETIQUETA_ESTADO } from './textosOrden'

/** Un hecho de la línea de tiempo del detalle (CU-08, decisión L2: "Recorrido de la OT"). */
export interface Hecho {
  /** ISO-8601 UTC. */
  en: string
  texto: string
}

const SIN_RESPUESTA = 'Sin respuesta'

/** La respuesta de un ítem del checklist como texto ("Sí", "45 psi"...), o "Sin respuesta". */
export function respuestaDe(item: ItemChecklistOrden): string {
  switch (item.tipoRespuesta) {
    case 'SI_NO':
      return item.valorSiNo === null ? SIN_RESPUESTA : item.valorSiNo ? 'Sí' : 'No'
    case 'OPCION':
      return item.valorOpcion ?? SIN_RESPUESTA
    case 'NUMERO':
      return item.valorNumero === null ? SIN_RESPUESTA : [item.valorNumero, item.unidad].filter((p) => p !== null).join(' ')
    case 'TEXTO':
      return item.valorTexto ?? SIN_RESPUESTA
  }
}

/**
 * Los hechos con hora de una OT, de más antiguo a más reciente: creación, cada cambio de estado con quién lo hizo, cada
 * respuesta del checklist y la conformidad. `iniciadaEn` y `finalizadaEn` solo se agregan si no hay un evento de ese
 * estado (el evento ya trae la hora y el usuario).
 */
export function hechosDeLaOrden(orden: OrdenDetalle): Hecho[] {
  const hechos: Hecho[] = [{ en: orden.creadaEn, texto: `OT creada · ${orden.creadaPor.nombre}` }]
  for (const evento of orden.eventos) {
    hechos.push({ en: evento.ocurridoEn, texto: `${ETIQUETA_ESTADO[evento.estadoNuevo]} · ${evento.usuario.nombre}` })
  }
  const conEvento = (estado: string) => orden.eventos.some((e) => e.estadoNuevo === estado)
  if (orden.iniciadaEn && !conEvento('EN_EJECUCION')) hechos.push({ en: orden.iniciadaEn, texto: 'Ejecución iniciada' })
  if (orden.finalizadaEn && !conEvento('FINALIZADA')) hechos.push({ en: orden.finalizadaEn, texto: 'Ejecución finalizada' })
  for (const item of orden.checklist) {
    if (item.respondidoEn) hechos.push({ en: item.respondidoEn, texto: `${item.texto}: ${respuestaDe(item)}` })
  }
  const conformidad = orden.conformidad
  if (conformidad) {
    const texto = conformidad.nombre ? `Conformidad: ${conformidad.nombre}` : `Sin conformidad: ${conformidad.motivoAusencia ?? ''}`
    hechos.push({ en: conformidad.conformidadEn, texto })
  }
  // sort es estable: a la misma hora se conserva el orden de arriba (la creación antes de su primer estado).
  return hechos.sort((a, b) => Date.parse(a.en) - Date.parse(b.en))
}

/** Una OT sin ejecutar: sin respuestas, fotos, notas de voz, observaciones ni conformidad. */
export function sinEvidencia(orden: OrdenDetalle): boolean {
  return (
    orden.fotos.length === 0 &&
    orden.notasVoz.length === 0 &&
    orden.observaciones === null &&
    orden.conformidad === null &&
    orden.checklist.every((i) => i.respondidoEn === null)
  )
}
