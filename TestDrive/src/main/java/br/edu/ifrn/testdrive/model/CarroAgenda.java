package br.edu.ifrn.testdrive.model;

import jakarta.persistence.*;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "carro")
public class CarroAgenda {

    @Id
    private Long id;

    private String modelo;
    private String situacao;

    public Long getId() {
        return id;
    }

    public String getModelo() {
        return modelo;
    }

    public String getSituacao() {
        return situacao;
    }
}