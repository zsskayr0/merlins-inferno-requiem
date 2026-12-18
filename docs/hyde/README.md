# Project Hyde

## Estado atual — 13/12/2026

**Gameplay e sobrevivência** · [Guia de uso e validação](gameplay/entrega.md) · [Auditoria da base anterior](gameplay/auditoria.md) · [Amostras do Minecraft](gameplay/amostras.txt). A primeira versão de sobrevivência inclui conquista de jovens no C2, vínculo, esforço, combate e equipamento removível. O Hyde é imune a dano de queda, com ou sem o patágio aberto. Os registros do protótipo abaixo descrevem o estado anterior da engenharia.

[Basalt, Quartz e Carmite](model/09_phenotypes/README.md) compartilham a [geometria Basalt](model/07_basalt/README.md) e a [biblioteca Motion 02](model/08_motion/README.md). Cada Hyde conserva sua pigmentação ao salvar. O comando de desenvolvimento aceita `/hyde devspawn` com os identificadores `basalt`, `quartz` ou `carmite`. [Prancha](model/09_phenotypes/Prancha.png) · [Cliente](model/09_phenotypes/minecraft/day.png) · [Comparativo em movimento](model/09_phenotypes/Hyde.mp4).

## Histórico anterior à integração do Basalt

**Escopo vigente: refinamento corporal 03.** A cabeça v05 e as proporções/distribuição de massa do estudo corporal 02 foram preservadas. O [estudo corporal 03](model/06_full_body/README.md) refina integração dos ombros, patas/garras, pelagem, cauda por transparência e área do patágio. Aguarda avaliação; nenhuma integração à entidade normal. A geometria completa rejeitada anteriormente permanece descartada como base artística.

A revisão craniana preservada é a **05**, com frente recuada por planos nativos, cavidades orbitais diagonais e pixels 64² mantidos na metade esquerda do atlas corporal 128 × 64. A concept art v11 continua sendo a autoridade anatômica. Além das renderizações offline, a revisão 03 tem capturas reais do Minecraft solicitadas pelo usuário, com jogador ao lado e montado. A bancada isolada usa janela oculta, sem foco ou captura do mouse; não controla a tela ou instâncias do usuário.

A primeira direção artística foi **integralmente rejeitada** pelo usuário. Geometria, textura, UV e soluções anatômicas dessa versão não devem ser usados como base da próxima. O reinício segue [o estudo de referências](reboot/reference-study.md) e [o processo de aprovação](reboot/approval-process.md).

A geometria, textura, animações, projeto Blockbench, prévias e geradores artísticos rejeitados foram retirados. A renderização atual é **somente um prisma cinza de depuração**, com as dimensões da hitbox, para manter a engenharia testável. Não é uma proposta anatômica e não possui patágio, rosto ou movimento visual de membros. Os estados físicos continuam visíveis no indicador de depuração.

As três propostas da [Etapa 2](explorations/02/README.md) foram integralmente rejeitadas e permanecem exclusivamente como histórico. A direção vigente é a [v11 aprovada](concept/03a/README.md): corpo ursino, cauda, orelhas longas, sem chifres, dentição exposta, olhos vermelhos e extremidades de pele escura/garras angulosas. O patágio liga exclusivamente membros dianteiros e flancos, com posteriores livres. Após a [investigação e prova no Minecraft](technology/mesh-feasibility.md), o usuário descartou a abordagem híbrida por direção artística e escolheu **cubos rotacionados e planos transparentes nativos**, com textura preliminar autorizada. A [reconstrução completa anterior](model/03b/v3_native/README.md) foi posteriormente rejeitada. A cabeça aprovada por seções cranianas e mandibulares é preservada no estudo corporal, mantendo o nariz pintado nas superfícies faciais e os dentes em blocos separados de espessura zero/UV própria, inspirados no Scourge Beast. Nenhuma proposta artística ou dependência experimental foi integrada ao runtime normal.

A engenharia foi preservada: entidade `merlins_inferno:hyde`, hitbox experimental, montagem de desenvolvimento, física terrestre, aceleração, inércia, frenagem, drift, salto, planagem descendente limitada, aterrissagem, sincronização de intenções/pose e depuração. O componente `CreatureBond` mantém propriedade e o estágio inicial Uneasy em NBT. Não existe progressão de Friendship ou domesticação de sobrevivência implementada.

O checkout real é Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21 / GeckoLib 4.8.4 / namespace `merlins_inferno`. O documento recebido menciona uma plataforma anterior; o desenvolvimento segue o checkout atual. A prova técnica anterior e a prévia artística corporal atual tiveram execução expressamente solicitada/autorizada pelo usuário. A revisão corporal 03 foi conferida offline e no Minecraft por bancada isolada; o modelo normal continua sendo o proxy cinza.

## Teste de desenvolvimento

Em um jogo já aberto pelo usuário, com permissão de operador:

1. `/hyde devspawn` cria o indivíduo de teste vinculado ao operador. Esse comando é um bypass de desenvolvimento, não domesticação.
2. Clique direito para montar. Use WASD para andar. Avance com W e toque no Ctrl esquerdo para correr até soltar W ou frear. Também pode segurar Ctrl antes de avançar. Use Shift esquerdo para fazer drift em uma curva e Alt esquerdo para frear. S freia e permite marcha à ré em baixa velocidade. Clique com o botão esquerdo para morder. Caps Lock liga o cruzeiro na marcha atual (andar, trote, corrida, disparada ou investida): perto de 40 de stamina ele cai para o trote e volta à marcha em 100; só para se ficar exausto. Caps Lock, S ou o freio desligam.
3. Segure R por meio segundo para desmontar. Soltar antes cancela a saída. Os atalhos ficam na categoria Hyde em Controles. Sem uma tecla específica para o patágio, aperte pular de novo no ar para planar.
4. `/hyde status` mostra estado, velocidade, aderência, orçamento de planagem, abertura, vínculo e vida. Há um indicador de estado/velocidade enquanto montado.

Parado, olhe ao redor livremente. Em movimento, segure o botão direito para manter o rumo enquanto olha ao redor. Solte para voltar a conduzir com a câmera.

Em Follow e Guard, o Hyde acompanha o dono e para a cerca de 3 blocos. Ele acelera do passo para o trote, a corrida e a disparada conforme aumenta a distância. Em descidas com linha de visão livre, pode planar até se aproximar. Com pouco fôlego, reduz o ritmo.

Ao teleportar ou trocar de dimensão, o dono chama os Hydes em Follow ou Guard para perto. Se a distância ultrapassar 100 blocos no percurso normal, o Hyde tenta reaparecer a 30 blocos e segue o restante do caminho. O servidor procura chão firme e espaço livre em áreas carregadas e repete a tentativa se necessário. Stay, montaria ocupada e coleira impedem a transferência.

Na escalada, o embalo de entrada diminui até 3,7 b/s. Em paredes altas, solte as direções ou segure o freio para parar completamente. O Hyde gasta 4 pontos de fôlego por segundo em movimento e 1 por segundo parado. Ao soltar as teclas, perde o embalo e retoma a escalada na velocidade de manobra.

Ao zerar o fôlego, o Hyde cai arranhando a parede. Ele mantém a postura de escalada até tocar o chão ou perder contato com a superfície.

Montado, pressione F7 para alternar entre as distâncias em terceira pessoa curta (4,5 blocos), média (7), distante (10) e a perspectiva anterior. O mouse controla a direção da câmera. Ao desmontar, a visão anterior volta automaticamente. F5 retoma o controle manual da perspectiva.

Na água, o Hyde montado nada a 5 blocos/s e gasta 1 ponto de fôlego por segundo. Segure Ctrl para nadar a 10 blocos/s e gastar 6 pontos por segundo. Ao esgotar o fôlego, volta ao nado padrão. Pare de nadar e deixe o Hyde boiar na superfície para recuperar 1 ponto por segundo.

Ao parar, o Hyde mostra cansaço abaixo de 60% de fôlego para Potente, 50% para Equilibrado e 40% para Patas leves. A versão extrema só aparece com o fôlego zerado. Assim que recuperar qualquer fração de fôlego, o Hyde volta à versão padrão em repouso até chegar a 90%. Mover-se interrompe a pose de recuperação e parar antes desse limite a retoma. A câmera inclina nas curvas e nos deslocamentos laterais, com maior intensidade na planagem.

Segure e solte Espaço para saltar. A carga é contínua: um toque dá 2 blocos e um segundo segurando dá 8; a barra fica cheia se continuar segurando. Há 5 ticks de tolerância ao sair de uma borda e para um toque dado pouco antes do pouso. O salto preserva a velocidade horizontal até o pouso em terreno livre. Ao planar, o Hyde acelera gradualmente até 5 blocos/s acima da velocidade de disparada.

O Hyde pode recuar sob um teto baixo se o corpo dele couber. O cavaleiro ainda pode sofrer sufocamento. A domesticação usa o sistema de animais do Minecraft e preserva o vínculo de mundos antigos. Golpes e projéteis atribuídos ao dono não ferem seu Hyde.

| Segurando | Altura | Tempo no ar em piso plano |
| --- | --- | --- |
| Toque (até 0,1 s) | 2 blocos | 0,32 s |
| 0,55 s | 5 blocos | 0,67 s |
| 1 s ou mais | 8 blocos | 1,32 s |

Saltos curtos são rápidos e secos; os longos flutuam mais. Só o arco vertical muda com a carga.

No ar, use WASD para corrigir a trajetória, Ctrl com W para acelerar e Alt para frear. Soltar as teclas de movimento preserva o impulso. Os valores da tabela são teóricos, sem obstáculos nem planagem.

Em terreno plano, sem armadura ou modificadores, todo Hyde corre a 24 blocos/s; o trait Atlético leva a 25,2, o único que muda a velocidade máxima. A investida chega a 1,4 vez a corrida. A pelagem é independente de personalidade e traits ([individualidade](individuality/README.md)). O Hyde é imune a fogo e caminha sobre blocos-fonte de lava. A imunidade a fogo não se estende ao cavaleiro.

`/summon merlins_inferno:hyde` e o Ovo Gerador de Hyde (`merlins_inferno:hyde_spawn_egg`) criam um Hyde selvagem. No criativo, use a Alma da Servidão para domesticá-lo e use-a novamente para avançar um estágio de vínculo por vez.

## Limites da engenharia

- Física simulada no servidor; cliente envia apenas intenções limitadas. Sem predição local: responsividade sob latência ainda requer teste real.
- Drift redireciona momentum sem turbo; velocidade de referência de corrida é 0.70 bloco/tick (14 b/s), sem balanceamento final.
- A partir de Friends, o salto de carga cheia abre o patágio automaticamente no início da descida. O comando manual abre o patágio ainda na subida sem cortar o salto. Se você o fechar, ele continua fechado até o próximo comando. Os demais saltos continuam manuais.
- Abrir a membrana mantém a descida de pelo menos 0,12 bloco/tick. A planagem não tem limite de duração.
- Inputs expiram em dez ticks; servidor valida passageiro, propriedade e valores finitos. Pacotes vanilla de posição do veículo não são o canal de controle.
- Há aderência experimental por superfície e resistência à lentidão do Mire Soil. Quicksilt continua perigoso; fluidos usam comportamento vanilla, sem especialização aquática.
- Degraus de até um bloco usam colisão vanilla. Não há sistema avançado de encostas. Colisões interrompem o drift; nenhum bloco é destruído.
- A colisão é um prisma quadrado de 1.35 × 1.55. Futuras proporções, membrana e assento precisam de validação conjunta após aprovação anatômica.
- Já existem investida, conquista do jovem com rendição, [personalidade e traits](individuality/README.md), fôlego e exaustão, armaduras e sela, e a [ecologia selvagem](ecology/README.md) com tocas, famílias e reprodução vivípara. Também existem [regeneração passiva, fome e caça autônoma](vitals/README.md). Também existem fases de crescimento por idade, [reprodução de Hydes domados](ecology/README.md#reprodução-de-hydes-domados) e loot. Continuam pendentes: genética além da pelagem, treinamento, inventário de carga e sons próprios. Poses ou nomes de estados não significam sistemas implementados.
- **Decisões fechadas (18/12/2026):** a Alma da Servidão é só do criativo, sem receita nem drop, por decisão. As armaduras do Hyde são só demoníacas; a próxima é a de Zeremythium, quando o material entrar no mod. As variantes Brute, Strider e Glider foram descartadas. Os números da ecologia estão aprovados. Os Hydes começam no C2.

## Validação realizada antes do reinício artístico

Compilação Java e processamento de recursos passaram. **16 testes JUnit** de matemática de locomoção e persistência de vínculo passaram, incluindo aceleração limitada, ausência de vantagem diagonal, frenagem/marcha à ré, drift, preservação do salto, impossibilidade de salto aéreo adicional, descida obrigatória, orçamento de planagem não renovável no ar, aterrissagem, aderência no gelo, valores inválidos e NBT.

```powershell
.\gradlew.bat compileJava test --tests '*HydeLocomotionTest' --tests '*CreatureBondTest' processResources --offline
```

Esses resultados não validam qualidade visual, sensação de controle, colisões de montaria em corredores, multiplayer real, proteção ao desembarcar nem desempenho em jogo. Cliente, servidor e GameTest dependem de permissão explícita para execução.

As notas `task-Wyverns.md`, a documentação de Wings/Wyverns/Halo, a nota Oblivion e documentação local das dimensões foram consultadas. Há decisões antigas divergentes sobre C3 e asas; o pedido atual e o design do Hyde estabelecem Hyde antes das Wyverns e utilidade terrestre persistente. Não foram alteradas as notas do Ecos.
### Descanso e passeio

Com a mão vazia, use Shift + botão direito para abrir a ficha do Hyde. Segure o botão direito para abrir a roda de ordens: Stay, Follow, Guard (a partir de Friends) e Wander. Em Stay, o Hyde senta após 2 segundos se ainda estiver em pé e deita após cerca de um minuto ou quando o dono passa de 24 blocos.

| Vínculo | Dono volta a 8 blocos | Troca de ordem | Sentar / deitar fora de Stay |
| --- | --- | --- | --- |
| Uneasy | Mantém postura | Mantém postura | 20 s / 120 s |
| Tolerant | Mantém postura | Senta | 10 s / 90 s |
| Friends | Senta | Senta | 5 s / 45 s |
| Loyal | Senta | Senta | 3 s / 24 s |
| Bonded | Senta | Fica em pé | 2 s / 12 s |

Os tempos contam desde a parada. A partir de Friends ele também pode se levantar espontaneamente perto do dono. Descansar preserva a ordem ativa. O Hyde se levanta para andar ou lutar em qualquer nível de vínculo.

Em Wander (Passear), escolhe destinos em um raio de 16 blocos do ponto da ordem, com pausas entre caminhadas. A área acompanha o último desembarque. Assim como em Stay, ele fica no mundo quando o dono teleporta.

