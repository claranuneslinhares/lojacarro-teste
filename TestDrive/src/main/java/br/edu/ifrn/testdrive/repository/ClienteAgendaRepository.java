package br.edu.ifrn.testdrive.repository;

import br.edu.ifrn.testdrive.model.ClienteAgenda;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClienteAgendaRepository
        extends JpaRepository<ClienteAgenda, Long> {
}