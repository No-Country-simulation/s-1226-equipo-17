package com.fieldflow.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.fieldflow.TestcontainersConfiguration;
import com.fieldflow.auth.Rol;
import com.fieldflow.auth.Usuario;
import com.fieldflow.auth.UsuarioRepository;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * CU-14 S2 y precondición del issue #14: "El sistema trae tipos de servicio de ejemplo, que se pueden editar y dar de
 * baja" (V7), asociados a las categorías de ejemplo de V5. Al terminar los deja como en V7 para los demás tests.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TiposServicioDeEjemploIntegrationTest {

    private static final String PASSWORD = "secreto-123";
    private static final String RUTA = "/api/tipos-servicio";

    @Autowired
    MockMvc mvc;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PlatformTransactionManager transacciones;

    private final ObjectMapper json = new ObjectMapper();

    private String tokenAdmin;

    @BeforeEach
    void cargarDatos() throws Exception {
        restaurar();
        usuarios.deleteAll();
        usuarios.save(new Usuario("Beto Admin", "beto@empresa.com", passwordEncoder.encode(PASSWORD), Rol.ADMIN));
        MvcResult login = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", "beto@empresa.com", "password", PASSWORD))))
                .andExpect(status().isOk()).andReturn();
        tokenAdmin = json.readTree(login.getResponse().getContentAsString()).get("token").asString();
    }

    @AfterEach
    void restaurar() {
        TiposServicioDeEjemplo.borrarLosDemas(jdbc);
        CategoriasDeEjemplo.borrarLasDemas(jdbc);
        TiposServicioDeEjemplo.restaurar(jdbc);
        CategoriasDeEjemplo.restaurar(jdbc);
    }

    private ResultActions conAdmin(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.header("Authorization", "Bearer " + tokenAdmin));
    }

    private JsonNode leer(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private static List<String> nombres(JsonNode pagina) {
        return pagina.get("contenido").valueStream().map(n -> n.get("nombre").asString()).toList();
    }

    /**
     * R4-001: V7 no deja tipos activos en una categoría de ejemplo que ya esté dada de baja cuando corre (por ejemplo,
     * una base donde el administrador dio de baja "Climatización" antes de desplegar V7). Se ejecuta el SQL real de V7
     * dentro de una transacción que se deshace al final: sin los tipos de ejemplo y con Climatización de baja, V7 solo
     * inserta los de Maquinaria pesada. Después la base queda como estaba.
     */
    @Test
    void v7NoCreaTiposEnUnaCategoriaDeEjemploDadaDeBaja() throws Exception {
        String v7 = new ClassPathResource("db/migration/V7__tipos_servicio_de_ejemplo.sql")
                .getContentAsString(StandardCharsets.UTF_8);
        List<String> insertados = new ArrayList<>();
        new TransactionTemplate(transacciones).executeWithoutResult(estado -> {
            jdbc.update("delete from tipos_servicio where id in (" + TiposServicioDeEjemplo.IDS + ")");
            jdbc.update("update categorias set activo = false where id = ?::uuid", CategoriasDeEjemplo.CLIMATIZACION);
            jdbc.execute(v7);
            insertados.addAll(jdbc.queryForList("select id::text || ' ' || activo from tipos_servicio where id in ("
                    + TiposServicioDeEjemplo.IDS + ") order by id", String.class));
            estado.setRollbackOnly();
        });

        assertThat(insertados).containsExactly(TiposServicioDeEjemplo.PREVENTIVO_MAQUINARIA + " true",
                TiposServicioDeEjemplo.CORRECTIVO_MAQUINARIA + " true");
        assertThat(jdbc.queryForObject("select count(*) from tipos_servicio where activo and id in ("
                + TiposServicioDeEjemplo.IDS + ")", Long.class)).isEqualTo(3);
        assertThat(jdbc.queryForObject("select activo from categorias where id = ?::uuid", Boolean.class,
                CategoriasDeEjemplo.CLIMATIZACION)).isTrue();
    }

    @Test
    void losTiposDeEjemploExistenEnLasCategoriasDeEjemploYSePuedenEditarYDarDeBaja() throws Exception {
        assertThat(nombres(leer(conAdmin(get(RUTA + "?categoriaId=" + CategoriasDeEjemplo.MAQUINARIA))
                .andExpect(status().isOk()))))
                .containsExactly("Mantenimiento preventivo 250 h", "Reparación correctiva");
        JsonNode clima = leer(conAdmin(get(RUTA + "?categoriaId=" + CategoriasDeEjemplo.CLIMATIZACION)));
        assertThat(nombres(clima)).containsExactly("Mantenimiento preventivo");
        assertThat(clima.get("contenido").get(0).get("cantidadItems").asInt()).isEqualTo(4);

        // El del issue: los cuatro tipos de respuesta, en orden.
        JsonNode preventivo = leer(conAdmin(get(RUTA + "/" + TiposServicioDeEjemplo.PREVENTIVO_MAQUINARIA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Mantenimiento preventivo 250 h"))
                .andExpect(jsonPath("$.categoria.id").value(CategoriasDeEjemplo.MAQUINARIA))
                .andExpect(jsonPath("$.categoria.nombre").value("Maquinaria pesada"))
                .andExpect(jsonPath("$.fotosAntesMinimas").value(1))
                .andExpect(jsonPath("$.fotosDespuesMinimas").value(1))
                .andExpect(jsonPath("$.activo").value(true))
                .andExpect(jsonPath("$.items[0].posicion").value(1))
                .andExpect(jsonPath("$.items[0].texto").value("¿El filtro de aire está limpio?"))
                .andExpect(jsonPath("$.items[0].tipoRespuesta").value("SI_NO"))
                .andExpect(jsonPath("$.items[1].texto").value("Presión de aceite"))
                .andExpect(jsonPath("$.items[1].tipoRespuesta").value("NUMERO"))
                .andExpect(jsonPath("$.items[1].unidad").value("psi"))
                .andExpect(jsonPath("$.items[2].texto").value("Estado de las correas"))
                .andExpect(jsonPath("$.items[2].tipoRespuesta").value("OPCION"))
                .andExpect(jsonPath("$.items[2].opciones[0]").value("Bueno"))
                .andExpect(jsonPath("$.items[2].opciones[2]").value("Malo"))
                .andExpect(jsonPath("$.items[3].texto").value("Número de serie del filtro instalado"))
                .andExpect(jsonPath("$.items[3].tipoRespuesta").value("TEXTO"))
                .andExpect(jsonPath("$.items[3].obligatorio").value(false)));
        assertThat(preventivo.get("items")).hasSize(4);

        // Se edita con lo recibido (como haría la pantalla) y se da de baja como cualquier otro.
        Map<String, Object> pedido = json.convertValue(preventivo, Map.class);
        pedido.remove("id");
        pedido.remove("categoria");
        pedido.remove("activo");
        pedido.put("nombre", "Mantenimiento preventivo 300 h");
        JsonNode editado = leer(conAdmin(put(RUTA + "/" + TiposServicioDeEjemplo.PREVENTIVO_MAQUINARIA)
                .contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(pedido)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nombre").value("Mantenimiento preventivo 300 h")));
        assertThat(editado.get("items")).isEqualTo(preventivo.get("items"));

        conAdmin(delete(RUTA + "/" + TiposServicioDeEjemplo.CORRECTIVO_MAQUINARIA)).andExpect(status().isNoContent());
        assertThat(nombres(leer(conAdmin(get(RUTA + "?categoriaId=" + CategoriasDeEjemplo.MAQUINARIA)))))
                .containsExactly("Mantenimiento preventivo 300 h");
    }
}
