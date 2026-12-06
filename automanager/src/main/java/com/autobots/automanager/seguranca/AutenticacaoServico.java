package com.autobots.automanager.seguranca;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import jakarta.persistence.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import com.autobots.automanager.base.*;

@Service
public class AutenticacaoServico {
    @PersistenceContext private EntityManager em;
    private final JwtEncoder encoder;
    private final String emissor;
    private final long duracao;
    private final String hashFalso = Senhas.hash(UUID.randomUUID().toString());
    private static final Set<PerfilUsuario> AUTORIZADOS = Set.of(PerfilUsuario.ADMINISTRADOR, PerfilUsuario.GERENTE, PerfilUsuario.VENDEDOR, PerfilUsuario.CLIENTE);
    public AutenticacaoServico(JwtEncoder encoder, @Value("${autobots.jwt.emissor:autobots-av4}") String emissor,
                              @Value("${autobots.jwt.duracao-segundos:900}") long duracao) {
        if (duracao < 30 || duracao > 86400) throw new IllegalArgumentException("Duracao JWT deve ficar entre 30 e 86400 segundos");
        this.encoder=encoder; this.emissor=emissor; this.duracao=duracao;
    }
    @Transactional
    public Map<String,Object> entrar(String nome, String senha) {
        var lista = em.createQuery("select c from CredencialUsuarioSenha c join fetch c.usuario where c.nomeUsuario=:nome", CredencialUsuarioSenha.class).setParameter("nome",nome).getResultList();
        var c = lista.isEmpty() ? null : lista.get(0);
        boolean senhaCorreta = Senhas.verificar(senha, c == null ? hashFalso : c.getSenha());
        if (!senhaCorreta || c == null || Boolean.TRUE.equals(c.getInativo()) || c.getUsuario().getPerfis().stream().noneMatch(AUTORIZADOS::contains))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,"Usuario ou senha invalidos");
        c.setUltimoAcesso(LocalDate.now(ZoneOffset.UTC));
        em.flush();
        Instant agora = Instant.now();
        var claims = JwtClaimsSet.builder().issuer(emissor).audience(List.of("autobots-api"))
            .subject(c.getId().toString()).issuedAt(agora).expiresAt(agora.plusSeconds(duracao)).id(UUID.randomUUID().toString())
            .claim("usuarioId", c.getUsuario().getId()).claim("nomeUsuario",c.getNomeUsuario())
            .claim("perfis",c.getUsuario().getPerfis().stream().filter(AUTORIZADOS::contains).map(Enum::name).sorted().toList())
            .claim("estado",estado(c)).build();
        String token = encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).type("JWT").build(),claims)).getTokenValue();
        return Map.of("token",token,"tipo","Bearer","expiraEm",duracao,"usuarioId",c.getUsuario().getId());
    }
    @Transactional(readOnly=true)
    public AbstractAuthenticationToken validarToken(Jwt jwt) {
        try {
            CredencialUsuarioSenha c=em.find(CredencialUsuarioSenha.class,Long.valueOf(jwt.getSubject()));
            if (c==null || Boolean.TRUE.equals(c.getInativo()) || !Objects.equals(estado(c),jwt.getClaimAsString("estado")))
                throw new InvalidBearerTokenException("Credencial alterada, removida ou inativa");
            var perfis=c.getUsuario().getPerfis().stream().filter(AUTORIZADOS::contains).collect(java.util.stream.Collectors.toSet());
            if(perfis.isEmpty()) throw new InvalidBearerTokenException("Usuario sem perfil de acesso");
            var principal=new Identidade(c.getUsuario().getId(),c.getId(),c.getNomeUsuario(),perfis);
            return UsernamePasswordAuthenticationToken.authenticated(principal,null,perfis.stream().map(p->new SimpleGrantedAuthority("ROLE_"+p.name())).toList());
        } catch(OAuth2AuthenticationException e) { throw e; }
        catch(IllegalArgumentException e) { throw new InvalidBearerTokenException("Identidade invalida"); }
    }
    private String estado(CredencialUsuarioSenha c) {
        var u=c.getUsuario();
        String dados=String.join("|",c.getId().toString(),c.getNomeUsuario(),c.getSenha(),u.getId().toString(),
            u.getPerfis().stream().map(Enum::name).sorted().collect(java.util.stream.Collectors.joining(",")),u.getEmpresa().getId().toString(),
            Long.toString(u.getVersao()),Long.toString(c.getVersao()));
        try { return Base64.getEncoder().encodeToString(MessageDigest.getInstance("SHA-256").digest(dados.getBytes(StandardCharsets.UTF_8))); }
        catch(java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}
