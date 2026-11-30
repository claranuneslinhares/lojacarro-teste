package br.edu.ifrn.testdrive.repository;

import br.edu.ifrn.testdrive.model.TestDrive;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TestDriveRepository
        extends JpaRepository<TestDrive, Long> {

    @Query("""
            select t.dataHora from TestDrive t
            where t.carro.id = :carroId
              and t.status in ('CONFIRMADO', 'AGENDADO')
              and t.dataHora > :limite
              and t.dataHora < :fim
            """)
    List<LocalDateTime> ocupados(
            @Param("carroId") Long carroId,
            @Param("limite") LocalDateTime limite,
            @Param("fim") LocalDateTime fim
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TestDrive t where t.id = :id")
    Optional<TestDrive> bloquear(@Param("id") Long id);

    List<TestDrive> findByClienteIdOrderByDataHoraDesc(Long usuarioId);

    @Query("""
            select t from TestDrive t
            where (:inicio is null or t.dataHora >= :inicio)
              and (:fim is null or t.dataHora < :fim)
              and (:carroId is null or t.carro.id = :carroId)
            order by t.dataHora desc
            """)
    List<TestDrive> consultar(
            @Param("inicio") LocalDateTime inicio,
            @Param("fim") LocalDateTime fim,
            @Param("carroId") Long carroId
    );
}