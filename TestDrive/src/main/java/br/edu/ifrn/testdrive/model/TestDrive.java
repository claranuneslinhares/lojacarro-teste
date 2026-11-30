package br.edu.ifrn.testdrive.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "test_drive",
        indexes = @Index(
                name = "idx_testdrive_horario",
                columnList = "carro_id,status,data_hora"
        )
)
public class TestDrive {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "carro_id", nullable = false)
    private CarroAgenda carro;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "usuario_id", nullable = false)
    private ClienteAgenda cliente;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    private LocalDateTime criadoEm;

    @Column(length = 500)
    private String observacoes;

    @Column(nullable = false)
    private String status;

    protected TestDrive() {
    }

    public TestDrive(
            CarroAgenda carro,
            ClienteAgenda cliente,
            LocalDateTime dataHora,
            String observacoes,
            LocalDateTime criadoEm
    ) {
        this.carro = carro;
        this.cliente = cliente;
        this.dataHora = dataHora;
        this.observacoes = observacoes;
        this.criadoEm = criadoEm;
        this.status = "CONFIRMADO";
    }

    public void cancelar() {
        status = "CANCELADO";
    }

    public void realizar() {
        status = "REALIZADO";
    }

    public boolean ativo() {
        return "CONFIRMADO".equals(status)
                || "AGENDADO".equals(status);
    }

    public Long getId() {
        return id;
    }

    public CarroAgenda getCarro() {
        return carro;
    }

    public ClienteAgenda getCliente() {
        return cliente;
    }

    public LocalDateTime getDataHora() {
        return dataHora;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public String getObservacoes() {
        return observacoes;
    }

    public String getStatus() {
        return status;
    }
}