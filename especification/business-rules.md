# Projeto: Desfio Cuiudo

## Resumo: Um programa de competição em que os alunos coseguem registrar horas de estudo e acompanhar por quantos dias seguidos estudaram.

# Mecânica e funcionamento
    a) Fluxo Comum

        1. A única tela acessível sem login é a própria tela de login, nela deve haver um botão que leva para a tela de cadastro. Todas as demais são área-logada.

        2. Home: aqui o usuário pode visualizar:
            - Calendário que marca os dias que estudou
            - Banco de horas acumuladas
            - Tabela com usuários online e há quanto tempo estão estudando e o que estão estudando.
        
        3. Detalhes:
            - Na home deve haver um botão para o usuário registrar o início do estudo e ao fim da seção finalizar.
            - Ele deve poder escolher qual contéudo vai estudar com base nos conteúdos cadastrados no banco de dados.

    b) Usuario master
        1. Um usuário Master já nasce junto com o sistema.
            - Usuário e senha padrão: admin/admin
        2. Só o usuário Master tem acesso a tela de adicionar e remover usuário e conteúdo. Além disso ele também tem acesso a tela de remover horas de usuários que esqueceram de desligar a seção.

    c) Regras:
        1. Todos os dias serão descontados de todos os usuários 2 horas do seu banco de horas, às 23:59:59.
        2. Um usuário que ficar com saldo negativo perderá o desafio caso não tenha uma carta de bloqueio. Todos os usuários começam com 3 cartas de bloqueio. Logo, uma carta de bloqueio soma +2 no banco de horas quando o usuário chega a -2. 
        3. O usuário pode acumular horas, se fizer 4 horas em um dia, pode fazer 0 horas em outro sem ser prejudicado.
        4 . Aos sábados e domingos as horas não são descontadas.

## DETALHAMENTO
    Crie o arquivo business-rules-details.md com todos os pontos descritos aqui em um nível de profundidade adequado para iniciar o desenvolvimento, incluindo querys, modelagem de tabelas e toda informação necessária para início do código. Qualquer dúvida, conflito ou risco deve ser apontado nesse documento.