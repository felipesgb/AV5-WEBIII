package com.autobots.integracao;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;

@RestController
public class InfraControle {
    private final AutomanagerCliente origem;
    private final String recurso;
    public InfraControle(AutomanagerCliente origem,@Value("${autobots.recurso}") String recurso){this.origem=origem;this.recurso=recurso;}
    @GetMapping("/health") public ResponseEntity<?> health(){boolean ok=origem.saudavel();return ResponseEntity.status(ok?200:503).cacheControl(CacheControl.noStore()).body(Map.of("status",ok?"ok":"indisponivel","servico",recurso+"-api"));}
    @GetMapping("/") public ResponseEntity<?> inicio(){return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("servico",recurso+"-api","_links",Map.of("consulta",Map.of("href","/empresas/{empresaId}/"+recurso+(recurso.equals("vendas")?"{?inicio,fim,pagina,tamanho}":"{?pagina,tamanho}"),"templated",true))));}
}
