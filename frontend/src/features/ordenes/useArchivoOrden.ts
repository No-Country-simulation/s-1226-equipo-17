import { useEffect, useState } from 'react'
import { apiArchivo } from '../../api/cliente'

interface Archivo {
  url: string
  src: string | null
  error: boolean
}

/**
 * Foto, nota de voz o firma de una OT (CU-08). Sus rutas piden sesión de administrador y `<img>`/`<audio>` no mandan el
 * token: se bajan con la API y se muestran desde un blob, que se libera al desmontar o cambiar de archivo.
 */
export function useArchivoOrden(url: string): { src: string | null; error: boolean } {
  const [archivo, setArchivo] = useState<Archivo | null>(null)

  useEffect(() => {
    let vigente = true
    let creada: string | null = null
    apiArchivo(url)
      .then((blob) => {
        if (!vigente) return
        creada = URL.createObjectURL(blob)
        setArchivo({ url, src: creada, error: false })
      })
      .catch(() => {
        if (vigente) setArchivo({ url, src: null, error: true })
      })
    return () => {
      vigente = false
      if (creada) URL.revokeObjectURL(creada)
    }
  }, [url])

  return archivo?.url === url ? { src: archivo.src, error: archivo.error } : { src: null, error: false }
}
