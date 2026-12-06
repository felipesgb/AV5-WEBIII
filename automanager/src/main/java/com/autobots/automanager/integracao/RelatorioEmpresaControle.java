package com.autobots.automanager.integracao;

import java.time.LocalDate;
import java.util.Map;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class RelatorioEmpresaControle {
    private final RelatorioEmpresaServico servico;
    public RelatorioEmpresaControle(RelatorioEmpresaServico servico){this.servico=servico;}
    @GetMapping("/integracao/empresas/{empresaId}/{recurso}")
    public ResponseEntity<Map<String,Object>> consultar(@PathVariable long empresaId,@PathVariable String recurso,
        @RequestParam(required=false) LocalDate inicio,@RequestParam(required=false) LocalDate fim,
        @RequestParam(defaultValue="0") int pagina,@RequestParam(defaultValue="50") int tamanho) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(servico.consultar(empresaId,recurso,inicio,fim,pagina,tamanho));
    }
    @GetMapping("/health")
    public Map<String,String> health(){return Map.of("status","ok","servico","automanager");}
}
