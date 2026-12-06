# Validação da AV4 de Java

Verificações em 22/11/2026, horário de São Paulo. Base: felipesgb/AV3-WEBIII, commit fa792f0aab3173b7bf8712a3de6aacf066f123ec. A AV4 usa um repositório com histórico novo.

| Verificação | Resultado |
|---|---|
| Maven Wrapper no Windows, JDK 17.0.20.1 | BUILD SUCCESS |
| Suíte completa no Windows | 102 testes; nenhuma falha, erro ou teste ignorado |
| Suíte completa em container Linux com Temurin 17 | 102 testes; nenhuma falha, erro ou teste ignorado |
| Regressão dos CRUDs e HATEOAS | 62 testes herdados preservados, executados com identidade administrativa de teste |
| Autenticação e autorização reais no MockMvc | 40 casos; JWT emitido pelo login e validado pela cadeia de filtros |
| Primeiro início sem senha | Recusado, sem criação de senha padrão |
| Primeiro início com senha escolhida | Administrador criado com senha codificada |
| JAR real e DEMONSTRAR.ps1 | Login administrativo, cadastros, venda e leitura da compra pelo cliente aprovados |
| Reinício do JAR | Banco, administrador, vendas, chave e JWT preservados |
| Segredos e artefatos locais | data e target ignorados pelo Git; nenhuma chave real ou banco incluído na entrega |

## Cenários de segurança

- Requisições sem token retornam 401, inclusive aliases antigos.
- Login errado ou credencial inativa usa mensagem genérica; entradas inválidas retornam 400.
- JWT adulterado, sem assinatura, expirado, sem expiração, com issuer ou audience incorretos é rejeitado.
- Cliente somente lê seu cadastro e compras, mesmo ao manipular filtros da URL.
- Vendedor gerencia clientes, lê catálogo e cria vendas em seu próprio nome; não edita ou exclui vendas.
- Gerente gerencia os perfis permitidos e o catálogo/vendas; não altera administradores ou suas credenciais.
- Misturar ADMINISTRADOR a CLIENTE e reatribuir uma credencial a um administrador não contorna as regras.
- Administrador adiciona e remove outro administrador.
- Tokens são invalidados após mudar senha/perfil, desativar, excluir ou desativar e reativar a credencial.
- Senhas e hashes ficam fora das respostas.
- Perfis combinados preservam a união de leituras permitidas sem liberar edição de vendas.

O banco normal não foi usado pelos testes. Os testes de segurança usam um H2 em memória próprio e requisições com tokens reais; os testes herdados usam WithMockUser administrativo para continuar verificando o contrato de negócio. Os filtros de segurança permanecem habilitados.

## Evidências

Consulte docs/evidencias: windows-verify.txt, linux-verify.txt, jar-persistencia.txt e demonstracao.txt. Os logs do Linux podem registrar 23/11 em UTC; no horário de São Paulo as verificações ocorreram em 22/11. Senhas e JWTs reais da demonstração não são incluídos nesses arquivos.

## Limites

A execução no Linux foi em container, sem afirmar avaliação em uma máquina Linux nativa. O workflow remoto configura verificações em Windows e Ubuntu; seu resultado deve ser consultado na aba Actions do GitHub.

Esta entrega atende à atividade de segurança e mantém um ambiente acadêmico local. Não inclui HTTPS, recuperação de senha, refresh token ou proteção automática contra tentativas repetidas. A chave de teste em src/test/resources é exclusiva de bancos em memória e nunca deve substituir a chave gerada na execução normal.
