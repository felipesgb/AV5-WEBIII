package com.autobots.automanager.seguranca;

import java.util.Map;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/auth")
public class AutenticacaoControle {
    private final AutenticacaoServico servico;
    public AutenticacaoControle(AutenticacaoServico servico) { this.servico=servico; }
    public record Login(@NotBlank @Size(max=100) String nomeUsuario, @NotBlank @Size(max=1024) String senha) {}
    @PostMapping("/login")
    public ResponseEntity<Map<String,Object>> entrar(@Valid @RequestBody Login login) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("Pragma","no-cache").body(servico.entrar(login.nomeUsuario(),login.senha()));
    }
    @GetMapping("/me")
    public Identidade atual(Authentication a) { return (Identidade)a.getPrincipal(); }
}
