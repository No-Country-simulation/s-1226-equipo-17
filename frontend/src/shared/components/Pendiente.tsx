// Marcador para pantallas que todavía no se implementaron.
export function Pendiente({ titulo, cu }: { titulo: string; cu: string }) {
  return (
    <main style={{ padding: 'var(--espacio)' }}>
      <h1>{titulo}</h1>
      <p>Pendiente: {cu}.</p>
    </main>
  )
}
