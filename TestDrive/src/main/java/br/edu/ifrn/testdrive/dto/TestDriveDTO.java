package br.edu.ifrn.testdrive.dto;

import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

public record TestDriveDTO(
        @NotNull @Positive Long carroId,
        @NotNull LocalDateTime dataHora,
        @Size(max = 500) String observacoes
) {
}