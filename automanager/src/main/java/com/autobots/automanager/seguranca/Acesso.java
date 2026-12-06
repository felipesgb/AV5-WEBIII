package com.autobots.automanager.seguranca;

import java.util.Set;
import java.util.Objects;
import org.springframework.stereotype.Component;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import com.autobots.automanager.base.*;

/** Autorização sobre os registros, além da proteção das URLs. Nunca confia no ID enviado pelo cliente. */
@Component
public class Acesso {
    public boolean perfil(String perfil) {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated() && a.getAuthorities().stream().anyMatch(p -> p.getAuthority().equals("ROLE_" + perfil));
    }
    public Long usuarioId() {
        var a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof Identidade i ? i.usuarioId() : null;
    }
    private boolean proprio(Usuario u) { return u != null && usuarioId() != null && Objects.equals(u.getId(), usuarioId()); }
    private boolean gerenciavel(Usuario u) {
        if (u == null || u.getPerfis() == null || u.getPerfis().isEmpty()) return false;
        Set<PerfilUsuario> permitidos = perfil("GERENTE")
            ? Set.of(PerfilUsuario.GERENTE, PerfilUsuario.VENDEDOR, PerfilUsuario.CLIENTE)
            : perfil("VENDEDOR") ? Set.of(PerfilUsuario.CLIENTE) : Set.of();
        // Todos os perfis precisam ser permitidos: CLIENTE + ADMINISTRADOR não passa por CLIENTE.
        return permitidos.containsAll(u.getPerfis());
    }
    public boolean pode(String recurso, Object e, String operacao) {
        if (perfil("ADMINISTRADOR")) return true;
        boolean leitura = operacao.equals("ler");
        if (e instanceof Usuario u) return gerenciavel(u) || (leitura && proprio(u));
        if (e instanceof Venda v) {
            if (perfil("GERENTE")) return true;
            if (perfil("VENDEDOR") && proprio(v.getFuncionario()) && (leitura || operacao.equals("criar"))) return true;
            return perfil("CLIENTE") && leitura && proprio(v.getCliente());
        }
        if (e instanceof Servico || e instanceof Mercadoria)
            return perfil("GERENTE") || (perfil("VENDEDOR") && leitura);
        Usuario dono = e instanceof Email x ? x.getUsuario()
            : e instanceof CredencialUsuarioSenha x ? x.getUsuario()
            : e instanceof CredencialCodigoBarra x ? x.getUsuario() : null;
        if (dono != null) return gerenciavel(dono) || (leitura && proprio(dono));
        return false;
    }
    public void exigir(String recurso, Object registro, String operacao) {
        if (!pode(recurso, registro, operacao)) throw new AccessDeniedException("Operacao nao autorizada para este registro");
    }
    public boolean podeListar(String recurso) {
        if (perfil("ADMINISTRADOR")) return true;
        return switch(recurso) {
            case "usuarios", "vendas", "emails", "credenciais-senha", "credenciais-codigo" -> perfil("GERENTE") || perfil("VENDEDOR") || perfil("CLIENTE");
            case "servicos", "mercadorias" -> perfil("GERENTE") || perfil("VENDEDOR");
            default -> false;
        };
    }
    public void exigirLista(String recurso) {
        if (!podeListar(recurso)) throw new AccessDeniedException("Colecao nao autorizada");
    }
    public boolean podeCriar(String recurso) {
        if(perfil("ADMINISTRADOR")) return true;
        return switch(recurso) {
            case "usuarios", "vendas", "emails", "credenciais-senha", "credenciais-codigo" -> perfil("GERENTE") || perfil("VENDEDOR");
            case "servicos", "mercadorias" -> perfil("GERENTE");
            default -> false;
        };
    }
}
