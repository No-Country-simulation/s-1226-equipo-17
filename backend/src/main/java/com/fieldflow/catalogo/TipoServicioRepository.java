package com.fieldflow.catalogo;

import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.QueryHints;
import org.springframework.data.repository.query.Param;

import jakarta.persistence.LockModeType;
import jakarta.persistence.QueryHint;

public interface TipoServicioRepository extends JpaRepository<TipoServicio, UUID> {

    /**
     * La lista (CU-14). {@code categoriaId} null no filtra por categoría. {@code patron} ya viene en minúsculas, con %
     * y _ escapados con '\' y envuelto en %. Devuelve solo lo que muestra la lista, con el nombre de la categoría en la
     * misma consulta; la cantidad de ítems la cuenta Postgres sin traer el checklist (R4-002).
     */
    @Query(value = """
            select new com.fieldflow.catalogo.TipoServicioResumen(t.id, t.nombre, c.id, c.nombre,
                t.fotosAntesMinimas, t.fotosDespuesMinimas,
                cast(function('jsonb_array_length', t.items) as Integer), t.activo)
            from TipoServicio t join t.categoria c
            where t.activo = :activo
              and (:categoriaId is null or c.id = :categoriaId)
              and lower(t.nombre) like :patron escape '\\'
            """, countQuery = """
            select count(t) from TipoServicio t
            where t.activo = :activo
              and (:categoriaId is null or t.categoria.id = :categoriaId)
              and lower(t.nombre) like :patron escape '\\'
            """)
    Page<TipoServicioResumen> buscar(@Param("categoriaId") UUID categoriaId, @Param("activo") boolean activo,
            @Param("patron") String patron, Pageable pagina);

    /**
     * El tipo de servicio para editarlo o darlo de baja, con bloqueo de escritura (SELECT ... FOR UPDATE) hasta el fin
     * de la transacción y una espera máxima de 5 segundos, como {@link CategoriaRepository#buscarParaModificar}.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @QueryHints(@QueryHint(name = "jakarta.persistence.lock.timeout", value = "5000"))
    @Query("select t from TipoServicio t where t.id = :id")
    Optional<TipoServicio> buscarParaModificar(@Param("id") UUID id);

    /**
     * Si otro tipo de servicio activo (distinto de {@code id}) de la categoría ya usa el nombre, sin distinguir
     * mayúsculas. Usa lower() como el índice único tipos_servicio_nombre_activo_unico (V6).
     */
    @Query("""
            select count(t) > 0 from TipoServicio t
            where t.activo = true and t.categoria.id = :categoriaId and lower(t.nombre) = lower(:nombre)
              and t.id <> :id
            """)
    boolean existeOtroActivoConNombre(@Param("categoriaId") UUID categoriaId, @Param("nombre") String nombre,
            @Param("id") UUID id);
}
