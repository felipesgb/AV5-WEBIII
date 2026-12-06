package com.autobots.automanager;

import java.util.*;
import java.time.*;
import java.math.BigDecimal;
import jakarta.persistence.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import com.autobots.automanager.base.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.assertj.core.api.Assertions.assertThat;

/** HTTP real no MockMvc: tokens são emitidos pelo login e validados pela cadeia de filtros, sem usuário simulado. */
@SpringBootTest(properties="spring.datasource.url=jdbc:h2:mem:seguranca-av4;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class SegurancaApiTests {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired PlatformTransactionManager tm;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtEncoder encoder;
    @Autowired JwtDecoder decoder;
    @PersistenceContext EntityManager em;
    Empresa empresa;
    Usuario admin, gerente, vendedor, outroVendedor, cliente, outroCliente;
    Servico servico;
    Mercadoria mercadoria;
    Venda venda, outraVenda;
    Map<String,Long> credenciais;
    static final String SENHA="SenhaForte123!";
    static final String HASH=Senhas.hash(SENHA);
    @BeforeEach void preparar() {
        credenciais=new HashMap<>();
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            empresa=new Empresa();empresa.setRazaoSocial("Oficina segura");em.persist(empresa);
            admin=usuario("admin",PerfilUsuario.ADMINISTRADOR);
            gerente=usuario("gerente",PerfilUsuario.GERENTE);
            vendedor=usuario("vendedor",PerfilUsuario.VENDEDOR);
            outroVendedor=usuario("outro-vendedor",PerfilUsuario.VENDEDOR);
            cliente=usuario("cliente",PerfilUsuario.CLIENTE);
            outroCliente=usuario("outro-cliente",PerfilUsuario.CLIENTE);
            servico=new Servico();servico.setNome("Revisao");servico.setValor(BigDecimal.TEN);servico.setEmpresa(empresa);em.persist(servico);
            mercadoria=new Mercadoria();mercadoria.setNome("Filtro");mercadoria.setValor(BigDecimal.TEN);mercadoria.setQuantidade(10L);
            mercadoria.setFabricacao(LocalDate.of(2026,1,1));mercadoria.setValidade(LocalDate.of(2030,1,1));mercadoria.setEmpresa(empresa);em.persist(mercadoria);
            venda=venda("VENDA-A",cliente,vendedor);outraVenda=venda("VENDA-B",outroCliente,outroVendedor);
            em.flush();
        });
    }
    @AfterEach void limpar() {
        // Banco exclusivo desta classe, sem arquivos ou dados da aplicação.
        jdbc.execute("SET REFERENTIAL_INTEGRITY FALSE");
        try {
            for(String tabela:jdbc.queryForList("SELECT TABLE_NAME FROM INFORMATION_SCHEMA.TABLES WHERE TABLE_SCHEMA='PUBLIC'",String.class)) {
                if(!tabela.matches("[A-Z_]+")) throw new IllegalStateException("Tabela inesperada");
                jdbc.execute("TRUNCATE TABLE " + tabela);
            }
        } finally { jdbc.execute("SET REFERENTIAL_INTEGRITY TRUE"); }
    }
    Usuario usuario(String nome,PerfilUsuario perfil) {
        Usuario u=new Usuario();u.setNome(nome);u.setPerfis(new LinkedHashSet<>(Set.of(perfil)));u.setEmpresa(empresa);em.persist(u);
        CredencialUsuarioSenha c=new CredencialUsuarioSenha();c.setNomeUsuario(nome);c.setSenha(HASH);c.setUsuario(u);em.persist(c);credenciais.put(nome,c.getId());return u;
    }
    Venda venda(String nome,Usuario consumidor,Usuario funcionario) {
        Venda v=new Venda();v.setIdentificacao(nome);v.setEmpresa(empresa);v.setCliente(consumidor);v.setFuncionario(funcionario);v.setServicos(new LinkedHashSet<>(Set.of(servico)));em.persist(v);return v;
    }
    JsonNode ler(MvcResult r) throws Exception { return json.readTree(r.getResponse().getContentAsString()); }
    int tamanhoColecao(JsonNode n) { var itens=n.path("_embedded").iterator();return itens.hasNext()?itens.next().size():0; }
    String login(String nome) throws Exception {
        return ler(mvc.perform(post("/auth/login").contentType("application/json").content(json.writeValueAsString(Map.of("nomeUsuario",nome,"senha",SENHA))))
            .andExpect(status().isOk()).andExpect(header().string("Cache-Control","no-store")).andReturn()).path("token").asText();
    }
    MockHttpServletRequestBuilder com(MockHttpServletRequestBuilder r,String token) { return r.header("Authorization","Bearer "+token); }
    MockHttpServletRequestBuilder corpo(MockHttpServletRequestBuilder r,Object body) throws Exception { return r.contentType("application/json").content(json.writeValueAsString(body)); }
    String usuarioJson(String perfil) { return "{\"nome\":\"Novo\",\"perfis\":[\""+perfil+"\"],\"empresaId\":"+empresa.getId()+"}"; }
    String vendaJson(Usuario funcionario) { return "{\"identificacao\":\"NOVA-VENDA\",\"empresaId\":"+empresa.getId()+",\"clienteId\":"+cliente.getId()+",\"funcionarioId\":"+funcionario.getId()+",\"servicosIds\":["+servico.getId()+"]}"; }
    @ParameterizedTest @ValueSource(strings={"/","/usuarios","/vendas","/servicos","/mercadorias","/clientes","/cliente/clientes","/documento/documentos","/credenciais-senha","/auth/me"})
    void semTokenRecebe401(String rota) throws Exception { mvc.perform(get(rota)).andExpect(status().isUnauthorized()).andExpect(header().string("WWW-Authenticate","Bearer")); }
    @Test void loginEmiteJwtEIdentidadeSemSessaoNemSenha() throws Exception {
        String token=login("cliente");assertThat(token.split("\\.")).hasSize(3);
        mvc.perform(com(get("/auth/me"),token)).andExpect(status().isOk()).andExpect(jsonPath("$.usuarioId").value(cliente.getId()))
            .andExpect(jsonPath("$.perfis[0]").value("CLIENTE")).andExpect(jsonPath("$.senha").doesNotExist()).andExpect(cookie().doesNotExist("JSESSIONID"));
        assertThat(decoder.decode(token).getAudience()).containsExactly("autobots-api");
    }
    @Test void loginIncorretoOuInativoNaoRevelaExistencia() throws Exception {
        for(String nome:List.of("cliente","inexistente")) mvc.perform(corpo(post("/auth/login"),Map.of("nomeUsuario",nome,"senha","errada")))
            .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.mensagem").value("Usuario ou senha invalidos"));
        new TransactionTemplate(tm).executeWithoutResult(s->em.find(CredencialUsuarioSenha.class,credenciais.get("cliente")).setInativo(true));
        mvc.perform(corpo(post("/auth/login"),Map.of("nomeUsuario","cliente","senha",SENHA))).andExpect(status().isUnauthorized());
    }
    @Test void loginRejeitaCamposAusentesEPropriedadesExtras() throws Exception {
        mvc.perform(corpo(post("/auth/login"),Map.of("nomeUsuario","cliente"))).andExpect(status().isBadRequest());
        mvc.perform(corpo(post("/auth/login"),Map.of("nomeUsuario","cliente","senha",SENHA,"perfis",List.of("ADMINISTRADOR")))).andExpect(status().isBadRequest());
    }
    @Test void tokenAlteradoOuNaoAssinadoRecebe401() throws Exception {
        String token=login("cliente");String[] partes=token.split("\\.");
        String payload=Base64.getUrlEncoder().withoutPadding().encodeToString("{\"sub\":\"1\",\"perfis\":[\"ADMINISTRADOR\"]}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mvc.perform(com(get("/usuarios"),partes[0]+"."+payload+"."+partes[2])).andExpect(status().isUnauthorized());
        String cabecalho=Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        mvc.perform(com(get("/usuarios"),cabecalho+"."+partes[1]+".")).andExpect(status().isUnauthorized());
    }
    @ParameterizedTest @ValueSource(strings={"expirado","emissor","publico","sem-expiracao"})
    void rejeitaClaimsInvalidasMesmoComAssinaturaValida(String caso) throws Exception {
        var original=decoder.decode(login("cliente"));var claims=new HashMap<String,Object>(original.getClaims());
        switch(caso) {
            case "expirado" -> {claims.put("iat",Instant.now().minusSeconds(300));claims.put("exp",Instant.now().minusSeconds(120));}
            case "emissor" -> claims.put("iss","outro-emissor");
            case "publico" -> claims.put("aud",List.of("outro-servico"));
            default -> claims.remove("exp");
        }
        var conjunto=JwtClaimsSet.builder().claims(c->c.putAll(claims)).build();
        String token=encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(),conjunto)).getTokenValue();
        mvc.perform(com(get("/auth/me"),token)).andExpect(status().isUnauthorized());
    }
    @Test void clienteSoLeProprioCadastroESuasCompras() throws Exception {
        String token=login("cliente");
        mvc.perform(com(get("/usuarios/"+cliente.getId()),token)).andExpect(status().isOk()).andExpect(jsonPath("$._links.atualizar").doesNotExist());
        mvc.perform(com(get("/usuarios/"+outroCliente.getId()),token)).andExpect(status().isForbidden());
        var lista=ler(mvc.perform(com(get("/usuarios"),token)).andExpect(status().isOk()).andReturn());
        assertThat(tamanhoColecao(lista)).isEqualTo(1);
        mvc.perform(com(get("/vendas/"+venda.getId()),token)).andExpect(status().isOk());
        mvc.perform(com(get("/vendas/"+outraVenda.getId()),token)).andExpect(status().isForbidden());
        var vendas=ler(mvc.perform(com(get("/vendas"),token)).andExpect(status().isOk()).andReturn());
        assertThat(tamanhoColecao(vendas)).isEqualTo(1);
        var filtrada=ler(mvc.perform(com(get("/vendas").param("clienteId",outroCliente.getId().toString()),token)).andExpect(status().isOk()).andReturn());
        assertThat(filtrada.has("_embedded")).isFalse();
    }
    @Test void clienteNaoEscreveNemConsultaCatalogoOuLegado() throws Exception {
        String token=login("cliente");
        mvc.perform(com(patch("/usuarios/"+cliente.getId()).contentType("application/json").content("{\"nome\":\"Alterado\"}"),token)).andExpect(status().isForbidden());
        mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("CLIENTE")),token)).andExpect(status().isForbidden());
        mvc.perform(com(delete("/usuarios/"+cliente.getId()),token)).andExpect(status().isForbidden());
        mvc.perform(com(get("/servicos"),token)).andExpect(status().isForbidden());
        mvc.perform(com(get("/cliente/clientes"),token)).andExpect(status().isForbidden());
    }
    @Test void vendedorCriaClienteMasNaoGerenteNemPerfisMisturados() throws Exception {
        String token=login("vendedor");
        mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("CLIENTE")),token)).andExpect(status().isCreated());
        mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("GERENTE")),token)).andExpect(status().isForbidden());
        mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("CLIENTE").replace("[\"CLIENTE\"]","[\"CLIENTE\",\"ADMINISTRADOR\"]")),token)).andExpect(status().isForbidden());
        mvc.perform(com(patch("/usuarios/"+cliente.getId()).contentType("application/json").content("{\"perfis\":[\"ADMINISTRADOR\"]}"),token)).andExpect(status().isForbidden());
        mvc.perform(com(get("/usuarios/"+admin.getId()),token)).andExpect(status().isForbidden());
    }
    @Test void vendedorCrudDeClienteELeituraDeProdutos() throws Exception {
        String token=login("vendedor");
        var n=ler(mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("CLIENTE")),token)).andExpect(status().isCreated()).andReturn());
        String caminho="/usuarios/"+n.path("id").asLong();
        mvc.perform(com(patch(caminho).contentType("application/json").content("{\"nome\":\"Atualizado\"}"),token)).andExpect(status().isOk());
        mvc.perform(com(put(caminho).contentType("application/json").content(usuarioJson("CLIENTE")),token)).andExpect(status().isOk());
        mvc.perform(com(delete(caminho),token)).andExpect(status().isNoContent());
        for(String rota:List.of("servicos","mercadorias")) {
            mvc.perform(com(get("/"+rota),token)).andExpect(status().isOk());
            mvc.perform(com(post("/"+rota).contentType("application/json").content("{}"),token)).andExpect(status().isForbidden());
            long id=rota.equals("servicos")?servico.getId():mercadoria.getId();
            mvc.perform(com(patch("/"+rota+"/"+id).contentType("application/json").content("{}"),token)).andExpect(status().isForbidden());
            mvc.perform(com(delete("/"+rota+"/"+id),token)).andExpect(status().isForbidden());
        }
    }
    @Test void vendedorSoCriaELeSuasVendasSemForjarVendedor() throws Exception {
        String token=login("vendedor");
        mvc.perform(com(post("/vendas").contentType("application/json").content(vendaJson(vendedor)),token)).andExpect(status().isCreated());
        mvc.perform(com(post("/vendas").contentType("application/json").content(vendaJson(outroVendedor)),token)).andExpect(status().isForbidden());
        mvc.perform(com(get("/vendas/"+outraVenda.getId()),token)).andExpect(status().isForbidden());
        mvc.perform(com(patch("/vendas/"+venda.getId()).contentType("application/json").content("{}"),token)).andExpect(status().isForbidden());
        mvc.perform(com(delete("/vendas/"+venda.getId()),token)).andExpect(status().isForbidden());
        var n=ler(mvc.perform(com(get("/vendas"),token)).andExpect(status().isOk()).andReturn());assertThat(tamanhoColecao(n)).isEqualTo(2);
    }
    @Test void gerenteNaoAlteraAdministradorNemEscalaPerfilOuCredencial() throws Exception {
        String token=login("gerente");
        for(String p:List.of("GERENTE","VENDEDOR","CLIENTE")) mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson(p)),token)).andExpect(status().isCreated());
        mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("ADMINISTRADOR")),token)).andExpect(status().isForbidden());
        mvc.perform(com(patch("/usuarios/"+gerente.getId()).contentType("application/json").content("{\"perfis\":[\"ADMINISTRADOR\"]}"),token)).andExpect(status().isForbidden());
        mvc.perform(com(delete("/usuarios/"+admin.getId()),token)).andExpect(status().isForbidden());
        mvc.perform(com(patch("/credenciais-senha/"+credenciais.get("admin")).contentType("application/json").content("{\"senha\":\"outra\"}"),token)).andExpect(status().isForbidden());
        mvc.perform(com(patch("/credenciais-senha/"+credenciais.get("cliente")).contentType("application/json").content("{\"usuarioId\":"+admin.getId()+"}"),token)).andExpect(status().isForbidden());
        var n=ler(mvc.perform(com(get("/usuarios"),token)).andExpect(status().isOk()).andReturn());assertThat(n.toString()).doesNotContain("ADMINISTRADOR");
    }
    @Test void gerenteCrudDeCatalogoEVendas() throws Exception {
        String token=login("gerente");
        var n=ler(mvc.perform(com(post("/servicos").contentType("application/json").content("{\"nome\":\"Novo\",\"valor\":25,\"empresaId\":"+empresa.getId()+"}"),token)).andExpect(status().isCreated()).andReturn());
        String path="/servicos/"+n.path("id").asLong();
        mvc.perform(com(patch(path).contentType("application/json").content("{\"nome\":\"Alterado\"}"),token)).andExpect(status().isOk());
        mvc.perform(com(delete(path),token)).andExpect(status().isNoContent());
        mvc.perform(com(patch("/mercadorias/"+mercadoria.getId()).contentType("application/json").content("{\"quantidade\":9}"),token)).andExpect(status().isOk());
        mvc.perform(com(get("/vendas/"+outraVenda.getId()),token)).andExpect(status().isOk());
        mvc.perform(com(patch("/vendas/"+outraVenda.getId()).contentType("application/json").content("{\"identificacao\":\"EDITADA\"}"),token)).andExpect(status().isOk());
        mvc.perform(com(delete("/vendas/"+outraVenda.getId()),token)).andExpect(status().isNoContent());
    }
    @Test void administradorAdicionaEExcluiOutroAdministrador() throws Exception {
        String token=login("admin");
        var n=ler(mvc.perform(com(post("/usuarios").contentType("application/json").content(usuarioJson("ADMINISTRADOR")),token)).andExpect(status().isCreated()).andReturn());
        mvc.perform(com(get("/usuarios/"+n.path("id").asLong()),token)).andExpect(status().isOk());
        mvc.perform(com(delete("/usuarios/"+n.path("id").asLong()),token)).andExpect(status().isNoContent());
    }
    @ParameterizedTest @ValueSource(strings={"senha","perfil","inativo","excluir","reativar"})
    void tokenRevogadoAposMudancaDeSeguranca(String caso) throws Exception {
        String token=login("cliente");String adminToken=login("admin");
        if(caso.equals("perfil")) mvc.perform(com(patch("/usuarios/"+cliente.getId()).contentType("application/json").content("{\"perfis\":[\"VENDEDOR\"]}"),adminToken)).andExpect(status().isBadRequest());
        // Troca de perfil via banco isola a revogação de validações de vendas já vinculadas.
        if(caso.equals("perfil")) new TransactionTemplate(tm).executeWithoutResult(s->em.find(Usuario.class,cliente.getId()).getPerfis().add(PerfilUsuario.VENDEDOR));
        else if(caso.equals("excluir")) mvc.perform(com(delete("/credenciais-senha/"+credenciais.get("cliente")),adminToken)).andExpect(status().isNoContent());
        else {
            String corpo=caso.equals("senha")?"{\"senha\":\"OutraSenha123!\"}":"{\"inativo\":true}";
            mvc.perform(com(patch("/credenciais-senha/"+credenciais.get("cliente")).contentType("application/json").content(corpo),adminToken)).andExpect(status().isOk());
            if(caso.equals("reativar")) mvc.perform(com(patch("/credenciais-senha/"+credenciais.get("cliente")).contentType("application/json").content("{\"inativo\":false}"),adminToken)).andExpect(status().isOk());
        }
        mvc.perform(com(get("/auth/me"),token)).andExpect(status().isUnauthorized());
    }
    @Test void senhaPersistidaNaoRetornaEmNenhumaResposta() throws Exception {
        String token=login("admin");
        var n=ler(mvc.perform(com(get("/credenciais-senha/"+credenciais.get("cliente")),token)).andExpect(status().isOk()).andReturn());
        assertThat(n.toString()).doesNotContain(SENHA,"pbkdf2","senha\":");
        String hash=jdbc.queryForObject("SELECT SENHA FROM CREDENCIAL_USUARIO_SENHA WHERE ID=?",String.class,credenciais.get("cliente"));
        assertThat(hash).startsWith("pbkdf2-sha256$210000$").isNotEqualTo(SENHA);
    }
    @Test void multiplosPerfisSomamLeiturasSemLiberarAlteracaoDeVenda() throws Exception {
        new TransactionTemplate(tm).executeWithoutResult(s -> {
            var u=em.find(Usuario.class,vendedor.getId());u.getPerfis().add(PerfilUsuario.CLIENTE);
            em.find(Venda.class,outraVenda.getId()).setCliente(u);
        });
        String token=login("vendedor");
        mvc.perform(com(get("/vendas/"+outraVenda.getId()),token)).andExpect(status().isOk());
        mvc.perform(com(patch("/vendas/"+outraVenda.getId()).contentType("application/json").content("{}"),token)).andExpect(status().isForbidden());
    }
    @ParameterizedTest @ValueSource(strings={"/cliente/clientes","/clientes/clientes","/documento/documentos","/telefone/telefones","/endereco/enderecos","/empresas","/veiculos"})
    void aliasesERecursosAuxiliaresNaoContornamPermissoes(String caminho) throws Exception {
        mvc.perform(com(get(caminho),login("vendedor"))).andExpect(status().isForbidden());
    }
}
