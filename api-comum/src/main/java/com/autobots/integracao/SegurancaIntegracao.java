package com.autobots.integracao;

import java.time.Duration;
import java.util.*;
import javax.crypto.spec.SecretKeySpec;
import jakarta.servlet.DispatcherType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.core.*;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.server.ResponseStatusException;

@Configuration
@Import({AutomanagerCliente.class,InfraControle.class,ErrosIntegracao.class})
public class SegurancaIntegracao {
    @Bean JwtDecoder jwtDecoder(@Value("${autobots.jwt.segredo:}") String segredo,@Value("${autobots.jwt.emissor:autobots-av4}") String emissor) {
        byte[] key;
        try {key=Base64.getDecoder().decode(segredo);}catch(IllegalArgumentException e){throw new IllegalArgumentException("JWT_SECRET deve ser Base64 valido");}
        if(key.length<32)throw new IllegalArgumentException("JWT_SECRET deve ter pelo menos 32 bytes aleatorios; execute PREPARAR");
        var decoder=NimbusJwtDecoder.withSecretKey(new SecretKeySpec(key,"HmacSHA256")).macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> contrato=jwt->jwt.getExpiresAt()!=null && jwt.getIssuedAt()!=null && jwt.getSubject()!=null && jwt.getAudience().contains("autobots-api")
            ? OAuth2TokenValidatorResult.success():OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token","Claims obrigatorias ausentes",null));
        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(new JwtTimestampValidator(Duration.ZERO),new JwtIssuerValidator(emissor),contrato));
        return decoder;
    }
    @Bean SecurityFilterChain security(HttpSecurity http,AutomanagerCliente origem)throws Exception {
        return http.csrf(c->c.disable()).sessionManagement(s->s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .requestCache(c->c.disable()).formLogin(f->f.disable()).httpBasic(b->b.disable()).logout(l->l.disable())
            .authorizeHttpRequests(a->a.dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                .requestMatchers(org.springframework.http.HttpMethod.GET,"/health").permitAll()
                .anyRequest().hasAnyRole("ADMINISTRADOR","GERENTE"))
            .oauth2ResourceServer(o->o.jwt(j->j.jwtAuthenticationConverter(jwt->{
                try {
                    var identidade=origem.identidade(jwt.getTokenValue());
                    if(!identidade.path("perfis").isArray() || !identidade.path("usuarioId").isNumber())
                        throw new OAuth2AuthenticationException(new OAuth2Error("temporarily_unavailable"),"Resposta de identidade invalida");
                    var roles=new ArrayList<SimpleGrantedAuthority>();
                    identidade.path("perfis").forEach(p->roles.add(new SimpleGrantedAuthority("ROLE_"+p.asText())));
                    return new JwtAuthenticationToken(jwt,roles);
                }catch(ResponseStatusException e){
                    throw new OAuth2AuthenticationException(new OAuth2Error(e.getStatusCode().value()==401?"invalid_token":"temporarily_unavailable"),"Falha na validacao atual da identidade");
                }
            })).authenticationEntryPoint((req,res,e)->jsonErro(res,e instanceof OAuth2AuthenticationException ex && ex.getError().getErrorCode().equals("temporarily_unavailable")?503:401))
                .accessDeniedHandler((req,res,e)->jsonErro(res,403)))
            .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->jsonErro(res,401)).accessDeniedHandler((req,res,ex)->jsonErro(res,403)))
            .build();
    }
    private static void jsonErro(jakarta.servlet.http.HttpServletResponse r,int status)throws java.io.IOException {
        r.setStatus(status);r.setContentType("application/json");r.setCharacterEncoding("UTF-8");r.setHeader("Cache-Control","no-store");
        if(status==401)r.setHeader("WWW-Authenticate","Bearer");
        r.getWriter().write("{\"status\":"+status+",\"mensagem\":\""+(status==401?"JWT necessario, invalido ou revogado":status==403?"Operacao nao autorizada":"AutoManager indisponivel para validar a identidade")+"\"}");
    }
}
