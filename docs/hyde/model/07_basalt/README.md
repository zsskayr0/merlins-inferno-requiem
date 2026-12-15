# Hyde · Basalt

[Projeto do Blockbench](hyde_basalt.bbmodel) · [Antes e depois](comparacao.png) · [Movimento](movimento.gif) · [Referências lado a lado](referencias.png) · [Minecraft](minecraft.png)

![Comparação entre o estudo 03 e o Basalt](comparacao.png)

As duas primeiras linhas usam a mesma câmera e escala por par. A última usa o mesmo recorte das capturas do jogo. À esquerda está o estudo corporal 03, apresentado pela entidade de demonstração. À direita está o novo Basalt em `merlins_inferno:hyde`. Antes da revisão essa entidade carregava apenas um volume cinza de colisão. O estudo 03 usava outro assento em sua demonstração.

## Leitura do original e revisão

| Região | O que acontecia no estudo 03 | Decisão na revisão |
| --- | --- | --- |
| Perfil | A linha inferior do tórax terminava num degrau. Braço, peito e pescoço pareciam três faixas paralelas. A cintura estreita e a cauda quase retilínea alongavam o conjunto. | Conservei a frente pesada. Inclinei o esterno contra o braço, recuei o cotovelo e baixei a primeira curva da cauda. O volume volta a subir só na ponta. |
| Frente | As orelhas desapareciam atrás da linha do crânio. A boca era o ponto mais claro e os dentes formavam uma fileira de altura quase constante. | Alarguei a base das orelhas e abri os pavilhões para trás. A sobrancelha faz sombra sobre o olho oblíquo. Os caninos cruzam o lábio, com espaço escuro entre grupos de incisivos. |
| Pelagem | O mesmo recorte de UV em partes com orientações diferentes fazia as manchas mudarem de tamanho e sentido. Uma faixa clara seguia a quina do ombro como uma placa. | Desenhei grupos de pixels próprios para face, nuca, escápula, flanco, coxa, punho e cauda. Mechas com transparência quebram o limite do ombro e terminam antes da palma. A pele é mais quente e a queratina tem luz estreita. |
| Apoios | A palma fina e as garras de uma só projeção sumiam em ângulos baixos. Faltava uma articulação entre canela e apoio traseiro. | Três dedos visíveis por pata, em lugar dos quatro da ilustração. Cada garra tem perfil e dorso. Separei joelho, jarrete e pé. As palmas dianteiras são maiores. |
| Montaria | A demonstração antiga sentava o jogador acima e mais atrás do assento real. Isso escondia a interferência com a cernelha. | Modelei o dorso ao redor do assento existente. A pose vanilla ainda esconde parte das pernas do cavaleiro na pelagem. |
| Planagem | A abertura dependia de trocar a geometria. Em vista superior algumas linhas da membrana passavam do contorno. | Os mesmos braços abrem o patágio no mesmo rig. A borda tem dois arcos e recortes definidos no alfa. As nervuras acabam dentro da pele. |

A [v11](concept-v11.png) e o pedido atual prevalecem sobre a proposta anterior do Game Design sobre chifres e ligação aos posteriores. Mantive o perfil de predador terrestre que usa o impulso para planar. Só o fenótipo Basalt foi trabalhado.

## Referências examinadas

A [prancha comparativa](referencias.png) usa projeção ortográfica e luz comum. Ajustei a escala por criatura. O Night Fury está enquadrado no corpo. Em Book of Dragons examinei as geometrias e os rigs Fauna decodificados de `originais/decodificado/dragons`, incluindo seguidores de vértice, UVs e curvas de animação, junto com os projetos de `mobs/dragons`. Os tons quadriculados das bases genéticas de Gronckle e Speed Stinger vêm das texturas sem composição do jogo. Em Bloodborne conferi os arquivos de geometria do JAR Alpha 3.0, os projetos, os atlas e as animações em `mobs`. A pose de repouso é aproximada. Nenhuma peça ou textura de referência entra no Hyde.

- **Night Fury** distribui a curva do pescoço entre seções curtas, mantendo uma testa contínua. O olhar concentra cor num animal escuro. A membrana original acompanha vários ossos por vértice. O Hyde usa sobreposição de volumes no pescoço e um pivô comum para cada braço e sua membrana.
- **Gronckle** encaixa a cabeça muito perto do tórax. O contorno grande se sustenta mesmo quando a perna encobre a frente do corpo. No Hyde, o pescoço entra no peito e as mechas interrompem a borda lateral do braço.
- **Speed Stinger** separa a extensão do pé do balanço da perna. Essa independência ajudou a decidir onde dobrar o jarrete.
- **Rabid Dog** expõe a alternância de ângulos do cotovelo ao punho. Aproveitei o ritmo, com mais massa acima e palmas mais pesadas. **Giant Rat** mostra como uma orelha inclinada e alguns recortes dorsais mudam uma silhueta baixa.
- **Scourge Beast** usa a separação entre maxilar claro e pelagem escura para preservar a expressão à distância. **Cleric Beast** organiza o pelo em leques de comprimentos desiguais. Reservei os recortes mais longos para a garganta e a cauda para evitar uma juba.
- **Maneater Boar** divide o tronco em seções, mas a gradação das costelas e do ventre continua sobre as juntas. Essa foi a referência mais útil para tirar o aspecto de ombreira da primeira tentativa.

## Rig e entrega

[Geometria](hyde.geo.json) · [Atlas Basalt](hyde.png) · [Máscara emissiva](hyde_glowmask.png) · [Animações](hyde.animation.json)

O `.bbmodel` contém a textura e os 14 clipes. No Blockbench, selecione **Animate** e depois **glide** para abrir ou **idle** para recolher. A seção “Unsaved” agrupa os clipes internos sem caminho externo vinculado. Os arquivos de jogo estão separados na pasta. O editor usa os sinais opostos aos do JSON Bedrock nas rotações X e Y. Isso já foi convertido no projeto editável.

- `root > body > spread_L/R` conduz, em cada lado, `front > forearm > hand` e `patagium`. Em repouso o plano fica comprimido dentro do tronco. Ao saltar há tensão parcial. O giro do ombro abre o braço, e a escala local estende o plano da axila ao punho e ao flanco. A marcha terrestre mantém a membrana guardada.
- `body > pelvis > hind > shin > hock > foot` deixa os posteriores livres. A pelve conduz também os quatro segmentos da cauda. `body > neck > head` conduz mandíbula e orelhas separadas. `saddle_anchor` permanece em (0, 23.2, 2), com `armor_anchor` reservado. Sem equipamento novo.
- Os arquivos em `assets/merlins_inferno` conservam os caminhos do modelo, da textura e dos clipes existentes. `HydeRenderer` usa a camada emissiva nativa do GeckoLib. Nenhum controlador, atributo, sistema de vínculo, hitbox, protocolo ou dado salvo foi alterado. Os [originais do mod](original/) permitem reverter os cinco arquivos anteriores e retirar a nova máscara. A pasta raiz do estudo 03 permanece intacta.

## Conferência

**Blockbench** · [Repouso](blockbench/repouso.jpeg) · [Perfil](blockbench/perfil.jpeg) · [Detalhe](blockbench/detalhe.jpeg) · [Abertura dos braços](blockbench/patagio_superior.jpeg) · [Ombro antes do último ajuste](blockbench/estudo_intermediario.jpeg)

**Minecraft sem shaders** · [Escala](minecraft/jogador_ao_lado.png) · [Montado](minecraft/jogador_montado.png) · [Repouso](minecraft/basalt.png) · [Face](minecraft/face.png) · [Planagem](minecraft/patagio_aberto.png) · [Dorso](minecraft/patagio_superior.png) · [Ventre](minecraft/patagio_inferior.png) · [Após pousar](minecraft/apos_pouso.png)

Capturas do framebuffer em mundo plano isolado, luz do dia, jogador real, escala 1. O teste posicionou a montaria em altura com pedido de planagem já ativo. O movimento e o pouso passaram pela entidade normal. O [registro do cliente](minecraft/result.json) mostra IDLE com abertura 0, GLIDE com 1 e IDLE com 0 após o pouso. A [bancada anterior](antes/result.json) foi rodada de novo para comparação. Ambiente testado em Minecraft 1.21.1, NeoForge 21.1.249 e GeckoLib 4.8.4. Foram aprovados 14 testes de locomoção e 2 de vínculo. A geometria Bedrock 1.12 e os clipes 1.8 usam apenas recursos nativos. Não houve execução em Forge 1.20.1.

O [GIF](movimento.gif) é uma prévia 3D offline dos clipes com câmera e transições de demonstração. Ele permite observar os apoios, a flexão, a abertura e o recolhimento. Não reproduz a velocidade de deslocamento do jogo.

## Julgamento final

A frente, as orelhas e os olhos já identificam o Hyde na escala do jogador. A pose montada e a vista de cima deixam claro como ele plana. Eu apresentaria o modelo e a textura como estudo de criatura jogável. Ainda não colocaria a animação no mesmo nível de acabamento do Night Fury.

A membrana é plana e perde largura aparente de perfil. Os planos das orelhas e garras também afinam vistos de quina. Os ciclos usam tempo fixo e não têm correção de contato com o terreno. Pode haver deslizamento durante aceleração e pequenas interseções entre mechas e membros em poses extremas. A conferência em jogo cobriu repouso, montagem, planagem e retorno ao solo. Corrida e marcha foram avaliadas em prévia 3D. Curvas fechadas, impacto e transições de combate ainda precisam de avaliação em percurso.

