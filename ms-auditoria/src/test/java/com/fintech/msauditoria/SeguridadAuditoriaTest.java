package com.fintech.msauditoria;

import com.fintech.msauditoria.dto.EventoAuditoria;
import com.fintech.msauditoria.repository.AuditoriaRepository;
import com.sun.net.httpserver.HttpServer;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.ApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import javax.crypto.SecretKey;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.http.HttpHeaders.*;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.autoconfigure.exclude="
                + "org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration,"
                + "org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class SeguridadAuditoriaTest {
    private static final String AUDITORIA = "/api/auditoria";
    private static final String CABECERA_INTERNA = "X-Internal-Service";
    private static final String SECRETO_JWT =
            Base64.getEncoder().encodeToString(Jwts.SIG.HS256.key().build().getEncoded());
    private static final SecretKey FIRMA = Keys.hmacShaKeyFor(SECRETO_JWT.getBytes(StandardCharsets.UTF_8));
    private static final String CLAVE_INTERNA = UUID.randomUUID().toString();
    private static final AtomicInteger ESTADO_IDENTIDAD = new AtomicInteger(204);
    private static final AtomicInteger CONSULTAS_IDENTIDAD = new AtomicInteger();
    private static final String REGISTRO = """
            {"accion":"ACTUALIZAR","entidadAfectada":"CUENTA","entidadId":1}
            """;
    private static final String EVENTO = """
            {"eventoId":"evento-prueba","usuarioEjecutor":"operador","rolEjecutor":"OPERADOR",
             "accion":"ACTUALIZAR","entidadAfectada":"CUENTA","entidadId":1,
             "fechaRegistro":"2026-01-01T12:00:00"}
            """;

    private static HttpServer identidad;

    @Autowired private MockMvc mvc;
    @Autowired private ApplicationContext contexto;
    @MockBean private AuditoriaRepository repositorio;
    @MockBean private JdbcTemplate jdbc;

    @DynamicPropertySource
    static void configurar(DynamicPropertyRegistry propiedades) throws IOException {
        identidad = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        identidad.createContext("/api/usuarios/internal/session", intercambio -> {
            try (intercambio) {
                CONSULTAS_IDENTIDAD.incrementAndGet();
                var cabeceras = intercambio.getRequestHeaders();
                String bearer = cabeceras.getFirst(AUTHORIZATION);
                boolean solicitudValida = "GET".equals(intercambio.getRequestMethod())
                        && bearer != null && bearer.startsWith("Bearer ")
                        && CLAVE_INTERNA.equals(cabeceras.getFirst(CABECERA_INTERNA));
                intercambio.sendResponseHeaders(solicitudValida ? ESTADO_IDENTIDAD.get() : 400, -1);
            }
        });
        identidad.start();
        propiedades.add("services.usuarios.url", () -> "http://127.0.0.1:" + identidad.getAddress().getPort());
        propiedades.add("app.internal.service-key", () -> CLAVE_INTERNA);
        propiedades.add("app.jwt.secret", () -> SECRETO_JWT);
    }

    @BeforeEach
    void restablecerIdentidad() {
        ESTADO_IDENTIDAD.set(204);
        CONSULTAS_IDENTIDAD.set(0);
    }

    @AfterAll
    static void detenerSimulador() {
        if (identidad != null) {
            identidad.stop(0);
        }
    }

    @Test
    void arrancaSinUsuarioLocalNiMecanismosDeLogin() throws Exception {
        assertThat(contexto.getBeansOfType(UserDetailsService.class)).isEmpty();
        mvc.perform(get(AUDITORIA).header(AUTHORIZATION, "Basic dGVzdDp0ZXN0"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(WWW_AUTHENTICATE));
        mvc.perform(get("/login")).andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist(LOCATION));
        mvc.perform(post("/login")).andExpect(status().isUnauthorized());
        assertSinPersistencia();
    }

    @Test
    void permiteHealthYDeniegaRutasSinRegla() throws Exception {
        mvc.perform(get("/health")).andExpect(status().isOk());
        mvc.perform(get(AUDITORIA + "/otra-ruta").header(AUTHORIZATION, bearer("ADMIN")))
                .andExpect(status().isForbidden());
        verify(jdbc).queryForObject("SELECT 1", Integer.class);
        verifyNoMoreInteractions(jdbc);
        verifyNoInteractions(repositorio);
    }

    @Test
    void permiteListarComoAdminSinConservarAutenticacion() throws Exception {
        when(repositorio.buscar(isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class)))
                .thenReturn(Page.empty());
        mvc.perform(get(AUDITORIA).header(AUTHORIZATION, bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(SET_COOKIE))
                .andExpect(resultado -> assertThat(resultado.getRequest().getSession(false)).isNull());
        mvc.perform(get(AUDITORIA)).andExpect(status().isUnauthorized());
        assertThat(CONSULTAS_IDENTIDAD.get()).isEqualTo(1);
        verify(repositorio).buscar(isNull(), isNull(), isNull(), isNull(), isNull(), any(Pageable.class));
        verifyNoMoreInteractions(repositorio);
        verifyNoInteractions(jdbc);
    }

    @Test
    void rechazaListarConOtroRol() throws Exception {
        mvc.perform(get(AUDITORIA).header(AUTHORIZATION, bearer("OPERADOR")))
                .andExpect(status().isForbidden());
        assertThat(CONSULTAS_IDENTIDAD.get()).isEqualTo(1);
        assertSinPersistencia();
    }

    @Test
    void rechazaJwtInvalidoOExpiradoAntesDeConsultarIdentidad() throws Exception {
        mvc.perform(get(AUDITORIA).header(AUTHORIZATION, "Bearer invalido"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get(AUDITORIA).header(AUTHORIZATION, bearer("ADMIN", Instant.now().minusSeconds(60))))
                .andExpect(status().isUnauthorized());
        assertThat(CONSULTAS_IDENTIDAD.get()).isZero();
        assertSinPersistencia();
    }

    @Test
    void rechazaSesionRevocadaOIdentidadIndisponible() throws Exception {
        ESTADO_IDENTIDAD.set(401);
        registrar(bearer("ADMIN"), CLAVE_INTERNA).andExpect(status().isUnauthorized());
        ESTADO_IDENTIDAD.set(503);
        registrar(bearer("ADMIN"), CLAVE_INTERNA).andExpect(status().isUnauthorized());
        assertThat(CONSULTAS_IDENTIDAD.get()).isEqualTo(2);
        assertSinPersistencia();
    }

    @Test
    void registroInternoExigeJwtYClave() throws Exception {
        registrar(null, CLAVE_INTERNA).andExpect(status().isUnauthorized());
        registrar(bearer("OPERADOR"), null).andExpect(status().isForbidden());
        registrar(bearer("OPERADOR"), "incorrecta").andExpect(status().isForbidden());
        assertSinPersistencia();
    }

    @Test
    void registroInternoUsaElActorAutenticado() throws Exception {
        when(repositorio.save(any())).thenAnswer(invocacion -> invocacion.getArgument(0));
        registrar(bearer("OPERADOR"), CLAVE_INTERNA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.usuarioEjecutor").value("operador"))
                .andExpect(jsonPath("$.rolEjecutor").value("OPERADOR"));
        verify(repositorio).save(any());
        verifyNoInteractions(jdbc);
    }

    @Test
    void eventosRechazanClaveAusenteOIncorrectaInclusoConJwt() throws Exception {
        mvc.perform(post(AUDITORIA + "/internal/eventos").contentType(APPLICATION_JSON).content(EVENTO))
                .andExpect(status().isForbidden());
        mvc.perform(post(AUDITORIA + "/internal/eventos").contentType(APPLICATION_JSON).content(EVENTO)
                        .header(CABECERA_INTERNA, "incorrecta").header(AUTHORIZATION, bearer("ADMIN")))
                .andExpect(status().isForbidden());
        assertSinPersistencia();
    }

    @Test
    void eventosAceptanClaveValidaSinJwt() throws Exception {
        when(jdbc.queryForObject(anyString(), org.mockito.ArgumentMatchers.<RowMapper<EventoAuditoria>>any(),
                eq("evento-prueba"))).thenReturn(new EventoAuditoria("evento-prueba", "operador", "OPERADOR",
                "ACTUALIZAR", "CUENTA", 1L, null, LocalDateTime.parse("2026-01-01T12:00:00"), null));
        mvc.perform(post(AUDITORIA + "/internal/eventos").contentType(APPLICATION_JSON).content(EVENTO)
                        .header(CABECERA_INTERNA, CLAVE_INTERNA))
                .andExpect(status().isNoContent());
        verify(jdbc).update(anyString(), eq("evento-prueba"), eq("operador"), eq("OPERADOR"),
                eq("ACTUALIZAR"), eq("CUENTA"), eq(1L), isNull(), any(LocalDateTime.class), isNull());
        assertThat(CONSULTAS_IDENTIDAD.get()).isZero();
        verifyNoInteractions(repositorio);
    }

    private ResultActions registrar(String bearer, String clave) throws Exception {
        var solicitud = post(AUDITORIA + "/internal").contentType(APPLICATION_JSON).content(REGISTRO);
        if (bearer != null) {
            solicitud.header(AUTHORIZATION, bearer);
        }
        if (clave != null) {
            solicitud.header(CABECERA_INTERNA, clave);
        }
        return mvc.perform(solicitud);
    }

    private void assertSinPersistencia() {
        verifyNoInteractions(repositorio, jdbc);
    }

    private static String bearer(String rol) {
        return bearer(rol, Instant.now().plusSeconds(300));
    }

    private static String bearer(String rol, Instant vencimiento) {
        return "Bearer " + Jwts.builder().subject("operador").claim("rol", rol).claim("userId", 1L)
                .expiration(Date.from(vencimiento)).signWith(FIRMA).compact();
    }
}
