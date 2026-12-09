# Projeto: Desafio Cuiudo

## Resumo: Projeto para que seja possível fiscalizar quem está cumprindo o desafio cuiudo com 2 horas de estudo diária.

** IMPORTANTE: ** Toda interface e resultados da API deve conter somente elementos de texto em PT-BR.

## Referências:

    - Logotipo do grêmio da Engenharia de Computação: ./especification/files/logo_quadrado.jpg

## Telas

    1. Login: Login simples, padrão de usuário e senha.
        - Referência: ./especification/files/wireframe1.png

    2. Home: onde o usuário consegue visualizar os dias que ele estudou e quais ele gastou um bloqueio de ofensiva. Dias estudados são marcados como verde, dias em que ele não estudou mas tinha horas guardadas no banco de horas são marcados como amarelo e dias em que ele gastou um bloqueio são marcados como vermelho. Caso ele perca o desafio, tendo horas negativas no banco, o dia em que ele perdeu o desafio é marcado com uma caveirinha e ele não consegue mais participar do desafio.
    Na home o usuário também consegue:
     - visualizar horas acumuladas
     - visualizar os 3 conteúdos mais estudados por ele e suas respectivas quantidades de horas
     - visualizar os usuários estudando no momento, há quanto tempo estão estudando e qual conteúdo estão estudando.
     - deve haver um botão: "Iniciar estudo"
     -- o botão iniciar estudo abre um modal em que o usuário consegue selecionar o conteúdo que irá estudar. O botão deve ficar bem acima da tabela de usuários online.

        - Referência: ./especification/files/home.jpg

    5. Se o usuário for admin, ele terá um link e uma tela adicional onde pode poderá adicionar novos conteúdos
        - Não é necessário wireframe para essa tela.

    6. Use sempre que possível imagens com boa resolução.

## DETALHAMENTO
    Crie o arquivo layout-details.md com todos os pontos descritos aqui e em todos os demais documentos em um nível de profundidade adequado para iniciar o desenvolvimento do projeto, incluindo textualmente componentes, cores, look'n feel, posição dos objetos e detalhamento das telas. No fim, gere uma imagem de alta resolução para cada wireframe com uma prévia do layout: nome do arquivo previa{n}.png. Qualquer dúvida, conflito ou risco deve ser apontado nesse documento.