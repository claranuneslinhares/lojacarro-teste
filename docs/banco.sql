

CREATE DATABASE IF NOT EXISTS maria
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS maria_logs
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE maria;

CREATE TABLE IF NOT EXISTS usuario (
                                       id BIGINT NOT NULL AUTO_INCREMENT,
                                       nome VARCHAR(255),
    papel VARCHAR(255),
    email VARCHAR(254),
    senha_hash VARCHAR(60),

    PRIMARY KEY (id),

    CONSTRAINT uk_usuario_email
    UNIQUE (email)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS carro (
                                     id BIGINT NOT NULL AUTO_INCREMENT,
                                     marca VARCHAR(80),
    modelo VARCHAR(120),
    ano_fabricacao INT,
    ano INT,
    cor VARCHAR(50),
    quilometragem INT,
    combustivel VARCHAR(50),
    transmissao VARCHAR(50),
    preco DECIMAL(12,2),
    descricao VARCHAR(2000),
    situacao ENUM('DISPONIVEL', 'INATIVO', 'VENDIDO'),
    arquivo_foto VARCHAR(100),

    PRIMARY KEY (id)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS test_drive (
                                          id BIGINT NOT NULL AUTO_INCREMENT,
                                          carro_id BIGINT NOT NULL,
                                          usuario_id BIGINT NOT NULL,
                                          data_hora DATETIME(6) NOT NULL,
    criado_em DATETIME(6),
    observacoes VARCHAR(500),
    status VARCHAR(255) NOT NULL,

    PRIMARY KEY (id),

    INDEX idx_testdrive_horario (
                                    carro_id,
                                    status,
                                    data_hora
                                ),

    CONSTRAINT fk_testdrive_carro
    FOREIGN KEY (carro_id)
    REFERENCES carro(id)
    ON DELETE RESTRICT,

    CONSTRAINT fk_testdrive_usuario
    FOREIGN KEY (usuario_id)
    REFERENCES usuario(id)
    ON DELETE RESTRICT
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

USE maria_logs;

CREATE TABLE IF NOT EXISTS logs (
                                    id BIGINT NOT NULL AUTO_INCREMENT,
                                    usuario_id BIGINT,
                                    nome VARCHAR(255),
    `timestamp` DATETIME(6),
    data DATE,
    acao VARCHAR(255),
    modulo VARCHAR(255),
    operacao VARCHAR(255),
    entidade VARCHAR(255),
    entidade_id BIGINT,
    descricao VARCHAR(1000),
    dados LONGTEXT,

    PRIMARY KEY (id)
    ) ENGINE=InnoDB
    DEFAULT CHARSET=utf8mb4
    COLLATE=utf8mb4_unicode_ci;

-- Não existe chave estrangeira entre maria_logs.logs e maria.usuario.
-- A auditoria preserva identificadores e dados históricos recebidos por mensagem.