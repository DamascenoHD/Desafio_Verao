# Projeto: PPTNC Poke Deck

## Resumo: Resumo das fases de entrega do projeto com checkpoints de validação humana.

Em cada arquivo de sprint, você deve necessáriamente detalhas minisciosamente quais validações humanas precisam ser feitas para validar a entrega e então partir para a próxima sprint.

** Importante: ** Realizar um commit, tag e push to remote do projeto após a validação de cada sprint.

## Sprints:

    1. Setup inicial: Arquivos de configuração, instalação de frameworks, criação de dockerfiles e setup de CI/CD.
        - Entregável: codebase inicial, repositório configurado e ambiente pronto para desenvolvimento.

    2. Mock Webservice: Asset do webservice (BFF) com toda a documentação Swagger entregue, com métodos mockado (sem lógica real). O endpoint deve ser deployável.
        - Entregável: build & e run do webservice para analise e conferência humana dos endpoints.

    3. Mock Frontend: Asset do frontend com as telas protótipo de todas as áreas da app, ainda sem autenticação.
        - Entregável: telas visualmente fieis ao resultado final para validação e a ajustes humanos.

    4. Autenticação e Gestão: Telas internas protegidas por login.
        - Entregáveis:
            - Todo o mecanismo de autenticação pronto e testável.
            - Sistema possível de login com o usuário admin.
            - Tela de gestão dos usuários pronta e funcional.

    5. Home: Tela de visualização de usuários online, banco de horas, calendário e conteúdos mais estudados.
        - Entregáveis:
            - Visualização do calendário do usuário (ainda que vazios)
            - Todo a funcionalidade iniciar estudo, escolher conteúdo e finalizar completa e funcional.
             
    6. Adicionar conteúdo: Adição de conteúdos ao catálogo. (Só o adm tem acesso)
        - Entregáveis:
            - Adicionar e remover conteúdo de estudo. 

    7. Detalhes: Lógica de proteção
        - Entregáveis:
            - O usuário deve ser "desligado" após uma seção se 2 horas de estudo, caso ele deseje continuar estudando ele precisa iniciar uma nova seção de estudo. Ele deve ser avisado desse desligamento, portanto é importante ter um aviso sonoro e aparecer a mensagem na tela.

    8. Mecanismo de Bloquei: Todo o mecanismo de bloqueio.
        - O usuário terá direito a um bloqueio por mês. Ele pode acumular eles. Lembrando que sábado e domingo não devem ser descontados do banco de horas, logo só faz sentido que o sistema permita que o bloqueio seja usado dias de semana. O bloqueio obviamente é usado automaticamente pelo sistema, quando o usuário tiver com -2 horas, um bloqueio é gasto e ele fica com 0 horas, se salvando.

    9. Polimento e ajustes gerais.
        - Entregável: eventuais ajustes e aperfeiçoamentos que não tenham sido citados nas sprints anteriores.

    10. Hardening e Prontidão para Produção (Pós-Revisão Adversarial).
        - Entregáveis:
            - Autenticação migrada para Cookies HttpOnly.
            - Mecanismo de Vault para integridade de dados.
            - Menu Mobile funcional.

    ## DETALHAMENTO
Planejador: Crie os arquivos de planejamento de sprint conforme definido em documento anterior. Faça isso de forma iterativa com o humano, declarando sua visão sobre cada sprint e aguardando a confirmação antes da criação do arquivo. Essa é a última especificação antes do desenvolvedor, então seu detalhamento precisa ser minucioso no nível de desenvolvimento para que não haja interpretação vaga das tasks e implementação que serão realizadas. Todo o contexto refinado aqui é importante.
Programador: Siga o desenvolvimento passo a passo com o humano. No final de cada sprint, você deve instrui-lo de como validar por conta própria os entregáveis de cada sprint.