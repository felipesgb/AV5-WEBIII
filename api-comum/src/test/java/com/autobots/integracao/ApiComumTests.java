package com.autobots.integracao;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.*;
import javax.crypto.spec.SecretKeySpec;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.SpringBootConfiguration;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes=ApiComumTests.App.class,properties={"autobots.jwt.segredo=MTIzNDU2Nzg5MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTI=","autobots.recurso=clientes","autobots.timeout-ms=1000"})
@AutoConfigureMockMvc
class ApiComumTests {
    @SpringBootConfiguration @EnableAutoConfiguration @Import({SegurancaIntegracao.class,Clientes.class}) static class App {}
    @RestController @RequestMapping("/empresas/{empresaId}/clientes") static class Clientes extends ConsultaControle { Clientes(AutomanagerCliente c){super(c,"clientes");} }
    @Autowired MockMvc mvc;
    static final AtomicInteger identityStatus=new AtomicInteger(200),reportStatus=new AtomicInteger(200),delay=new AtomicInteger();
    static final AtomicReference<String> role=new AtomicReference<>("ADMINISTRADOR"),lastAuthorization=new AtomicReference<>(),lastQuery=new AtomicReference<>();
    static final AtomicBoolean invalidBody=new AtomicBoolean();
    static final HttpServer server;
    static {
        try{
            server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
            server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r->{var t=new Thread(r);t.setDaemon(true);return t;}));
            server.createContext("/",e->{
                try{
                    if(delay.get()>0)Thread.sleep(delay.get());
                    String path=e.getRequestURI().getPath();boolean identity=path.equals("/auth/me");
                    lastAuthorization.set(e.getRequestHeaders().getFirst("Authorization"));
                    if(!identity)lastQuery.set(e.getRequestURI().getRawQuery());
                    int status=identity?identityStatus.get():reportStatus.get();
                    String body=path.equals("/health")?"{\"status\":\"ok\"}":identity?"{\"usuarioId\":1,\"perfis\":[\""+role.get()+"\"]}":
                        invalidBody.get()?"invalid-json":"{\"empresa\":{\"id\":1},\"recurso\":\"clientes\",\"consultadoEm\":\"2026-12-06T00:00:00Z\",\"pagina\":0,\"tamanho\":1,\"total\":2,\"totalPaginas\":2,\"itens\":[{\"id\":7,\"nome\":\"Ana\"}]}";
                    byte[] bytes=body.getBytes(StandardCharsets.UTF_8);e.getResponseHeaders().set("Content-Type","application/json");e.sendResponseHeaders(status,bytes.length);e.getResponseBody().write(bytes);
                }catch(Exception ignored){}finally{e.close();}
            });server.start();
        }catch(java.io.IOException e){throw new ExceptionInInitializerError(e);}
    }
    @DynamicPropertySource static void props(DynamicPropertyRegistry r){r.add("autobots.origem",()->"http://127.0.0.1:"+server.getAddress().getPort());}
    @BeforeEach void reset(){identityStatus.set(200);reportStatus.set(200);delay.set(0);role.set("ADMINISTRADOR");invalidBody.set(false);}
    @AfterAll static void stop(){server.stop(0);}
    String token(String caso){
        var claims=new HashMap<String,Object>();claims.put("iss",caso.equals("emissor")?"outro":"autobots-av4");claims.put("aud",List.of(caso.equals("publico")?"outro":"autobots-api"));claims.put("sub","1");claims.put("iat",Instant.now().minusSeconds(10));
        if(!caso.equals("sem-expiracao"))claims.put("exp",caso.equals("expirado")?Instant.now().minusSeconds(5):Instant.now().plusSeconds(300));
        var key=new SecretKeySpec("12345678901234567890123456789012".getBytes(StandardCharsets.US_ASCII),"HmacSHA256");
        return new NimbusJwtEncoder(new ImmutableSecret<>(key)).encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),JwtClaimsSet.builder().claims(c->c.putAll(claims)).build())).getTokenValue();
    }
    @Test void semJwtRecebe401()throws Exception{mvc.perform(get("/empresas/1/clientes")).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate","Bearer"));}
    @ParameterizedTest @ValueSource(strings={"expirado","emissor","publico","sem-expiracao"}) void validaAssinaturaEClaims(String caso)throws Exception{mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(caso))).andExpect(status().isUnauthorized());}
    @Test void jwtAdulteradoNaoPassa()throws Exception{String t=token("");String[] p=t.split("\\.");mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+p[0]+"."+p[1]+".AAAA")).andExpect(status().isUnauthorized());}
    @Test void consultaEncaminhaJwtEDevolvePaginacaoHalSemOrigemInterna()throws Exception{String jwt=token("");mvc.perform(get("/empresas/1/clientes?pagina=0&tamanho=1").header("Authorization","Bearer "+jwt)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andExpect(jsonPath("$._embedded.clientes[0].nome").value("Ana")).andExpect(jsonPath("$._links.next.href").value("http://localhost/empresas/1/clientes?tamanho=1&pagina=1"));assertThat(lastAuthorization.get()).isEqualTo("Bearer "+jwt);assertThat(lastQuery.get()).isEqualTo("pagina=0&tamanho=1");}
    @Test void tokenRevogadoNaOrigemFalhaMesmoComAssinaturaLocalValida()throws Exception{identityStatus.set(401);mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isUnauthorized());}
    @Test void perfilAtualTemPrecedenciaSobreQualquerClaim()throws Exception{role.set("CLIENTE");mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isForbidden());}
    @Test void indisponibilidadeNaValidacaoEh503NaoLiberacao()throws Exception{identityStatus.set(500);mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isServiceUnavailable());}
    @Test void timeoutEh503()throws Exception{delay.set(1500);mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isServiceUnavailable());}
    @ParameterizedTest @ValueSource(strings={"?pagina=-1","?tamanho=101","?pagina=x","?inicio=2026-01-01","?url=http://example.com","?empresaId=2"}) void filtrosNaoViraramProxyAberto(String query)throws Exception{mvc.perform(get("/empresas/1/clientes"+query).header("Authorization","Bearer "+token(""))).andExpect(status().isBadRequest());}
    @Test void fonteRejeitaOutraEmpresaSemVazamento()throws Exception{reportStatus.set(403);mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isForbidden());}
    @Test void jsonInvalidoNaOrigemEh502()throws Exception{invalidBody.set(true);mvc.perform(get("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isBadGateway());}
    @Test void servicoEhSomenteLeitura()throws Exception{mvc.perform(post("/empresas/1/clientes").header("Authorization","Bearer "+token(""))).andExpect(status().isMethodNotAllowed());}
    @Test void healthInformaApenasDisponibilidade()throws Exception{mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.servico").value("clientes-api"));}
}
