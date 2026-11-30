package br.edu.ifrn.testdrive.config;

import org.springframework.context.annotation.*;
import java.time.*;

@Configuration
public class AgendaConfig {

    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}