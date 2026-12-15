import { Link, Outlet } from 'react-router'

export function AdminLayout() {
  return (
    <>
      <header style={{ display: 'flex', gap: 'var(--espacio)', padding: 'var(--espacio)', borderBottom: '2px solid var(--color-borde)' }}>
        <strong>FieldFlow</strong>
        <nav style={{ display: 'flex', gap: 'var(--espacio)' }}>
          <Link to="/admin/ordenes">Órdenes</Link>
          <Link to="/admin/clientes">Clientes</Link>
          <Link to="/admin/tecnicos">Técnicos</Link>
          <Link to="/admin/configuracion">Configuración</Link>
        </nav>
      </header>
      <Outlet />
    </>
  )
}

export function TecnicoLayout() {
  return (
    <div style={{ maxWidth: 480, margin: '0 auto' }}>
      <Outlet />
    </div>
  )
}
