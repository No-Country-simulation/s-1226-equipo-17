package com.fieldflow.catalogo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
import com.fieldflow.catalogo.dto.CategoriaRequest;
import com.fieldflow.catalogo.dto.ItemChecklistRequest;
import com.fieldflow.catalogo.dto.TipoServicioRequest;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * CU-14 S3: crear y clonar un tipo de servicio bloquean la categoría destino (SELECT ... FOR UPDATE, espera máxima
 * 5 s), igual que la baja de la categoría, y verifican que esté activa con el bloqueo tomado. Contra Postgres real:
 * <ul>
 * <li>carrera: una baja de la categoría ({@link CategoriaService#darDeBaja}) tiene el bloqueo y todavía no confirmó
 * cuando llega el alta o la clonación. El pedido espera y, al confirmarse la baja, responde 409 CATEGORIA_INACTIVA
 * sin crear nada. Sin el bloqueo, leería la categoría todavía activa y dejaría un tipo activo en una categoría
 * inactiva;</li>
 * <li>espera vencida: otra transacción retiene el bloqueo más de 5 s → 409 CATEGORIA_OCUPADA, con el mismo mensaje
 * que en CU-13, y no se crea nada.</li>
 * </ul>
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class TipoServicioCategoriaBloqueoIntegrationTest {

    private static final String PASSWORD = "secreto-123";
    private static final String RUTA = "/api/tipos-servicio";
    private static final long ESPERA_SEGUNDOS = 30;
    private static final Duration TOPE_DEL_BLOQUEO = Duration.ofSeconds(5);
    /** Cuánto se deja esperando el pedido antes de confirmar la baja (menos que el tope de 5 s). */
    private static final long PAUSA_MS = 1000;

    @Autowired
    MockMvc mvc;
    @Autowired
    CategoriaService categorias;
    @Autowired
    TipoServicioService tiposServicio;
    @Autowired
    UsuarioRepository usuarios;
    @Autowired
    PasswordEncoder passwordEncoder;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    PlatformTransactionManager transacciones;

    private final ObjectMapper json = new ObjectMapper();
    private final ExecutorService otraTransaccion = Executors.newSingleThreadExecutor();
    private final ExecutorService pedidos = Executors.newSingleThreadExecutor();

    private String tokenAdmin;
    private UUID categoria;

    @BeforeEach
    void cargarDatos() throws Exception {
        borrarDatos();
        usuarios.deleteAll();
        usuarios.save(new Usuario("Beto Admin", "beto@empresa.com", passwordEncoder.encode(PASSWORD), Rol.ADMIN));
        MvcResult r = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", "beto@empresa.com", "password", PASSWORD))))
                .andReturn();
        tokenAdmin = json.readTree(r.getResponse().getContentAsString()).get("token").asString();
        categoria = categorias.crear(new CategoriaRequest("Bombas", List.of())).id();
    }

    @AfterEach
    void limpiar() {
        otraTransaccion.shutdownNow();
        pedidos.shutdownNow();
        borrarDatos();
    }

    private void borrarDatos() {
        TiposServicioDeEjemplo.borrarLosDemas(jdbc);
        CategoriasDeEjemplo.borrarLasDemas(jdbc);
    }

    // --- Pedidos ---

    private static Map<String, Object> tipo(UUID categoriaId, String nombre) {
        Map<String, Object> t = new HashMap<>();
        t.put("categoriaId", categoriaId);
        t.put("nombre", nombre);
        t.put("fotosAntesMinimas", 1);
        t.put("fotosDespuesMinimas", 1);
        t.put("items", List.of(Map.of("texto", "¿Limpio?", "tipoRespuesta", "SI_NO", "obligatorio", true)));
        return t;
    }

    private MockHttpServletRequestBuilder crear(String nombre) throws Exception {
        return post(RUTA).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(tipo(categoria, nombre)));
    }

    private MockHttpServletRequestBuilder clonar(String id, String nombre) throws Exception {
        return post(RUTA + "/" + id + "/clonaciones").contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("nombre", nombre)));
    }

    private MvcResult conAdmin(MockHttpServletRequestBuilder pedido) throws Exception {
        return mvc.perform(pedido.header("Authorization", "Bearer " + tokenAdmin)).andReturn();
    }

    /** Un tipo activo en la categoría, creado antes de la carrera (para clonarlo). */
    private String crearOriginal() throws Exception {
        MvcResult r = conAdmin(crear("Inspección"));
        assertThat(r.getResponse().getStatus()).isEqualTo(201);
        return json.readTree(r.getResponse().getContentAsString()).get("id").asString();
    }

    // --- Estado guardado ---

    private boolean categoriaActiva() {
        return jdbc.queryForObject("select activo from categorias where id = ?", Boolean.class, categoria);
    }

    private List<String> tiposActivos() {
        return jdbc.queryForList("select nombre from tipos_servicio where categoria_id = ? and activo order by nombre",
                String.class, categoria);
    }

    private long tipos() {
        return jdbc.queryForObject("select count(*) from tipos_servicio where categoria_id = ?", Long.class,
                categoria);
    }

    private void esError(MvcResult r, String codigo, String mensaje) throws Exception {
        JsonNode cuerpo = json.readTree(r.getResponse().getContentAsString());
        assertThat(r.getResponse().getStatus()).as("estado HTTP (excepción: %s, cuerpo: %s)",
                r.getResolvedException(), cuerpo).isEqualTo(409);
        assertThat(cuerpo.get("codigo").asString()).isEqualTo(codigo);
        assertThat(cuerpo.get("mensaje").asString()).isEqualTo(mensaje);
        assertThat(cuerpo.get("campos").isObject()).isTrue();
        assertThat(cuerpo.get("campos").isEmpty()).isTrue();
    }

    // --- Carrera con la baja de la categoría ---

    /** La baja de la categoría (el método real del servicio), sin confirmar mientras corre el pedido. */
    private MvcResult duranteLaBajaDeLaCategoria(MockHttpServletRequestBuilder pedido) throws Exception {
        return mientrasOtraTransaccionNoConfirma(() -> categorias.darDeBaja(categoria), pedido);
    }

    /**
     * Otra transacción hace {@code trabajo} (con lo que toma sus bloqueos) y no confirma hasta que el pedido lleva
     * {@link #PAUSA_MS} en curso. Devuelve la respuesta del pedido y comprueba que el pedido esperó a esa transacción:
     * su respuesta llegó después de la orden de confirmar, tardó al menos {@link #PAUSA_MS} y no llegó al tope de 5 s
     * del bloqueo.
     * <p>
     * La pausa empieza recién cuando el hilo del pedido avisa que va a llamar a MockMvc ({@code pedidoEnCurso}), y la
     * espera se mide desde ese mismo instante. Así un hilo que arranca tarde (por ejemplo, en un CI cargado) no acorta
     * la espera medida: la pausa nunca empieza antes que la medición.
     */
    private MvcResult mientrasOtraTransaccionNoConfirma(Runnable trabajo, MockHttpServletRequestBuilder pedido)
            throws Exception {
        CountDownLatch trabajoHecho = new CountDownLatch(1);
        CountDownLatch confirmar = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transacciones);
        Future<?> otra = otraTransaccion.submit(() -> tx.executeWithoutResult(estado -> {
            trabajo.run();
            trabajoHecho.countDown();
            try {
                confirmar.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }));
        try {
            if (!trabajoHecho.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)) {
                otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
                throw new AssertionError("La otra transacción no hizo su trabajo.");
            }
            CountDownLatch pedidoEnCurso = new CountDownLatch(1);
            long[] inicioYFin = new long[2];
            Future<MvcResult> respuesta = pedidos.submit(() -> {
                inicioYFin[0] = System.nanoTime();
                pedidoEnCurso.countDown();
                MvcResult r = conAdmin(pedido);
                inicioYFin[1] = System.nanoTime();
                return r;
            });
            if (!pedidoEnCurso.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)) {
                throw new AssertionError("El pedido no empezó.");
            }
            Thread.sleep(PAUSA_MS);
            long ordenDeConfirmar = System.nanoTime();
            confirmar.countDown();
            otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            MvcResult r = respuesta.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            Duration espera = Duration.ofNanos(inicioYFin[1] - inicioYFin[0]);
            assertThat(inicioYFin[1]).as("el pedido respondió después de la orden de confirmar la otra transacción")
                    .isGreaterThanOrEqualTo(ordenDeConfirmar);
            assertThat(espera).as("el pedido esperó a que se confirmara la otra transacción")
                    .isGreaterThanOrEqualTo(Duration.ofMillis(PAUSA_MS));
            assertThat(espera).as("el pedido no venció la espera del bloqueo").isLessThan(TOPE_DEL_BLOQUEO);
            return r;
        } finally {
            confirmar.countDown();
        }
    }

    /** S3: crear mientras se da de baja la categoría → 409 CATEGORIA_INACTIVA y ningún tipo en ella. */
    @Test
    void crearDuranteLaBajaDeLaCategoriaDa409CategoriaInactivaYNoCreaNada() throws Exception {
        MvcResult r = duranteLaBajaDeLaCategoria(crear("Inspección"));

        esError(r, "CATEGORIA_INACTIVA", "La categoría está dada de baja.");
        assertThat(categoriaActiva()).isFalse();
        assertThat(tipos()).isZero();
    }

    /** S3: clonar mientras se da de baja la categoría → 409 CATEGORIA_INACTIVA y ningún tipo nuevo. */
    @Test
    void clonarDuranteLaBajaDeLaCategoriaDa409CategoriaInactivaYNoCreaNada() throws Exception {
        String id = crearOriginal();

        MvcResult r = duranteLaBajaDeLaCategoria(clonar(id, "Inspección 2"));

        esError(r, "CATEGORIA_INACTIVA", "La categoría está dada de baja.");
        assertThat(categoriaActiva()).isFalse();
        assertThat(tiposActivos()).containsExactly("Inspección");
        assertThat(tipos()).isEqualTo(1);
    }

    // --- Carrera con el renombre de otro tipo (R3-001) ---

    /**
     * R3-001: otro tipo de la misma categoría se renombra a "Revisión" en una transacción que todavía no confirmó.
     * Crear "revisión" no ve ese nombre al verificarlo, así que el índice único decide: el alta espera a la otra
     * transacción y, al confirmarse el renombre, responde 409 TIPO_SERVICIO_DUPLICADO (no 500 ni un bloqueo mutuo) y no
     * crea nada.
     */
    @Test
    void crearMientrasOtroTipoSeRenombraSinConfirmarDa409TipoServicioDuplicado() throws Exception {
        UUID id = UUID.fromString(crearOriginal());
        TipoServicioRequest renombre = new TipoServicioRequest(null, "Revisión", 1, 1,
                List.of(new ItemChecklistRequest("¿Limpio?", "SI_NO", null, null, true)));

        MvcResult r = mientrasOtraTransaccionNoConfirma(() -> tiposServicio.editar(id, renombre), crear("revisión"));

        esError(r, "TIPO_SERVICIO_DUPLICADO", "Ya existe un tipo de servicio con ese nombre en la categoría.");
        assertThat(tiposActivos()).containsExactly("Revisión");
        assertThat(tipos()).isEqualTo(1);
        assertThat(categoriaActiva()).isTrue();
    }

    // --- Espera vencida ---

    /**
     * Otra transacción toma el bloqueo de la categoría y lo suelta recién cuando el pedido termina, así que lo retiene
     * más de 5 s. Comprueba que el pedido esperó al menos el tope.
     */
    private MvcResult conLaCategoriaBloqueada(MockHttpServletRequestBuilder pedido) throws Exception {
        CountDownLatch bloqueada = new CountDownLatch(1);
        CountDownLatch soltar = new CountDownLatch(1);
        TransactionTemplate tx = new TransactionTemplate(transacciones);
        Future<?> otra = otraTransaccion.submit(() -> tx.executeWithoutResult(estado -> {
            jdbc.queryForObject("select id from categorias where id = ? for update", UUID.class, categoria);
            bloqueada.countDown();
            try {
                soltar.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            }
        }));
        try {
            if (!bloqueada.await(ESPERA_SEGUNDOS, TimeUnit.SECONDS)) {
                otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
                throw new AssertionError("La otra transacción no tomó el bloqueo.");
            }
            long inicio = System.nanoTime();
            MvcResult r = conAdmin(pedido);
            Duration espera = Duration.ofNanos(System.nanoTime() - inicio);
            assertThat(espera).as("el pedido esperó el bloqueo").isGreaterThanOrEqualTo(TOPE_DEL_BLOQUEO.minusMillis(100));
            assertThat(espera).as("el pedido no esperó a que se soltara el bloqueo")
                    .isLessThan(Duration.ofSeconds(ESPERA_SEGUNDOS));
            return r;
        } finally {
            soltar.countDown();
            otra.get(ESPERA_SEGUNDOS, TimeUnit.SECONDS);
        }
    }

    private void esCategoriaOcupada(MvcResult r) throws Exception {
        esError(r, "CATEGORIA_OCUPADA", "La categoría está siendo modificada por otra persona. Intenta nuevamente.");
    }

    /** S3: crear con la categoría bloqueada más de 5 s → 409 CATEGORIA_OCUPADA y no se crea nada. */
    @Test
    void crearConLaCategoriaBloqueadaMasDelTopeDa409CategoriaOcupada() throws Exception {
        esCategoriaOcupada(conLaCategoriaBloqueada(crear("Inspección")));
        assertThat(tipos()).isZero();
        assertThat(categoriaActiva()).isTrue();
    }

    /** S3: clonar con la categoría bloqueada más de 5 s → 409 CATEGORIA_OCUPADA y no se crea nada. */
    @Test
    void clonarConLaCategoriaBloqueadaMasDelTopeDa409CategoriaOcupada() throws Exception {
        String id = crearOriginal();
        esCategoriaOcupada(conLaCategoriaBloqueada(clonar(id, "Inspección 2")));
        assertThat(tiposActivos()).containsExactly("Inspección");
        assertThat(tipos()).isEqualTo(1);
    }
}
