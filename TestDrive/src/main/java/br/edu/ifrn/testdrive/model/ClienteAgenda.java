package br.edu.ifrn.testdrive.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "usuario")
public class ClienteAgenda {

    @Id
    private Long id;

    private String nome;
    private String papel;

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getPapel() {
        return papel;
    }
}