package com.autobots.funcionarios;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
@SpringBootTest(properties="autobots.jwt.segredo=MTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTI=") @AutoConfigureMockMvc
class FuncionariosApiTests {
 @Autowired MockMvc mvc;
 @Test void consultaExigeJwt()throws Exception{mvc.perform(get("/empresas/1/funcionarios")).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate","Bearer"));}
 @Test void naoCriaSessaoNemLoginPublico()throws Exception{mvc.perform(post("/auth/login").contentType("application/json").content("{}")).andExpect(status().isUnauthorized()).andExpect(cookie().doesNotExist("JSESSIONID"));}
}
