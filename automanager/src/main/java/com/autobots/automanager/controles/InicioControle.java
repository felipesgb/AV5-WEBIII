package com.autobots.automanager.controles;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

import org.springframework.hateoas.RepresentationModel;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class InicioControle {
    private final com.autobots.automanager.seguranca.Acesso acesso;
    public InicioControle(com.autobots.automanager.seguranca.Acesso acesso) { this.acesso=acesso; }
    @GetMapping("/")
    public RepresentationModel<?> inicio() {
        var inicio = new RepresentationModel<>();
        for (String rota : java.util.List.of("empresas","usuarios","veiculos","mercadorias","servicos","vendas","emails","credenciais-senha","credenciais-codigo")) {
            if(acesso.podeListar(rota)) inicio.add(org.springframework.hateoas.Link.of(org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().path("/"+rota).build().toUriString()).withRel(rota));
        }
        inicio.add(linkTo(methodOn(InicioControle.class).inicio()).withSelfRel());
        inicio.add(org.springframework.hateoas.Link.of(org.springframework.web.servlet.support.ServletUriComponentsBuilder.fromCurrentContextPath().path("/auth/me").build().toUriString()).withRel("identidade"));
        if(acesso.perfil("ADMINISTRADOR")) inicio.add(
            linkTo(methodOn(ClienteControle.class).listar()).withRel("clientes"),
            linkTo(methodOn(DocumentoControle.class).listar()).withRel("documentos"),
            linkTo(methodOn(TelefoneControle.class).listar()).withRel("telefones"),
            linkTo(methodOn(EnderecoControle.class).listar()).withRel("enderecos"));
        return inicio;
    }
}
