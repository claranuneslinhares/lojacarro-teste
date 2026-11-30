package br.edu.ifrn.testdrive;

import br.edu.ifrn.testdrive.dto.TestDriveDTO;
import br.edu.ifrn.testdrive.messaging.RabbitMQLogService;
import br.edu.ifrn.testdrive.services.TestDriveService;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.*;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:agenda;MODE=MySQL;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.dynamic=false",
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "agenda.abertura=08:00",
        "agenda.fechamento=18:00"
})
@AutoConfigureMockMvc
class TestDriveApplicationTests {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate db;

    @Autowired
    ObjectMapper mapper;

    @Autowired
    TestDriveService service;

    @MockitoBean
    RabbitMQLogService auditoria;

    @TestConfiguration
    static class HoraTeste {
        @Bean
        @Primary
        Clock relogioTeste() {
            return Clock.fixed(
                    Instant.parse("2026-12-01T12:00:00Z"),
                    ZoneId.of("America/Sao_Paulo")
            );
        }
    }

    @BeforeEach
    void prepararBanco() {
        db.update("delete from test_drive");
        db.update("delete from carro");
        db.update("delete from usuario");

        db.update("""
                insert into carro(id,modelo,situacao)
                values (1,'Civic','DISPONIVEL')
                """);

        db.update("""
                insert into usuario(id,nome,papel)
                values
                (2,'Maria','CLIENTE'),
                (3,'Joao','CLIENTE'),
                (4,'Gerente','GERENTE')
                """);
    }

    String token(Long id, String papel) {
        var key = Base64.getDecoder().decode(
                "MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY="
        );

        JwtEncoder encoder =
                new NimbusJwtEncoder(new ImmutableSecret<>(key));

        var claims = JwtClaimsSet.builder()
                .issuer("gerencia-usuarios")
                .subject(id.toString())
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("papel", papel)
                .build();

        return "Bearer " + encoder.encode(
                JwtEncoderParameters.from(
                        JwsHeader.with(MacAlgorithm.HS256).build(),
                        claims
                )
        ).getTokenValue();
    }

    String corpo(String hora) {
        return """
                {"carroId":1,"dataHora":"2026-12-02T%s:00"}
                """.formatted(hora);
    }

    long cadastrar(String hora) throws Exception {
        var resultado = mvc.perform(
                        post("/testdrive")
                                .header(
                                        "Authorization",
                                        token(2L, "CLIENTE")
                                )
                                .contentType("application/json")
                                .content(corpo(hora))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataHora")
                        .value("2026-12-02T" + hora + ":00"))
                .andReturn();

        return mapper.readTree(
                resultado.getResponse().getContentAsString()
        ).get("id").asLong();
    }

    @Test
    void exigeToken() throws Exception {
        mvc.perform(
                post("/testdrive")
                        .contentType("application/json")
                        .content(corpo("14:00"))
        ).andExpect(status().isUnauthorized());
    }

    @Test
    void clienteNaoAbreGestao() throws Exception {
        mvc.perform(
                get("/testdrive/gestao")
                        .header("Authorization", token(2L, "CLIENTE"))
        ).andExpect(status().isForbidden());
    }

    @Test
    void impedeSobreposicaoDeQuinzeMinutos() throws Exception {
        cadastrar("14:00");

        mvc.perform(
                post("/testdrive")
                        .header("Authorization", token(3L, "CLIENTE"))
                        .contentType("application/json")
                        .content(corpo("14:15"))
        ).andExpect(status().isConflict());
    }

    @Test
    void permiteReservasAdjacentes() throws Exception {
        cadastrar("14:00");
        cadastrar("14:30");

        assertEquals(
                2,
                db.queryForObject(
                        "select count(*) from test_drive",
                        Integer.class
                )
        );
    }

    @Test
    void cancelamentoLiberaHorario() throws Exception {
        long id = cadastrar("14:00");

        mvc.perform(
                        patch("/testdrive/" + id + "/cancelar")
                                .header(
                                        "Authorization",
                                        token(2L, "CLIENTE")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));

        cadastrar("14:00");
    }

    @Test
    void protegeTitularidadeEListaSomenteProprios() throws Exception {
        long id = cadastrar("14:00");

        mvc.perform(
                patch("/testdrive/" + id + "/cancelar")
                        .header("Authorization", token(3L, "CLIENTE"))
        ).andExpect(status().isNotFound());

        mvc.perform(
                        get("/testdrive/meus")
                                .header(
                                        "Authorization",
                                        token(3L, "CLIENTE")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
    }

    @Test
    void gerentePodeCancelarComDadosDoCliente() throws Exception {
        long id = cadastrar("14:00");

        mvc.perform(
                        get("/testdrive/gestao")
                                .param("data", "2026-12-02")
                                .param("carroId", "1")
                                .header(
                                        "Authorization",
                                        token(4L, "GERENTE")
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].cliente").value("Maria"));

        mvc.perform(
                patch("/testdrive/" + id + "/cancelar")
                        .header("Authorization", token(4L, "GERENTE"))
        ).andExpect(status().isOk());
    }

    @Test
    void somenteUmaReservaSimultaneaConfirma() throws Exception {
        var inicio = LocalDateTime.of(2026, 12, 2, 14, 0);
        var sinal = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);

        Callable<Integer> tentativa = () -> {
            sinal.await();

            try {
                service.cadastrar(
                        new TestDriveDTO(1L, inicio, ""),
                        2L
                );
                return 201;
            } catch (ResponseStatusException erro) {
                return erro.getStatusCode().value();
            }
        };

        try {
            Future<Integer> a = executor.submit(tentativa);
            Future<Integer> b = executor.submit(tentativa);

            sinal.countDown();

            var resultados = new ArrayList<>(List.of(
                    a.get(15, TimeUnit.SECONDS),
                    b.get(15, TimeUnit.SECONDS)
            ));

            Collections.sort(resultados);

            assertEquals(List.of(201, 409), resultados);

            assertEquals(
                    1,
                    db.queryForObject(
                            "select count(*) from test_drive",
                            Integer.class
                    )
            );
        } finally {
            executor.shutdownNow();
        }
    }
}