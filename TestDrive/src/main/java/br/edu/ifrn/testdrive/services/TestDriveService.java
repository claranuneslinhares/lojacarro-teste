package br.edu.ifrn.testdrive.services;

import br.edu.ifrn.testdrive.dto.*;
import br.edu.ifrn.testdrive.model.*;
import br.edu.ifrn.testdrive.repository.*;
import br.edu.ifrn.testdrive.messaging.RabbitMQLogService;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import org.springframework.transaction.support.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.*;
import java.util.*;

@Service
@Transactional(readOnly = true)
public class TestDriveService {

    private static final Logger log =
            LoggerFactory.getLogger(TestDriveService.class);

    private final TestDriveRepository agendas;
    private final CarroAgendaRepository carros;
    private final ClienteAgendaRepository clientes;
    private final RabbitMQLogService auditoria;
    private final Clock clock;
    private final LocalTime abertura;
    private final LocalTime fechamento;

    public TestDriveService(
            TestDriveRepository agendas,
            CarroAgendaRepository carros,
            ClienteAgendaRepository clientes,
            RabbitMQLogService auditoria,
            Clock clock,
            @Value("${agenda.abertura:08:00}") String abertura,
            @Value("${agenda.fechamento:18:00}") String fechamento
    ) {
        this.agendas = agendas;
        this.carros = carros;
        this.clientes = clientes;
        this.auditoria = auditoria;
        this.clock = clock;
        this.abertura = LocalTime.parse(abertura);
        this.fechamento = LocalTime.parse(fechamento);

        if (!this.abertura.isBefore(this.fechamento)) {
            throw new IllegalArgumentException(
                    "O fechamento deve ser após a abertura."
            );
        }
    }

    public List<LocalDateTime> disponiveis(
            Long carroId,
            LocalDate data
    ) {
        CarroAgenda carro = carros.findById(carroId)
                .orElseThrow(this::carroAusente);

        verificarDisponivel(carro);

        LocalDateTime agora = LocalDateTime.now(clock);

        if (data.isBefore(agora.toLocalDate())) {
            throw erro(
                    HttpStatus.BAD_REQUEST,
                    "Escolha uma data atual ou futura."
            );
        }

        LocalDateTime inicio = data.atTime(abertura);
        LocalDateTime fim = data.atTime(fechamento);

        List<LocalDateTime> ocupados = agendas.ocupados(
                carroId,
                inicio.minusMinutes(30),
                fim
        );

        List<LocalDateTime> livres = new ArrayList<>();

        for (
                LocalDateTime horario = inicio;
                !horario.plusMinutes(30).isAfter(fim);
                horario = horario.plusMinutes(30)
        ) {
            LocalDateTime candidato = horario;

            if (candidato.isAfter(agora)
                    && ocupados.stream().noneMatch(
                    reservado -> cruza(reservado, candidato))) {
                livres.add(candidato);
            }
        }

        return livres;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TestDriveResponse cadastrar(
            TestDriveDTO pedido,
            Long usuarioId
    ) {
        ClienteAgenda cliente = clientes.findById(usuarioId)
                .orElseThrow(() -> erro(
                        HttpStatus.UNAUTHORIZED,
                        "Usuário não encontrado."
                ));

        if (!"CLIENTE".equalsIgnoreCase(cliente.getPapel())) {
            throw erro(
                    HttpStatus.FORBIDDEN,
                    "O agendamento é realizado pelo perfil CLIENTE."
            );
        }

        CarroAgenda carro = carros.bloquear(pedido.carroId())
                .orElseThrow(this::carroAusente);

        verificarDisponivel(carro);
        validarHorario(pedido.dataHora());

        List<LocalDateTime> conflitos = agendas.ocupados(
                carro.getId(),
                pedido.dataHora().minusMinutes(30),
                pedido.dataHora().plusMinutes(30)
        );

        if (!conflitos.isEmpty()) {
            throw erro(
                    HttpStatus.CONFLICT,
                    "Este veículo já está reservado nesse horário."
            );
        }

        TestDrive agenda = agendas.saveAndFlush(new TestDrive(
                carro,
                cliente,
                pedido.dataHora(),
                pedido.observacoes(),
                LocalDateTime.now(clock)
        ));

        auditar("CADASTRO", agenda, usuarioId);
        return TestDriveResponse.de(agenda);
    }

    public List<TestDriveResponse> meus(Long usuarioId) {
        return agendas.findByClienteIdOrderByDataHoraDesc(usuarioId)
                .stream()
                .map(TestDriveResponse::de)
                .toList();
    }

    public List<TestDriveResponse> todos(
            LocalDate data,
            Long carroId
    ) {
        return agendas.consultar(
                        data == null ? null : data.atStartOfDay(),
                        data == null
                                ? null
                                : data.plusDays(1).atStartOfDay(),
                        carroId
                )
                .stream()
                .map(TestDriveResponse::de)
                .toList();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TestDriveResponse cancelar(
            Long id,
            Long usuarioId,
            boolean administrador
    ) {
        TestDrive agenda = localizar(id);

        if (!administrador
                && !agenda.getCliente().getId().equals(usuarioId)) {
            throw erro(
                    HttpStatus.NOT_FOUND,
                    "Agendamento não encontrado."
            );
        }

        if (!agenda.ativo()
                || !agenda.getDataHora()
                .isAfter(LocalDateTime.now(clock))) {
            throw erro(
                    HttpStatus.CONFLICT,
                    "Somente reservas ativas e futuras podem ser canceladas."
            );
        }

        agenda.cancelar();
        auditar("CANCELAMENTO", agenda, usuarioId);

        return TestDriveResponse.de(agenda);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public TestDriveResponse realizar(Long id, Long usuarioId) {
        TestDrive agenda = localizar(id);

        if (!agenda.ativo()
                || agenda.getDataHora().plusMinutes(30)
                .isAfter(LocalDateTime.now(clock))) {
            throw erro(
                    HttpStatus.CONFLICT,
                    "Aguarde o término de uma reserva ativa para concluí-la."
            );
        }

        agenda.realizar();
        auditar("REALIZADO", agenda, usuarioId);

        return TestDriveResponse.de(agenda);
    }

    private TestDrive localizar(Long id) {
        return agendas.bloquear(id)
                .orElseThrow(() -> erro(
                        HttpStatus.NOT_FOUND,
                        "Agendamento não encontrado."
                ));
    }

    private void validarHorario(LocalDateTime inicio) {
        if (inicio == null
                || !inicio.isAfter(LocalDateTime.now(clock))) {
            throw erro(
                    HttpStatus.BAD_REQUEST,
                    "A data e a hora devem ser futuras."
            );
        }

        LocalDateTime primeiro =
                inicio.toLocalDate().atTime(abertura);

        LocalDateTime ultimo =
                inicio.toLocalDate().atTime(fechamento);

        if (inicio.isBefore(primeiro)
                || inicio.plusMinutes(30).isAfter(ultimo)) {
            throw erro(
                    HttpStatus.BAD_REQUEST,
                    "Horário fora do expediente."
            );
        }
    }

    private void verificarDisponivel(CarroAgenda carro) {
        if (!"DISPONIVEL".equals(carro.getSituacao())) {
            throw erro(
                    HttpStatus.CONFLICT,
                    "Veículo vendido ou inativo."
            );
        }
    }

    private boolean cruza(
            LocalDateTime reservado,
            LocalDateTime candidato
    ) {
        return reservado.isBefore(candidato.plusMinutes(30))
                && reservado.plusMinutes(30).isAfter(candidato);
    }

    private void auditar(
            String operacao,
            TestDrive agenda,
            Long usuarioId
    ) {
        LogMensagemDTO evento = new LogMensagemDTO(
                "TESTDRIVE",
                operacao,
                "TestDrive",
                agenda.getId(),
                usuarioId,
                LocalDateTime.now(clock).toString(),
                operacao + " de test drive",
                Map.of(
                        "carroId", agenda.getCarro().getId(),
                        "dataHora", agenda.getDataHora().toString(),
                        "status", agenda.getStatus()
                )
        );

        TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        try {
                            auditoria.enviarLog(evento);
                        } catch (RuntimeException falha) {
                            log.error(
                                    "Falha na auditoria do agendamento {}",
                                    agenda.getId(),
                                    falha
                            );
                        }
                    }
                }
        );
    }

    private ResponseStatusException carroAusente() {
        return erro(
                HttpStatus.NOT_FOUND,
                "Veículo não encontrado."
        );
    }

    private ResponseStatusException erro(
            HttpStatus status,
            String mensagem
    ) {
        return new ResponseStatusException(status, mensagem);
    }
}