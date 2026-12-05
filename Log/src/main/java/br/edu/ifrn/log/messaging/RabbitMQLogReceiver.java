package br.edu.ifrn.log.messaging;

import br.edu.ifrn.log.dto.LogMensagemDTO;
import br.edu.ifrn.log.services.LogService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

@Component
public class RabbitMQLogReceiver {

    private final LogService logs;
    private final ObjectMapper mapper;

    public RabbitMQLogReceiver(
            LogService logs,
            ObjectMapper mapper
    ) {
        this.logs = logs;
        this.mapper = mapper;
    }

    @RabbitListener(
            queuesToDeclare = @Queue(
                    value = "${app.auditoria.fila:maria.auditoria}",
                    durable = "true"
            )
    )
    public void receber(String json) throws Exception {
        LogMensagemDTO mensagem =
                mapper.readValue(json, LogMensagemDTO.class);

        if (mensagem.getNomeUsuario() == null
                && mensagem.getUsuarioId() != null) {
            mensagem.setNomeUsuario(
                    "Usuário ID " + mensagem.getUsuarioId()
            );
        }

        logs.registrar(mensagem);
    }
}