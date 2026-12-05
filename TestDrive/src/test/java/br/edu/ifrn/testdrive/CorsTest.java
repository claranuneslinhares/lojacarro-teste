package br.edu.ifrn.testdrive;

import br.edu.ifrn.testdrive.controller.TestDriveController;
import br.edu.ifrn.testdrive.config.SecurityConfig;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(
        controllers = TestDriveController.class,
        properties = {
                "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
                "app.cors.allowed-origins=http://localhost:4200,https://front.exemplo.com"
        }
)
@Import(SecurityConfig.class)
class CorsTest {

    @Autowired
    MockMvc mvc;

    @MockitoBean
    br.edu.ifrn.testdrive.services.TestDriveService agenda;

    @Test
    void permitePreflightDaOrigemConfiguradaSemToken() throws Exception {
        mvc.perform(options("/testdrive/1/cancelar")
                        .header("Origin", "https://front.exemplo.com")
                        .header("Access-Control-Request-Method", "PATCH")
                        .header(
                                "Access-Control-Request-Headers",
                                "authorization,content-type"
                        ))
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Access-Control-Allow-Origin",
                        "https://front.exemplo.com"
                ));
    }

    @Test
    void recusaOrigemNaoConfigurada() throws Exception {
        mvc.perform(options("/testdrive/1/cancelar")
                        .header("Origin", "https://outro.exemplo.com")
                        .header("Access-Control-Request-Method", "PATCH"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(
                        "Access-Control-Allow-Origin"
                ));
    }
}