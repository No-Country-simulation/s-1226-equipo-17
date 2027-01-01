import type { EstadoOrden } from './ordenesApi'
import { ETIQUETA_ESTADO } from './textosOrden'

/** Estado de una OT con su texto; el relleno gris (index.css) solo lo refuerza. */
export function EtiquetaEstado({ estado }: { estado: EstadoOrden }) {
  return (
    <span className="etiqueta-estado" data-estado={estado}>
      {ETIQUETA_ESTADO[estado]}
    </span>
  )
}
