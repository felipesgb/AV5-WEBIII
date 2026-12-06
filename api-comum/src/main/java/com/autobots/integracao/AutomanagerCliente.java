package com.autobots.integracao;

import java.net.*;
import java.net.http.*;
import java.time.Duration;
import java.io.IOException;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;

/** Somente HTTP entre processos. Não há dependência JPA nem acesso ao banco nas APIs. */
@Component
public class AutomanagerCliente {
    private final URI base;
    private final HttpClient http;
    private final ObjectMapper json;
    private final Duration timeout;
    public AutomanagerCliente(@Value("${autobots.origem:http://localhost:8080}") String origem,
        @Value("${autobots.timeout-ms:3000}") int timeoutMs,ObjectMapper json) {
        base=URI.create(origem);
        if(!java.util.Set.of("http","https").contains(base.getScheme()) || base.getHost()==null || base.getUserInfo()!=null || base.getQuery()!=null || base.getFragment()!=null || !(base.getPath().isEmpty() || base.getPath().equals("/")))
            throw new IllegalArgumentException("AUTOMANAGER_URL deve ser uma origem HTTP/HTTPS, sem caminho ou credenciais");
        if(timeoutMs<100 || timeoutMs>30000)throw new IllegalArgumentException("Timeout deve ficar entre 100 e 30000 ms");
        timeout=Duration.ofMillis(timeoutMs);this.json=json;
        http=HttpClient.newBuilder().connectTimeout(timeout).followRedirects(HttpClient.Redirect.NEVER).build();
    }
    public JsonNode identidade(String jwt){return get("/auth/me",jwt);}
    public JsonNode relatorio(String caminho,String jwt){return get(caminho,jwt);}
    public boolean saudavel(){try{return get("/health",null).path("status").asText().equals("ok");}catch(ResponseStatusException e){return false;}}
    private JsonNode get(String path,String token) {
        var builder=HttpRequest.newBuilder(base.resolve(path)).timeout(timeout).header("Accept","application/json").GET();
        if(token!=null)builder.header("Authorization","Bearer "+token);
        try {
            var r=http.send(builder.build(),HttpResponse.BodyHandlers.ofString());
            if(r.statusCode()==401)throw falha(401,"Token invalido, expirado ou revogado");
            if(r.statusCode()==403)throw falha(403,"Consulta nao autorizada para esta empresa");
            if(r.statusCode()==404)throw falha(404,"Empresa ou recurso nao encontrado");
            if(r.statusCode()==400)throw falha(400,"Filtros invalidos na consulta");
            if(r.statusCode()!=200)throw falha(502,"AutoManager retornou uma resposta indisponivel ou inesperada");
            try {var body=json.readTree(r.body());if(body==null || !body.isObject())throw new IllegalArgumentException();return body;}
            catch(RuntimeException e){throw falha(502,"Resposta invalida do AutoManager");}
        } catch(InterruptedException e){Thread.currentThread().interrupt();throw falha(503,"Consulta interrompida");}
        catch(IOException e){throw falha(503,"AutoManager temporariamente indisponivel");}
    }
    private static ResponseStatusException falha(int status,String message){return new ResponseStatusException(HttpStatus.valueOf(status),message);}
}
