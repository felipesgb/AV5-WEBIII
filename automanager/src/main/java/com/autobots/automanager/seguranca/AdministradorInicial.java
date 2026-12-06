package com.autobots.automanager.seguranca;

import java.util.Set;
import jakarta.persistence.*;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import com.autobots.automanager.base.*;

@Component
@ConditionalOnProperty(name="autobots.bootstrap.enabled",havingValue="true",matchIfMissing=true)
public class AdministradorInicial implements ApplicationRunner {
    @PersistenceContext private EntityManager em;
    @Value("${autobots.bootstrap.nome:admin}") private String nome;
    @Value("${autobots.bootstrap.senha:}") private String senha;
    @Override @Transactional public void run(ApplicationArguments args) {
        long existentes=em.createQuery("select count(u) from Usuario u where :perfil member of u.perfis",Long.class).setParameter("perfil",PerfilUsuario.ADMINISTRADOR).getSingleResult();
        if(existentes>0) return;
        if(nome.isBlank() || nome.length()>100 || senha.length()<12 || senha.length()>1024)
            throw new IllegalStateException("Primeiro inicio: configure AUTOBOTS_ADMIN_PASSWORD com 12 a 1024 caracteres; nenhuma senha padrao e criada");
        if(em.createQuery("select count(c) from CredencialUsuarioSenha c where c.nomeUsuario=:nome",Long.class).setParameter("nome",nome).getSingleResult()>0)
            throw new IllegalStateException("Nome do administrador inicial ja utilizado; configure AUTOBOTS_ADMIN_USER diferente");
        Empresa empresa=new Empresa(); empresa.setRazaoSocial("AutoBots"); em.persist(empresa);
        Usuario u=new Usuario();u.setNome("Administrador inicial");u.setPerfis(Set.of(PerfilUsuario.ADMINISTRADOR));u.setEmpresa(empresa);em.persist(u);
        CredencialUsuarioSenha c=new CredencialUsuarioSenha();c.setUsuario(u);c.setNomeUsuario(nome);c.setSenha(Senhas.hash(senha));em.persist(c);
    }
}
