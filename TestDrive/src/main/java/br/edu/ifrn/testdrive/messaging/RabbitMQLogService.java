package br.edu.ifrn.testdrive.messaging;

import br.edu.ifrn.testdrive.dto.LogMensagemDTO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Service;

@Service
public class RabbitMQLogService {

    @Value("${app.auditoria.fila:maria.auditoria}")
    private String fila;

    private final RabbitTemplate rabbit;
    private final ObjectMapper mapper;

    public RabbitMQLogService(
            RabbitTemplate rabbit,
            ObjectMapper mapper
    ) {
        this.rabbit = rabbit;
        this.mapper = mapper;
    }

    public void enviarLog(LogMensagemDTO evento) {
        try {
            rabbit.convertAndSend(
                    "",
                    fila,
                    mapper.writeValueAsString(evento)
            );
        } catch (JsonProcessingException erro) {
            throw new IllegalStateException(
                    "Não foi possível serializar a auditoria.",
                    erro
            );
        }
    }

    @Configuration(proxyBeanMethods = false)
    static class ConfiguracaoFila {

        @Bean
        Queue filaAuditoriaTestDrive(
                @Value("${app.auditoria.fila:maria.auditoria}")
                String nome
        ) {
            return new Queue(nome, true);
        }
    }
}