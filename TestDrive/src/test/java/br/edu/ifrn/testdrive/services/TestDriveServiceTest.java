package br.edu.ifrn.testdrive.services;

import br.edu.ifrn.testdrive.dto.TestDriveDTO;
import br.edu.ifrn.testdrive.model.*;
import br.edu.ifrn.testdrive.repository.*;
import br.edu.ifrn.testdrive.messaging.RabbitMQLogService;
import org.junit.jupiter.api.*;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class TestDriveServiceTest {

    TestDriveRepository agendas = mock(TestDriveRepository.class);
    CarroAgendaRepository carros = mock(CarroAgendaRepository.class);
    ClienteAgendaRepository clientes =
            mock(ClienteAgendaRepository.class);

    Clock clock = Clock.fixed(
            Instant.parse("2026-12-01T12:00:00Z"),
            ZoneId.of("America/Sao_Paulo")
    );

    TestDriveService service = new TestDriveService(
            agendas,
            carros,
            clientes,
            mock(RabbitMQLogService.class),
            clock,
            "08:00",
            "18:00"
    );

    CarroAgenda carro = new CarroAgenda();
    ClienteAgenda cliente = new ClienteAgenda();

    LocalDateTime inicio =
            LocalDateTime.of(2026, 12, 2, 14, 0);

    @BeforeEach
    void preparar() {
        ReflectionTestUtils.setField(carro, "id", 1L);
        ReflectionTestUtils.setField(carro, "modelo", "Civic");
        ReflectionTestUtils.setField(
                carro, "situacao", "DISPONIVEL"
        );

        ReflectionTestUtils.setField(cliente, "id", 2L);
        ReflectionTestUtils.setField(cliente, "nome", "Maria");
        ReflectionTestUtils.setField(
                cliente, "papel", "CLIENTE"
        );

        when(clientes.findById(2L))
                .thenReturn(Optional.of(cliente));

        when(carros.bloquear(1L))
                .thenReturn(Optional.of(carro));
    }

    @Test
    void rejeitaDataPassada() {
        assertThrows(ResponseStatusException.class, () ->
                service.cadastrar(
                        new TestDriveDTO(
                                1L, inicio.minusDays(10), ""
                        ),
                        2L
                ));

        verify(agendas, never()).saveAndFlush(any());
    }

    @Test
    void rejeitaReservaQueTerminaAposFechamento() {
        assertThrows(ResponseStatusException.class, () ->
                service.cadastrar(
                        new TestDriveDTO(
                                1L,
                                inicio.withHour(17).withMinute(45),
                                ""
                        ),
                        2L
                ));
    }

    @Test
    void rejeitaVeiculoVendido() {
        ReflectionTestUtils.setField(
                carro, "situacao", "VENDIDO"
        );

        assertThrows(ResponseStatusException.class, () ->
                service.cadastrar(
                        new TestDriveDTO(1L, inicio, ""),
                        2L
                ));
    }

    @Test
    void rejeitaConflitoDepoisDeBloquearVeiculo() {
        when(agendas.ocupados(
                1L,
                inicio.minusMinutes(30),
                inicio.plusMinutes(30)
        )).thenReturn(List.of(inicio.minusMinutes(15)));

        var erro = assertThrows(
                ResponseStatusException.class,
                () -> service.cadastrar(
                        new TestDriveDTO(1L, inicio, ""),
                        2L
                )
        );

        assertEquals(409, erro.getStatusCode().value());

        var ordem = inOrder(carros, agendas);
        ordem.verify(carros).bloquear(1L);
        ordem.verify(agendas).ocupados(
                1L,
                inicio.minusMinutes(30),
                inicio.plusMinutes(30)
        );
    }

    @Test
    void aceitaReservaLivre() {
        when(agendas.saveAndFlush(any()))
                .thenAnswer(invocacao -> {
                    TestDrive agenda = invocacao.getArgument(0);
                    ReflectionTestUtils.setField(
                            agenda, "id", 3L
                    );
                    return agenda;
                });

        TransactionSynchronizationManager.initSynchronization();

        try {
            var salvo = service.cadastrar(
                    new TestDriveDTO(1L, inicio, ""),
                    2L
            );

            assertEquals("CONFIRMADO", salvo.status());
            assertEquals(inicio.plusMinutes(30), salvo.fim());
            assertNotNull(salvo.criadoEm());
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    @Test
    void ocultaAgendamentoDeOutroCliente() {
        TestDrive agenda = new TestDrive(
                carro, cliente, inicio, "", inicio.minusDays(1)
        );

        when(agendas.bloquear(3L))
                .thenReturn(Optional.of(agenda));

        var erro = assertThrows(
                ResponseStatusException.class,
                () -> service.cancelar(3L, 9L, false)
        );

        assertEquals(404, erro.getStatusCode().value());
        assertEquals("CONFIRMADO", agenda.getStatus());
    }

    @Test
    void rejeitaCancelarReservaPassada() {
        TestDrive agenda = new TestDrive(
                carro,
                cliente,
                inicio.minusDays(10),
                "",
                inicio.minusDays(11)
        );

        when(agendas.bloquear(3L))
                .thenReturn(Optional.of(agenda));

        assertThrows(
                ResponseStatusException.class,
                () -> service.cancelar(3L, 2L, false)
        );
    }

    @Test
    void disponibilidadeConsideraSobreposicaoDeQuinzeMinutos() {
        when(carros.findById(1L))
                .thenReturn(Optional.of(carro));

        when(agendas.ocupados(anyLong(), any(), any()))
                .thenReturn(List.of(inicio.plusMinutes(15)));

        var livres = service.disponiveis(
                1L, inicio.toLocalDate()
        );

        assertFalse(livres.contains(inicio));
        assertFalse(livres.contains(inicio.plusMinutes(30)));
        assertTrue(livres.contains(inicio.plusHours(1)));
    }
}