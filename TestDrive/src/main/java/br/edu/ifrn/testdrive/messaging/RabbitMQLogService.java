package br.edu.ifrn.testdrive.messaging;

import br.edu.ifrn.testdrive.dto.LogMensagemDTO;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@Service
public class RabbitMQLogService {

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
                    "dupla_maria_lucas",
                    mapper.writeValueAsString(evento)
            );
        } catch (JsonProcessingException erro) {
            throw new IllegalStateException(
                    "Não foi possível serializar a auditoria.",
                    erro
            );
        }
    }
}