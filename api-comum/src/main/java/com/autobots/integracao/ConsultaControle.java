package com.autobots.integracao;

import java.time.LocalDate;
import java.util.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import tools.jackson.databind.JsonNode;

public abstract class ConsultaControle {
    private final AutomanagerCliente origem;
    protected final String recurso;
    protected ConsultaControle(AutomanagerCliente origem,String recurso){this.origem=origem;this.recurso=recurso;}
    @GetMapping(produces="application/hal+json")
    public ResponseEntity<Map<String,Object>> consultar(@PathVariable long empresaId,@RequestParam Map<String,String> filtros,@AuthenticationPrincipal Jwt jwt) {
        if(empresaId<1)throw erro("empresaId deve ser positivo");
        Set<String> permitidos=recurso.equals("vendas")?Set.of("pagina","tamanho","inicio","fim"):Set.of("pagina","tamanho");
        if(!permitidos.containsAll(filtros.keySet()))throw erro("Filtro desconhecido");
        int pagina=numero(filtros.getOrDefault("pagina","0")),tamanho=numero(filtros.getOrDefault("tamanho","50"));
        if(pagina<0 || tamanho<1 || tamanho>100)throw erro("Pagina deve ser >=0 e tamanho entre 1 e 100");
        String query="?pagina="+pagina+"&tamanho="+tamanho;
        if(recurso.equals("vendas")){
            LocalDate inicio,fim;
            try{inicio=LocalDate.parse(filtros.get("inicio"));fim=LocalDate.parse(filtros.get("fim"));}catch(RuntimeException e){throw erro("Informe inicio e fim em yyyy-MM-dd");}
            if(inicio.isAfter(fim))throw erro("Inicio posterior ao fim");
            query+="&inicio="+inicio+"&fim="+fim;
        }
        JsonNode snapshot=origem.relatorio("/integracao/empresas/"+empresaId+"/"+recurso+query,jwt.getTokenValue());
        if(!snapshot.path("itens").isArray() || snapshot.path("empresa").path("id").asLong()!=empresaId || !snapshot.path("recurso").asText().equals(recurso))
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY,"Contrato de dados invalido na origem");
        Map<String,Object> resposta=new LinkedHashMap<>();
        for(String field:List.of("empresa","consultadoEm","pagina","tamanho","total","totalPaginas","inicio","fim","referenciaValores"))if(snapshot.has(field))resposta.put(field,snapshot.get(field));
        resposta.put("recurso",recurso);resposta.put("_embedded",Map.of(recurso,snapshot.get("itens")));
        var builder=ServletUriComponentsBuilder.fromCurrentRequest();
        Map<String,Object> links=new LinkedHashMap<>();links.put("self",Map.of("href",builder.build().toUriString()));
        links.put("inicio",Map.of("href",ServletUriComponentsBuilder.fromCurrentContextPath().path("/").build().toUriString()));
        if(pagina>0)links.put("prev",Map.of("href",builder.cloneBuilder().replaceQueryParam("pagina",pagina-1).build().toUriString()));
        if(((long)pagina+1)<snapshot.path("totalPaginas").asLong())links.put("next",Map.of("href",builder.cloneBuilder().replaceQueryParam("pagina",pagina+1).build().toUriString()));
        resposta.put("_links",links);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(resposta);
    }
    private static int numero(String s){try{return Integer.parseInt(s);}catch(NumberFormatException e){throw erro("Paginacao deve usar numeros inteiros");}}
    private static ResponseStatusException erro(String msg){return new ResponseStatusException(HttpStatus.BAD_REQUEST,msg);}
}
