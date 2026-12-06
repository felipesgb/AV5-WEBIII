package com.autobots.automanager;

import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import jakarta.persistence.*;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.JsonNode;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.*;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import com.autobots.automanager.base.*;
import com.autobots.automanager.entidades.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:integracao-av5;DB_CLOSE_DELAY=-1") @AutoConfigureMockMvc
class IntegracaoAv5Tests {
    @Autowired MockMvc mvc;@Autowired ObjectMapper json;@Autowired PlatformTransactionManager tm;@Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;
    Empresa a,b;Usuario admin,gerente,cliente,funcionario,outroCliente;Veiculo atendido,semAtendimento;Servico servico;Mercadoria mercadoria;
    String adminJwt,gerenteJwt,clienteJwt,vendedorJwt;
    static final String SENHA="TesteAV5-Seguro123!",HASH=Senhas.hash(SENHA);
    @BeforeEach void preparar()throws Exception {
        new TransactionTemplate(tm).executeWithoutResult(s->{
            a=new Empresa();a.setRazaoSocial("Toyota Loja A");em.persist(a);b=new Empresa();b.setRazaoSocial("Volkswagen Loja B");em.persist(b);
            admin=usuario("admin",a,PerfilUsuario.ADMINISTRADOR);gerente=usuario("gerente",a,PerfilUsuario.GERENTE);
            funcionario=usuario("vendedor",a,PerfilUsuario.VENDEDOR);funcionario.getPerfis().add(PerfilUsuario.FUNCIONARIO);
            cliente=usuario("cliente",a,PerfilUsuario.CLIENTE);outroCliente=usuario("clienteB",b,PerfilUsuario.CLIENTE);usuario("fornecedor",a,PerfilUsuario.FORNECEDOR);
            var end=new Endereco();end.setCidade("Sao Paulo");end.setRua("Rua de Teste");end.setNumero("10");end.setEstado("SP");em.persist(end);cliente.setEndereco(end);funcionario.setEndereco(end);
            var doc=new Documento();doc.setTipo("RG");doc.setNumero("RG-AV5");doc.setDataEmissao(LocalDate.of(2020,1,1));em.persist(doc);cliente.getDocumentos().add(doc);funcionario.getDocumentos().add(doc);
            var tel=new Telefone();tel.setDdd("11");tel.setNumero("999990000");em.persist(tel);cliente.getTelefones().add(tel);funcionario.getTelefones().add(tel);
            var email=new Email();email.setEndereco("cliente@example.com");email.setUsuario(cliente);em.persist(email);
            servico=new Servico();servico.setNome("Revisao");servico.setDescricao("Revisao completa");servico.setValor(new BigDecimal("120.50"));servico.setEmpresa(a);em.persist(servico);
            mercadoria=mercadoria("Filtro",a,5,LocalDate.now().plusYears(2));mercadoria("Sem estoque",a,0,LocalDate.now().plusYears(2));mercadoria("Vencida",a,2,LocalDate.now().minusDays(1));mercadoria("Outra loja",b,5,LocalDate.now().plusYears(2));
            atendido=veiculo("ABC1234",cliente);semAtendimento=veiculo("XYZ5678",cliente);
            venda("PRIMEIRA",LocalDate.of(2026,1,1));venda("ULTIMA",LocalDate.of(2026,1,31));venda("FORA",LocalDate.of(2026,2,1));
        });
        adminJwt=login("admin");gerenteJwt=login("gerente");clienteJwt=login("cliente");vendedorJwt=login("vendedor");
    }
    Usuario usuario(String nome,Empresa empresa,PerfilUsuario perfil){var u=new Usuario();u.setNome(nome);u.setEmpresa(empresa);u.getPerfis().add(perfil);em.persist(u);var c=new CredencialUsuarioSenha();c.setNomeUsuario(nome);c.setSenha(HASH);c.setUsuario(u);em.persist(c);return u;}
    Mercadoria mercadoria(String nome,Empresa empresa,long quantidade,LocalDate validade){var m=new Mercadoria();m.setNome(nome);m.setEmpresa(empresa);m.setValor(BigDecimal.TEN);m.setQuantidade(quantidade);m.setFabricacao(LocalDate.of(2020,1,1));m.setValidade(validade);em.persist(m);return m;}
    Veiculo veiculo(String placa,Usuario u){var v=new Veiculo();v.setPlaca(placa);v.setModelo("Corolla");v.setTipo(TipoVeiculo.HATCH);v.setProprietario(u);em.persist(v);return v;}
    void venda(String codigo,LocalDate data){var v=new Venda();v.setIdentificacao(codigo);v.setCadastro(data);v.setEmpresa(a);v.setCliente(cliente);v.setFuncionario(funcionario);v.setVeiculo(atendido);v.getServicos().add(servico);v.getMercadorias().add(mercadoria);em.persist(v);}
    String login(String nome)throws Exception{return json.readTree(mvc.perform(post("/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("nomeUsuario",nome,"senha",SENHA)))).andExpect(status().isOk()).andReturn().getResponse().getContentAsString()).path("token").asText();}
    JsonNode consultar(String recurso,String token,String query)throws Exception{return json.readTree(mvc.perform(get("/integracao/empresas/"+a.getId()+"/"+recurso+query).header("Authorization","Bearer "+token)).andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andReturn().getResponse().getContentAsString());}
    @ParameterizedTest @ValueSource(strings={"clientes","funcionarios","catalogo","vendas","veiculos"})
    void semJwtNaoConsulta(String r)throws Exception{mvc.perform(get("/integracao/empresas/"+a.getId()+"/"+r)).andExpect(status().isUnauthorized());}
    @ParameterizedTest @ValueSource(strings={"clientes","funcionarios","catalogo","vendas","veiculos"})
    void gerenteNaoAcessaOutraEmpresa(String r)throws Exception{mvc.perform(get("/integracao/empresas/"+b.getId()+"/"+r).header("Authorization","Bearer "+gerenteJwt)).andExpect(status().isForbidden());}
    @Test void clienteEVendedorNaoAcessamExportacaoCompleta()throws Exception{for(String token:List.of(clienteJwt,vendedorJwt))mvc.perform(get("/integracao/empresas/"+a.getId()+"/clientes").header("Authorization","Bearer "+token)).andExpect(status().isForbidden());}
    @Test void clientesComDetalhesSemCredenciaisEComIsolamento()throws Exception{var r=consultar("clientes",gerenteJwt,"");assertThat(r.path("total").asInt()).isEqualTo(1);var u=r.path("itens").get(0);assertThat(u.path("id").asLong()).isEqualTo(cliente.getId());assertThat(u.path("endereco").path("rua").asText()).isEqualTo("Rua de Teste");assertThat(u.path("documentos").get(0).path("numero").asText()).isEqualTo("RG-AV5");assertThat(u.path("telefones").get(0).path("ddd").asText()).isEqualTo("11");assertThat(u.path("emails").get(0).path("endereco").asText()).isEqualTo("cliente@example.com");assertThat(r.toString()).doesNotContain("senha","hash","nomeUsuario");}
    @Test void funcionariosIncluiPerfisDeTrabalhoUmaUnicaVez()throws Exception{var r=consultar("funcionarios",adminJwt,"");assertThat(r.path("total").asInt()).isEqualTo(3);Set<Long> ids=new HashSet<>();r.path("itens").forEach(u->ids.add(u.path("id").asLong()));assertThat(ids).containsExactlyInAnyOrder(admin.getId(),gerente.getId(),funcionario.getId());}
    @Test void catalogoPaginadoIncluiDataEExcluiIndisponiveis()throws Exception{var p0=consultar("catalogo",adminJwt,"?pagina=0&tamanho=1");var p1=consultar("catalogo",adminJwt,"?pagina=1&tamanho=1");assertThat(p0.path("total").asInt()).isEqualTo(2);assertThat(p0.path("itens").get(0).path("tipo").asText()).isEqualTo("SERVICO");assertThat(p0.path("itens").get(0).path("cadastro").asText()).isEqualTo(LocalDate.now(ZoneOffset.UTC).toString());assertThat(p1.path("itens").get(0).path("nome").asText()).isEqualTo("Filtro");assertThat(consultar("catalogo",adminJwt,"?pagina=2147483647&tamanho=100").path("itens").isEmpty()).isTrue();}
    @Test void vendasIncluemLimitesDoPeriodoComItensCompletos()throws Exception{var r=consultar("vendas",gerenteJwt,"?inicio=2026-01-01&fim=2026-01-31");assertThat(r.path("total").asInt()).isEqualTo(2);assertThat(r.path("itens").get(0).path("servicos").get(0).path("descricao").asText()).isEqualTo("Revisao completa");assertThat(r.path("itens").get(0).path("mercadorias").get(0).path("nome").asText()).isEqualTo("Filtro");assertThat(consultar("vendas",adminJwt,"?inicio=2025-01-01&fim=2025-12-31").path("total").asInt()).isZero();}
    @Test void veiculosSaoAtendidosENaoSomenteCadastrados()throws Exception{var r=consultar("veiculos",adminJwt,"");assertThat(r.path("total").asInt()).isEqualTo(1);assertThat(r.path("itens").get(0).path("id").asLong()).isEqualTo(atendido.getId());assertThat(r.path("itens").get(0).path("atendimentos").size()).isEqualTo(3);}
    @ParameterizedTest @ValueSource(strings={"?inicio=2026-01-01","?inicio=2026-02-01&fim=2026-01-01","?inicio=banana&fim=2026-01-01","?pagina=-1","?tamanho=101"})
    void rejeitaPeriodoOuPaginacaoInvalidos(String q)throws Exception{mvc.perform(get("/integracao/empresas/"+a.getId()+"/vendas"+q).header("Authorization","Bearer "+adminJwt)).andExpect(status().isBadRequest());}
    @Test void consultaAtualRefleteMudancaSemReiniciar()throws Exception{assertThat(consultar("clientes",adminJwt,"").path("itens").get(0).path("nome").asText()).isEqualTo("cliente");new TransactionTemplate(tm).executeWithoutResult(s->em.find(Usuario.class,cliente.getId()).setNome("Nome atualizado"));assertThat(consultar("clientes",adminJwt,"").path("itens").get(0).path("nome").asText()).isEqualTo("Nome atualizado");}
    @Test void exportacaoNaoContornaPerfisSuperioresDaAv4()throws Exception{
        new TransactionTemplate(tm).executeWithoutResult(s->{var misto=usuario("misto",a,PerfilUsuario.ADMINISTRADOR);misto.getPerfis().add(PerfilUsuario.CLIENTE);});
        assertThat(consultar("clientes",adminJwt,"").path("total").asInt()).isEqualTo(2);
        assertThat(consultar("clientes",gerenteJwt,"").path("total").asInt()).isEqualTo(1);
        var staff=consultar("funcionarios",gerenteJwt,"");
        assertThat(staff.path("total").asInt()).isEqualTo(1);
        assertThat(staff.path("itens").get(0).path("id").asLong()).isEqualTo(gerente.getId());
    }
    @Test void empresaInexistente404ERecursoDesconhecido404()throws Exception{mvc.perform(get("/integracao/empresas/999999/clientes").header("Authorization","Bearer "+adminJwt)).andExpect(status().isNotFound());mvc.perform(get("/integracao/empresas/"+a.getId()+"/segredos").header("Authorization","Bearer "+adminJwt)).andExpect(status().isNotFound());}
    @AfterEach void limpar(){jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");try{for(String t:jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='PUBLIC'",String.class))jdbc.execute("TRUNCATE TABLE "+t);}finally{jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE");}}
}
