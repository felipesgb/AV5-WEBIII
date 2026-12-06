package com.autobots.automanager.integracao;

import com.autobots.automanager.base.*;
import com.autobots.automanager.entidades.*;
import com.autobots.automanager.seguranca.Acesso;
import jakarta.persistence.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Projeções de leitura na fonte dos dados; os consumidores não acessam o banco. */
@Service
@Transactional(readOnly=true, isolation=org.springframework.transaction.annotation.Isolation.REPEATABLE_READ)
public class RelatorioEmpresaServico {
    @PersistenceContext private EntityManager em;
    private final Acesso acesso;
    public RelatorioEmpresaServico(Acesso acesso) { this.acesso=acesso; }
    private static final Set<PerfilUsuario> FUNCIONARIOS=Set.of(PerfilUsuario.FUNCIONARIO,PerfilUsuario.VENDEDOR,PerfilUsuario.GERENTE,PerfilUsuario.ADMINISTRADOR);
    public Map<String,Object> consultar(long empresaId,String recurso,LocalDate inicio,LocalDate fim,int pagina,int tamanho) {
        if(empresaId<1 || pagina<0 || tamanho<1 || tamanho>100) throw erro(400,"Empresa e pagina devem ser validas; tamanho entre 1 e 100");
        if(!acesso.perfil("ADMINISTRADOR")) {
            Usuario u=acesso.usuarioId()==null?null:em.find(Usuario.class,acesso.usuarioId());
            if(!acesso.perfil("GERENTE") || u==null || !Objects.equals(u.getEmpresa().getId(),empresaId))
                throw new AccessDeniedException("Integracao permitida somente ao administrador ou gerente da propria empresa");
        }
        Empresa empresa=em.find(Empresa.class,empresaId);
        if(empresa==null)throw erro(404,"Empresa nao encontrada");
        if(!Set.of("clientes","funcionarios","catalogo","vendas","veiculos").contains(recurso))throw erro(404,"Recurso nao encontrado");
        if(recurso.equals("vendas")) {
            if(inicio==null || fim==null || inicio.isAfter(fim))throw erro(400,"Informe inicio e fim em yyyy-MM-dd, com inicio menor ou igual ao fim");
        } else if(inicio!=null || fim!=null) throw erro(400,"Periodo permitido somente no relatorio de vendas");
        String consulta=switch(recurso) {
            case "clientes" -> "from Usuario e where e.empresa.id=:empresaId and :cliente member of e.perfis";
            case "funcionarios" -> "from Usuario e where e.empresa.id=:empresaId and exists (select u.id from Usuario u join u.perfis p where u=e and p in :funcionarios)";
            case "vendas" -> "from Venda e where e.empresa.id=:empresaId and e.cadastro between :inicio and :fim";
            case "veiculos" -> "from Veiculo e where exists (select v.id from Venda v where v.empresa.id=:empresaId and v.veiculo=e)";
            default -> "";
        };
        Map<String,Object> parametros=new HashMap<>();parametros.put("empresaId",empresaId);
        if(recurso.equals("clientes"))parametros.put("cliente",PerfilUsuario.CLIENTE);
        if(recurso.equals("funcionarios"))parametros.put("funcionarios",FUNCIONARIOS);
        // A nova exportação não se torna um desvio das restrições da AV4 sobre
        // administradores e perfis misturados. A visão integral pertence ao administrador.
        if(!acesso.perfil("ADMINISTRADOR") && Set.of("clientes","funcionarios").contains(recurso)) {
            consulta+=" and not exists (select u.id from Usuario u join u.perfis p where u=e and p in :restritos)";
            parametros.put("restritos",Set.of(PerfilUsuario.ADMINISTRADOR,PerfilUsuario.FUNCIONARIO,PerfilUsuario.FORNECEDOR));
        }
        if(recurso.equals("vendas")){parametros.put("inicio",inicio);parametros.put("fim",fim);}
        long deslocamento=(long)pagina*tamanho;
        List<Map<String,Object>> itens=new ArrayList<>();long total;
        if(recurso.equals("catalogo")) {
            String disponiveis="from Mercadoria e where e.empresa.id=:empresaId and e.quantidade>0 and e.validade>=:hoje";
            var parametrosMercadoria=new HashMap<>(parametros);parametrosMercadoria.put("hoje",LocalDate.now(ZoneOffset.UTC));
            long servicos=contar("from Servico e where e.empresa.id=:empresaId",parametros);
            long mercadorias=contar(disponiveis,parametrosMercadoria);total=servicos+mercadorias;
            for(Object s:listar("from Servico e where e.empresa.id=:empresaId",parametros,deslocamento,tamanho))itens.add(servico((Servico)s));
            if(itens.size()<tamanho)for(Object m:listar(disponiveis,parametrosMercadoria,Math.max(0,deslocamento-servicos),tamanho-itens.size()))itens.add(mercadoria((Mercadoria)m));
        } else {
            total=contar(consulta,parametros);
            if(deslocamento<total)for(Object e:listar(consulta,parametros,deslocamento,tamanho))itens.add(switch(recurso){
                case "clientes","funcionarios" -> usuario((Usuario)e);
                case "vendas" -> venda((Venda)e);
                default -> veiculo((Veiculo)e,empresaId);
            });
        }
        var resposta=mapa("empresa",empresa(empresa),"recurso",recurso,"consultadoEm",Instant.now().toString(),"pagina",pagina,"tamanho",tamanho,
            "total",total,"totalPaginas",(total+tamanho-1)/tamanho,"itens",itens);
        if(recurso.equals("vendas")){resposta.put("inicio",inicio.toString());resposta.put("fim",fim.toString());resposta.put("referenciaValores","CATALOGO_ATUAL: a AV4 nao armazena precos historicos ou quantidades por item vendido");}
        return resposta;
    }
    private long contar(String jpql,Map<String,Object> p){var q=em.createQuery("select count(e) "+jpql,Long.class);p.forEach(q::setParameter);return q.getSingleResult();}
    private List<?> listar(String jpql,Map<String,Object> p,long offset,int limite){
        if(offset>Integer.MAX_VALUE)return List.of();
        var q=em.createQuery("select e "+jpql+" order by e.id");p.forEach(q::setParameter);return q.setFirstResult((int)offset).setMaxResults(limite).getResultList();
    }
    private Map<String,Object> usuario(Usuario u){
        return mapa("id",u.getId(),"nome",u.getNome(),"nomeSocial",u.getNomeSocial(),"perfis",u.getPerfis().stream().map(Enum::name).sorted().toList(),
            "empresaId",u.getEmpresa().getId(),"endereco",endereco(u.getEndereco()),"documentos",u.getDocumentos().stream().sorted(Comparator.comparing(Documento::getId)).map(d->mapa("id",d.getId(),"tipo",d.getTipo(),"numero",d.getNumero(),"dataEmissao",d.getDataEmissao())).toList(),
            "telefones",telefones(u.getTelefones()),"emails",em.createQuery("select e from Email e where e.usuario.id=:id order by e.id",Email.class).setParameter("id",u.getId()).getResultList().stream().map(e->mapa("id",e.getId(),"endereco",e.getEndereco())).toList());
    }
    private Map<String,Object> empresa(Empresa e){return mapa("id",e.getId(),"razaoSocial",e.getRazaoSocial(),"nomeFantasia",e.getNomeFantasia(),"cadastro",e.getCadastro(),"endereco",endereco(e.getEndereco()),"telefones",telefones(e.getTelefones()));}
    private Map<String,Object> endereco(Endereco e){return e==null?null:mapa("id",e.getId(),"estado",e.getEstado(),"cidade",e.getCidade(),"bairro",e.getBairro(),"rua",e.getRua(),"numero",e.getNumero(),"codigoPostal",e.getCodigoPostal(),"informacoesAdicionais",e.getInformacoesAdicionais());}
    private List<Map<String,Object>> telefones(Set<Telefone> ts){return ts.stream().sorted(Comparator.comparing(Telefone::getId)).map(t->mapa("id",t.getId(),"ddd",t.getDdd(),"numero",t.getNumero())).toList();}
    private Map<String,Object> servico(Servico s){return mapa("tipo","SERVICO","id",s.getId(),"nome",s.getNome(),"descricao",s.getDescricao(),"valor",s.getValor(),"cadastro",s.getCadastro(),"empresaId",s.getEmpresa().getId());}
    private Map<String,Object> mercadoria(Mercadoria m){return mapa("tipo","MERCADORIA","id",m.getId(),"nome",m.getNome(),"descricao",m.getDescricao(),"valor",m.getValor(),"cadastro",m.getCadastro(),"fabricacao",m.getFabricacao(),"validade",m.getValidade(),"quantidade",m.getQuantidade(),"empresaId",m.getEmpresa().getId(),"fornecedorId",m.getFornecedor()==null?null:m.getFornecedor().getId());}
    private Map<String,Object> venda(Venda v){return mapa("id",v.getId(),"identificacao",v.getIdentificacao(),"cadastro",v.getCadastro(),"empresaId",v.getEmpresa().getId(),"clienteId",v.getCliente().getId(),"funcionarioId",v.getFuncionario().getId(),"veiculoId",v.getVeiculo()==null?null:v.getVeiculo().getId(),
        "servicos",v.getServicos().stream().sorted(Comparator.comparing(Servico::getId)).map(this::servico).toList(),"mercadorias",v.getMercadorias().stream().sorted(Comparator.comparing(Mercadoria::getId)).map(this::mercadoria).toList());}
    private Map<String,Object> veiculo(Veiculo v,long empresaId){return mapa("id",v.getId(),"modelo",v.getModelo(),"placa",v.getPlaca(),"tipo",v.getTipo(),"proprietarioId",v.getProprietario().getId(),
        "atendimentos",em.createQuery("select v from Venda v where v.empresa.id=:empresaId and v.veiculo.id=:id order by v.cadastro,v.id",Venda.class).setParameter("empresaId",empresaId).setParameter("id",v.getId()).getResultList().stream().map(a->mapa("vendaId",a.getId(),"cadastro",a.getCadastro(),"identificacao",a.getIdentificacao())).toList());}
    private static Map<String,Object> mapa(Object...pares){Map<String,Object> m=new LinkedHashMap<>();for(int i=0;i<pares.length;i+=2)m.put((String)pares[i],pares[i+1]);return m;}
    private static ResponseStatusException erro(int status,String mensagem){return new ResponseStatusException(HttpStatus.valueOf(status),mensagem);}
}
