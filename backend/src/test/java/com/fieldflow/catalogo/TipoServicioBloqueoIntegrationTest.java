package com.fieldflow.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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
 * Mismo criterio que {@link CategoriaBloqueoIntegrationTest} para los tipos de servicio (CU-14): editar o dar de baja
 * carga el tipo con bloqueo de escritura y una espera máxima de 5 s. Si otra transacción lo retiene más, responde
 * 409 TIPO_SERVICIO_OCUPADO en lugar de 500, y el tipo no cambia. El código y el mensaje no están en el issue #14
 * (señalado en el PR). Cada test tarda unos 5 s.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TipoServicioBloqueoIntegrationTest {

    private static final String PASSWORD = "secreto-123";
    private static final String RUTA = "/api/tipos-servicio";
    private static final long ESPERA_SEGUNDOS = 30;
    private static final Duration TOPE_DEL_BLOQUEO = Duration.ofSeconds(5);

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
    private final ExecutorService hilos = Executors.newSingleThreadExecutor();

    private String tokenAdmin;

    @BeforeEach
    void cargarDatos() throws Exception {
        TiposServicioDeEjemplo.borrarLosDemas(jdbc);
        usuarios.deleteAll();
        usuarios.save(new Usuario("Beto Admin", "beto@empresa.com", passwordEncoder.encode(PASSWORD), Rol.ADMIN));
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", "beto@empresa.com", "password", PASSWORD))))
                .andReturn();
        tokenAdmin = json.readTree(r.getResponse().getContentAsString()).get("token").asString();
    }

    @AfterEach
    void limpiar() {
        hilos.shutdownNow();
        TiposServicioDeEjemplo.borrarLosDemas(jdbc);
    }

    private MvcResult conAdmin(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.header("Authorization", "Bearer " + tokenAdmin)).andReturn();
    }

    private static Map<String, Object> cuerpo(String nombre) {
        return Map.of("nombre", nombre, "fotosAntesMinimas", 1, "fotosDespuesMinimas", 1, "items",
                List.of(Map.of("texto", "¿Limpio?", "tipoRespuesta", "SI_NO", "obligatorio", true)));
    }

    private String crearInspeccion() throws Exception {
        Map<String, Object> pedido = new HashMap<>(cuerpo("Inspección"));
        pedido.put("categoriaId", CategoriasDeEjemplo.MAQUINARIA);
        MvcResult r = conAdmin(post(RUTA).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(pedido)));
        assertThat(r.getResponse().getStatus()).isEqualTo(201);
        return json.readTree(r.getResponse().getContentAsString()).get("id").asString();
    }

    private MvcResult conElTipoBloqueado(String id, MockHttpServletRequestBuilder pedido) throws Exception {
        CountDownLatch bloqueado = new CountDownLatch(1);
        CountDownLatch soltar = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transacciones);
        Future<?> otra = hilos.submit(() -> tx.executeWithoutResult(estado -> {
            jdbc.queryForObject("select id from tipos_servicio where id = ?::uuid for update", String.class, id);
            bloqueado.countDown();
            try {
                soltar.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }));
        try {
            if (!bloqueado.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)) {
                otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
                throw new AssertionError("La otra transacción no tomó el bloqueo.");
            }
            long inicio = System.nanoTime();
            MvcResult r = conAdmin(pedido);
            assertThat(Duration.ofNanos(System.nanoTime() - inicio)).as("el pedido esperó el bloqueo")
                    .isGreaterThanOrEqualTo(TOPE_DEL_BLOQUEO.minusMillis(100));
            return r;
        } finally {
            soltar.countDown();
            otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        }
    }

    private void esOcupado(MvcResult r) throws Exception {
        JsonNode cuerpo = json.readTree(r.getResponse().getContentAsString());
        assertThat(r.getResponse().getStatus()).as("estado HTTP (excepción: %s, cuerpo: %s)",
                r.getResolvedException(), cuerpo).isEqualTo(409);
        assertThat(cuerpo.get("codigo").asString()).isEqualTo("TIPO_SERVICIO_OCUPADO");
        assertThat(cuerpo.get("mensaje").asString())
                .isEqualTo("El tipo de servicio está siendo modificado por otra persona. Intenta nuevamente.");
        assertThat(cuerpo.get("campos").isEmpty()).isTrue();
    }

    private JsonNode consultar(String id) throws Exception {
        return json.readTree(conAdmin(get(RUTA + "/" + id)).getResponse().getContentAsString());
    }

    @Test
    void editarConElTipoBloqueadoMasDelTopeResponde409YNoCambia() throws Exception {
        String id = crearInspeccion();
        JsonNode antes = consultar(id);
        esOcupado(conElTipoBloqueado(id, put(RUTA + "/" + id).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(cuerpo("Inspección nueva")))));
        assertThat(consultar(id)).isEqualTo(antes);
    }

    @Test
    void darDeBajaConElTipoBloqueadoMasDelTopeResponde409YSigueActivo() throws Exception {
        String id = crearInspeccion();
        JsonNode antes = consultar(id);
        esOcupado(conElTipoBloqueado(id, delete(RUTA + "/" + id)));
        assertThat(consultar(id)).isEqualTo(antes);
    }
}
