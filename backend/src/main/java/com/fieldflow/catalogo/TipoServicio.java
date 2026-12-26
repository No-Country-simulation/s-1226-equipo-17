package com.fieldflow.catalogo;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

/**
 * Tipo de servicio de una {@link Categoria} (CU-14), con la plantilla del checklist y las fotos mínimas de antes y de
 * después. La categoría no cambia nunca. Los ítems se guardan como una lista JSONB y editar la reemplaza entera (ADR
 * 0008): las OT copian ítems y fotos mínimas al crearse, así que los cambios solo alcanzan a las OT nuevas (CU-06).
 * Las ediciones y bajas concurrentes las ordena el bloqueo de {@link TipoServicioRepository#buscarParaModificar};
 * {@code @Version} queda como respaldo.
 */
@Entity
@Table(name = "tipos_servicio")
public class TipoServicio {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "categoria_id", nullable = false, updatable = false)
    private Categoria categoria;

    @Column(nullable = false, length = 80)
    private String nombre;

    @Column(name = "fotos_antes_minimas", nullable = false)
    private int fotosAntesMinimas;

    @Column(name = "fotos_despues_minimas", nullable = false)
    private int fotosDespuesMinimas;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private List<ItemChecklist> items = new ArrayList<>();

    @Column(nullable = false)
    private boolean activo = true;

    @Version
    private Long version;

    protected TipoServicio() {
    }

    public TipoServicio(Categoria categoria, String nombre, int fotosAntesMinimas, int fotosDespuesMinimas,
            List<ItemChecklist> items) {
        this.id = UUID.randomUUID();
        this.categoria = categoria;
        actualizar(nombre, fotosAntesMinimas, fotosDespuesMinimas, items);
    }

    /** PUT reemplaza nombre, fotos mínimas y la lista completa de ítems (en su orden); categoría y estado no. */
    public void actualizar(String nombre, int fotosAntesMinimas, int fotosDespuesMinimas, List<ItemChecklist> items) {
        this.nombre = nombre;
        this.fotosAntesMinimas = fotosAntesMinimas;
        this.fotosDespuesMinimas = fotosDespuesMinimas;
        this.items = new ArrayList<>(items);
    }

    /** Otro tipo de servicio activo, en la misma categoría, con las mismas fotos mínimas y los mismos ítems. */
    public TipoServicio clonar(String nombre) {
        return new TipoServicio(categoria, nombre, fotosAntesMinimas, fotosDespuesMinimas, items);
    }

    /** Baja lógica; si ya estaba de baja no cambia nada. */
    public void darDeBaja() {
        this.activo = false;
    }

    public UUID getId() {
        return id;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public String getNombre() {
        return nombre;
    }

    public int getFotosAntesMinimas() {
        return fotosAntesMinimas;
    }

    public int getFotosDespuesMinimas() {
        return fotosDespuesMinimas;
    }

    /** Los ítems en el orden del checklist. */
    public List<ItemChecklist> getItems() {
        return List.copyOf(items);
    }

    public boolean isActivo() {
        return activo;
    }
}
