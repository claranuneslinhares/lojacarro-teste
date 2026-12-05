package br.edu.ifrn.log;

import br.edu.ifrn.log.messaging.RabbitMQLogReceiver;
import br.edu.ifrn.log.repository.LogRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:LogApplicationTests;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.rabbitmq.listener.simple.auto-startup=false",
        "spring.rabbitmq.dynamic=false"
})
class LogApplicationTests {

    @Autowired
    RabbitMQLogReceiver receptor;

    @Autowired
    LogRepository repositorio;

    @Test
    void contextLoads() {
    }

    @Test
    void mensagemJsonViraRegistroNoBancoDeTeste() throws Exception {
        repositorio.deleteAll();

        receptor.receber("""
                {
                  "modulo": "TESTDRIVE",
                  "operacao": "CANCELADO",
                  "entidade": "TestDrive",
                  "entidadeId": 10,
                  "usuarioId": 2,
                  "dataHora": "2026-12-05T10:00:00",
                  "descricao": "Cancelamento de teste"
                }
                """);

        var registros = repositorio.findAll();

        assertEquals(1, registros.size());
        assertEquals(
                "CANCELADO",
                registros.get(0).getOperacao()
        );
        assertEquals(
                2L,
                registros.get(0).getUsuarioId()
        );
    }
}