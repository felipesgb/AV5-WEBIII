# Requisitos da ATVV

Base utilizada: AV4-WEBIII. Enunciado recebido: atividade prática ATVV, professor Gerson Penha. Exemplo consultado: https://github.com/gerson-pn/atvv-autobots-microservico-spring.

| Requisito | Entrega |
|---|---|
| Clientes por loja com documentos, telefones e endereço | clientes-api; inclui nome social, perfis e e-mails, sem credenciais |
| Funcionários por loja com informações completas | funcionarios-api; inclui os perfis de trabalho e não duplica pessoas com múltiplos perfis |
| Serviços e mercadorias disponíveis por loja | catalogo-api; dados, valor, cadastro, estoque, fabricação, validade e fornecedor |
| Serviços e peças vendidos num período | vendas-api; vendas entre início e fim inclusivos e seus itens completos |
| Veículos atendidos por loja | veiculos-api; seleciona pelos atendimentos registrados e inclui seus dados |
| Uma API por microsserviço REST | Cinco módulos, aplicações, controladores, JARs, portas e serviços Compose independentes |
| Autenticação e autorização JWT | Resource Server em cada API; assinatura e claims locais, confirmação da identidade atual e autorização na origem |
| Comunicação entre programas | HTTP com o mesmo JWT; nenhuma API de consulta lê o banco |
| Continuidade do AutoManager | Cadastros e 102 testes da AV4 preservados; nova projeção protegida e data de cadastro de serviço |

A visão integral pertence ao administrador. Gerentes ficam restritos à própria loja e aos usuários que já poderiam gerenciar na AV4. As novas rotas não expõem dados de administradores através de perfis CLIENTE misturados. Funcionário legado é incluído na visão integral, mas não ganha permissão de login apenas por esse perfil.

Datas de cadastro ausentes em serviços antigos permanecem desconhecidas. A atividade anterior não guardava preços históricos ou quantidades por item da venda: a API identifica os valores como catálogo atual e não cria totais financeiros históricos sem dados que os sustentem.
