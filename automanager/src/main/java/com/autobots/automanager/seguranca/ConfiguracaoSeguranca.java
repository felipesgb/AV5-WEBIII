package com.autobots.automanager.seguranca;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.SecureRandom;
import java.util.*;
import java.time.Duration;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class ConfiguracaoSeguranca {
    @Bean SecretKey chaveJwt(@Value("${autobots.jwt.segredo:}") String configurada,
                            @Value("${autobots.jwt.arquivo:./data/jwt.key}") String arquivo) throws java.io.IOException {
        String base64 = configurada;
        if (base64.isBlank()) {
            Path p = Path.of(arquivo).toAbsolutePath();
            Files.createDirectories(p.getParent());
            if (!Files.exists(p)) {
                byte[] bytes = new byte[32]; new SecureRandom().nextBytes(bytes);
                try {
                    var atributos = Files.getFileStore(p.getParent()).supportsFileAttributeView("posix")
                        ? new java.nio.file.attribute.FileAttribute<?>[] { PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")) }
                        : new java.nio.file.attribute.FileAttribute<?>[0];
                    Files.createFile(p, atributos);
                    Files.writeString(p, Base64.getEncoder().encodeToString(bytes), StandardCharsets.US_ASCII);
                } catch (FileAlreadyExistsException corrida) { /* outro processo criou a chave */ }
            }
            base64 = Files.readString(p, StandardCharsets.US_ASCII).trim();
        }
        byte[] bytes;
        try { bytes = Base64.getDecoder().decode(base64); }
        catch (IllegalArgumentException e) { throw new IllegalStateException("JWT_SECRET deve ser Base64 valido", e); }
        if (bytes.length < 32) throw new IllegalStateException("JWT_SECRET deve conter pelo menos 32 bytes aleatorios");
        return new SecretKeySpec(bytes, "HmacSHA256");
    }
    @Bean JwtEncoder codificadorJwt(SecretKey chave) { return new NimbusJwtEncoder(new ImmutableSecret<>(chave)); }
    @Bean JwtDecoder decodificadorJwt(SecretKey chave, @Value("${autobots.jwt.emissor:autobots-av4}") String emissor) {
        var d = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> contrato = jwt -> jwt.getAudience().contains("autobots-api")
            && jwt.getExpiresAt() != null && jwt.getIssuedAt() != null && jwt.getSubject() != null
            ? OAuth2TokenValidatorResult.success()
            : OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Claims obrigatorias invalidas", null));
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator(emissor), contrato));
        return d;
    }
    @Bean SecurityFilterChain cadeia(HttpSecurity http, AutenticacaoServico autenticacao) throws Exception {
        return http
            .csrf(csrf -> csrf.disable())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c -> c.disable())
            .formLogin(f -> f.disable()).httpBasic(b -> b.disable()).logout(l -> l.disable())
            .authorizeHttpRequests(a -> a
                .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/health").permitAll()
                .requestMatchers("/integracao/**").hasAnyRole("ADMINISTRADOR", "GERENTE")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/auth/login").permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET, "/servicos/**", "/mercadorias/**").hasAnyRole("ADMINISTRADOR", "GERENTE", "VENDEDOR")
                .requestMatchers("/servicos/**", "/mercadorias/**").hasAnyRole("ADMINISTRADOR", "GERENTE")
                .requestMatchers(org.springframework.http.HttpMethod.POST, "/vendas/**", "/usuarios/**", "/emails/**", "/credenciais-senha/**", "/credenciais-codigo/**").hasAnyRole("ADMINISTRADOR", "GERENTE", "VENDEDOR")
                .requestMatchers(org.springframework.http.HttpMethod.PUT, "/vendas/**").hasAnyRole("ADMINISTRADOR", "GERENTE")
                .requestMatchers(org.springframework.http.HttpMethod.PATCH, "/vendas/**").hasAnyRole("ADMINISTRADOR", "GERENTE")
                .requestMatchers(org.springframework.http.HttpMethod.DELETE, "/vendas/**").hasAnyRole("ADMINISTRADOR", "GERENTE")
                .requestMatchers("/empresas/**", "/veiculos/**", "/cliente/**", "/clientes/**", "/documento/**", "/documentos/**", "/telefone/**", "/telefones/**", "/endereco/**", "/enderecos/**").hasRole("ADMINISTRADOR")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(autenticacao::validarToken))
                .authenticationEntryPoint((req,res,e) -> erro(res,401,"Autenticacao necessaria ou token invalido"))
                .accessDeniedHandler((req,res,e) -> erro(res,403,"Operacao nao autorizada")))
            .exceptionHandling(e -> e
                .authenticationEntryPoint((req,res,ex) -> erro(res,401,"Autenticacao necessaria"))
                .accessDeniedHandler((req,res,ex) -> erro(res,403,"Operacao nao autorizada")))
            .build();
    }
    private static void erro(jakarta.servlet.http.HttpServletResponse r, int status, String mensagem) throws java.io.IOException {
        r.setStatus(status); r.setContentType("application/json"); r.setCharacterEncoding("UTF-8");
        if (status == 401) r.setHeader("WWW-Authenticate", "Bearer");
        r.getWriter().write("{\"status\":" + status + ",\"mensagem\":\"" + mensagem + "\"}");
    }
}
