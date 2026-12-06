package com.autobots.automanager.seguranca;

import java.util.Set;
import com.autobots.automanager.base.PerfilUsuario;

public record Identidade(Long usuarioId, Long credencialId, String nomeUsuario, Set<PerfilUsuario> perfis) {
    public Identidade { perfis = Set.copyOf(perfis); }
}
