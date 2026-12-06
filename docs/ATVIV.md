# ATVIV — autenticação e autorização

Base: AV3-WEBIII, commit fa792f0aab3173b7bf8712a3de6aacf066f123ec. O modelo sugerido pelo professor foi consultado; sua configuração antiga foi adaptada para SecurityFilterChain, Spring Boot 4 e Spring Security 7, preservando os contratos e a estrutura da AV3.

## Requisitos e implementação

| Exigência | Implementação |
|---|---|
| Autenticação JWT | POST /auth/login valida a credencial persistida e emite JWT HS256 |
| Administrador | CRUD de todos os recursos, inclusive administradores |
| Gerente | CRUD de usuários gerente/vendedor/cliente e dos recursos vendas/serviços/mercadorias |
| Vendedor | CRUD de clientes, leitura de catálogo, criação de vendas próprias e leitura delas |
| Cliente | Leitura do próprio usuário e das vendas em que é consumidor |
| Continuidade | Entidades, CRUD, DTOs, vínculos, transações e HATEOAS da AV3 preservados |

## Organização

- ConfiguracaoSeguranca: cadeia HTTP stateless, emissão/validação JWT e chave persistente.
- AutenticacaoServico: login, comparação de senha e resolução da identidade atual por credencial.
- Acesso: decisões sobre perfil, proprietário, operação e filtros de coleção.
- AdministradorInicial: criação transacional do primeiro administrador, sem senha padrão e sem cadastro público.
- CrudBase: verifica o registro antes e depois de alterações; isso impede reatribuir credenciais a usuários protegidos ou promover perfis por PATCH/PUT.
- InicioControle e CrudBase: links de coleções/ações condicionados à autorização.
- Senhas: mantém PBKDF2-HMAC-SHA256 da AV3, salt aleatório e 210000 iterações, com comparação constante.

O token contém issuer, audience, expiração, emissão, identificador e uma impressão do estado da credencial/usuário. O servidor fixa HS256 e valida assinatura, expiração, issuer e audience. Em cada requisição, a credencial é consultada novamente; as autoridades são obtidas do banco, não de perfis arbitrários enviados pelo cliente.

Usuário e credencial têm versionamento otimista. A impressão de segurança inclui essas versões, a senha codificada, os perfis e a empresa. Mudanças invalidam tokens já emitidos; excluir, desativar e reativar uma credencial não recupera uma sessão anterior. Login atualiza ultimoAcesso e retorna respostas sem cache. Não existe sessão JSESSIONID nem autenticação Basic/formulário habilitada.

Listagens aplicam as mesmas regras de proprietário dos itens individuais. Um filtro clienteId ou funcionarioId somente restringe o conjunto permitido; não autoriza outro conjunto. Perfis combinados são considerados sem permitir cadastrar um perfil superior misturado a CLIENTE.

## Recursos legados e decisões

O Cliente da AV2 e o Usuario com perfil CLIENTE da AV3 são entidades diferentes. A identidade autenticada referencia Usuario. Por isso, as rotas legadas de Cliente e suas associações são administrativas, inclusive todos os aliases. Empresas e veículos também são administrativos, pois a tabela do enunciado não concede esses CRUDs aos demais perfis.

E-mails e credenciais pertencem ao cadastro de Usuario e seguem a permissão desse proprietário. Vendedores podem preparar credenciais de clientes, mas não alterar as próprias credenciais por uma exceção que permitiria reatribuição a um administrador. Todos os perfis podem consultar sua identidade e ler o próprio registro; alterações respeitam a matriz.

FUNCIONARIO e FORNECEDOR são valores legados de relacionamento, sem autoridade de acesso por si mesmos. O administrador pode substituir FUNCIONARIO por VENDEDOR para habilitar o acesso de um vendedor. Operações que invalidariam vendas ou veículos existentes continuam sendo rejeitadas pelas regras de negócio da AV3.

Não foi copiada a lista de rotas públicas do projeto incompleto do professor: cadastrar usuários livremente contornaria a exigência de que somente administradores criem administradores.

## Persistência e operação

H2 em arquivo preserva os cadastros e usa WRITE_DELAY=0 para confirmar as gravações sem a janela padrão de escrita adiada. O banco e a chave ficam em data, fora do Git. A chave pode ser substituída por JWT_SECRET; trocar a chave invalida tokens antigos. A criação do administrador não redefine credenciais existentes a cada reinício.

A entrega é uma API acadêmica local. Não inclui refresh token, recuperação de senha, proteção automática contra força bruta ou provisionamento HTTPS. A aplicação não deve ser exposta publicamente sem essas medidas operacionais.

## Referências

- [Modelo sugerido pelo professor](https://github.com/gerson-pn/atviv-autobots-microservico-spring)
- [Validação JWT com Spring Security](https://docs.spring.io/spring-security/reference/servlet/oauth2/resource-server/jwt.html)
- [Autorização de requisições com Spring Security](https://docs.spring.io/spring-security/reference/servlet/authorization/authorize-http-requests.html)
