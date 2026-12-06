# Validação da AV5

Verificações realizadas em 6 de dezembro de 2026. Base: código da AV4-WEBIII, sem carregar seu histórico Git.

| Verificação | Resultado |
|---|---|
| Reactor Maven no Windows, JDK 17 | 157 testes, nenhuma falha, erro ou teste ignorado |
| Reactor Maven em container Linux, JDK 17 | 157 testes aprovados; BUILD SUCCESS |
| Compatibilidade herdada | Os 102 testes da AV4 continuam aprovados |
| Projeções de integração | 24 casos: dados completos, empresa, perfis misturados, catálogo, período e veículos atendidos |
| Biblioteca das APIs | 21 casos: JWT, claims, revogação, autorização, HTTP, paginação e indisponibilidade |
| Cinco aplicações | Dois testes por módulo, incluindo exigência de JWT e ausência de login público próprio |
| Execução nativa Windows | Seis JARs iniciados e encerrados pelos scripts, com portas liberadas após o encerramento |
| Integração HTTP nativa | 75 respostas verificadas, com dados criados por HTTP em duas empresas |
| Integração HTTP em containers Linux | Os mesmos 75 resultados aprovados |
| Recuperação em Docker | Origem parada: 503 nas cinco APIs; dados H2/JWT preservados após reiniciar; clientes-api reiniciado independentemente |
| Demonstração PowerShell | Criação de exemplos e cinco consultas aprovadas |

Os testes de recuperação não excluem volumes. As APIs nunca usam uma conta administrativa técnica para substituir o token recebido e nunca consultam diretamente o H2.

As credenciais de teste são fictícias. A chave e a senha geradas para a execução local ficam em `.env`, ignorado pelo Git. Nenhuma senha ou token real é incluído nas evidências.

As evidências da AV5 ficam em `docs/evidencias/av5-*`; os documentos históricos foram preservados como referência. O workflow verifica Windows, Ubuntu 24.04, seis processos nativos no Windows e integração/recuperação em containers no Linux.

Limites do modelo herdado: os cadastros não oferecem preço histórico ou quantidade por item vendido; valores de vendas são identificados como catálogo atual. Data de cadastro de serviço antigo, quando desconhecida, permanece nula. O acesso completo pertence ao administrador; a visão do gerente respeita loja e perfis gerenciáveis.
