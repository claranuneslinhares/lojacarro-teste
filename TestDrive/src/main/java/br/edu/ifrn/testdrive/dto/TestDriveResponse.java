package br.edu.ifrn.testdrive.dto;

import br.edu.ifrn.testdrive.model.TestDrive;
import java.time.LocalDateTime;

public record TestDriveResponse(
        Long id,
        Long carroId,
        String modelo,
        Long usuarioId,
        String cliente,
        LocalDateTime dataHora,
        LocalDateTime fim,
        LocalDateTime criadoEm,
        String status,
        String observacoes
) {
    public static TestDriveResponse de(TestDrive agenda) {
        return new TestDriveResponse(
                agenda.getId(),
                agenda.getCarro().getId(),
                agenda.getCarro().getModelo(),
                agenda.getCliente().getId(),
                agenda.getCliente().getNome(),
                agenda.getDataHora(),
                agenda.getDataHora().plusMinutes(30),
                agenda.getCriadoEm(),
                agenda.getStatus(),
                agenda.getObservacoes()
        );
    }
}