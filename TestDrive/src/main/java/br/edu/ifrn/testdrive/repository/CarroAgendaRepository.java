package br.edu.ifrn.testdrive.repository;

import br.edu.ifrn.testdrive.model.CarroAgenda;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CarroAgendaRepository
        extends JpaRepository<CarroAgenda, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CarroAgenda c where c.id = :id")
    Optional<CarroAgenda> bloquear(@Param("id") Long id);
}