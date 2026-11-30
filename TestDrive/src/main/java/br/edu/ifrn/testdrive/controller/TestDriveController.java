package br.edu.ifrn.testdrive.controller;

import br.edu.ifrn.testdrive.dto.*;
import br.edu.ifrn.testdrive.services.TestDriveService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.*;
import java.util.List;

@RestController
@RequestMapping("/testdrive")
public class TestDriveController {

    private final TestDriveService service;

    public TestDriveController(TestDriveService service) {
        this.service = service;
    }

    @GetMapping("/disponiveis")
    public List<LocalDateTime> disponiveis(
            @RequestParam Long carroId,
            @RequestParam
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate data
    ) {
        return service.disponiveis(carroId, data);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TestDriveResponse cadastrar(
            @Valid @RequestBody TestDriveDTO pedido,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.cadastrar(
                pedido,
                Long.valueOf(jwt.getSubject())
        );
    }

    @GetMapping("/meus")
    public List<TestDriveResponse> meus(
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.meus(Long.valueOf(jwt.getSubject()));
    }

    @GetMapping("/gestao")
    public List<TestDriveResponse> todos(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate data,
            @RequestParam(required = false) Long carroId
    ) {
        return service.todos(data, carroId);
    }

    @PatchMapping("/{id}/cancelar")
    public TestDriveResponse cancelar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        boolean gerente =
                "GERENTE".equals(jwt.getClaimAsString("papel"));

        return service.cancelar(
                id,
                Long.valueOf(jwt.getSubject()),
                gerente
        );
    }

    @PatchMapping("/{id}/realizar")
    public TestDriveResponse realizar(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt
    ) {
        return service.realizar(
                id,
                Long.valueOf(jwt.getSubject())
        );
    }
}