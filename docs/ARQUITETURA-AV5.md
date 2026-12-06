# Arquitetura da AV5

```mermaid
flowchart LR
    Cliente -->|POST auth/login| Sistema[AutoManager :8080]
    Cliente -->|Bearer JWT| Clientes[clientes-api :8081]
    Cliente -->|Bearer JWT| Funcionarios[funcionarios-api :8082]
    Cliente -->|Bearer JWT| Catalogo[catalogo-api :8083]
    Cliente -->|Bearer JWT| Vendas[vendas-api :8084]
    Cliente -->|Bearer JWT| Veiculos[veiculos-api :8085]
    Clientes & Funcionarios & Catalogo & Vendas & Veiculos -->|HTTP + mesmo JWT| Sistema
    Sistema --> H2[(Banco H2 privado e persistente)]
```

São seis processos, dos quais cinco são APIs independentes de integração. `api-comum` é uma biblioteca compartilhada, sem aplicação ou banco. Cada API tem seu próprio módulo, classe principal, controlador, configuração de porta, JAR e imagem/serviço Compose. Pode ser reiniciada sem reiniciar as demais.

O AutoManager permanece o proprietário dos dados e do login. As APIs usam `HttpClient` do JDK para consultar `/auth/me` e a projeção `/integracao/empresas/{id}/{recurso}`. Essas projeções também são protegidas e aplicam a permissão da identidade real. Não há acesso compartilhado ao banco nem uma senha técnica que substitua a identidade recebida.

Cada API verifica o JWT localmente e confirma seu estado atual na origem, preservando a revogação da AV4. O emissor `autobots-av4` e público `autobots-api` foram mantidos por compatibilidade de contrato. A chave é gerada por PREPARAR e distribuída como variável de ambiente; não é gravada em código.

As projeções são montadas dentro de transações de leitura com isolamento REPEATABLE_READ. Filtros e paginação são executados na origem, antes da serialização. O catálogo concatena serviços e mercadorias disponíveis com paginação estável; não carrega toda a empresa para depois recortar no consumidor. O DTO inclui apenas dados públicos do contrato, sem grafos JPA, credenciais ou hashes.

Os veículos são selecionados por existência de venda/atendimento na empresa, e não somente pela empresa atual do proprietário. Isso evita transformar veículos sem atendimento em atendidos e mantém a relação histórica com a loja.

A origem é uma dependência explícita: quando está indisponível, as APIs respondem 503 sem devolver dados antigos nem fingir uma coleção vazia. A arquitetura segue o padrão de comunicação HTTP do exemplo do professor, acrescentando JWT, autorização e contratos de erro.
