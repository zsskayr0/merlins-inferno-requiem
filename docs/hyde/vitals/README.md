# Hyde — regeneração, fome e caça

Três sistemas pequenos que conversam entre si e nunca punem: o Hyde se cura sozinho, sente fome, caça e come o que mata. A fome não tira vida, não bloqueia a cura, o fôlego, a investida, a velocidade, o combate, a amizade nem o crescimento, e nunca faz o Hyde abandonar ou atacar o dono.

## Código

| Peça | Papel |
| --- | --- |
| `HydeVitals` | Lógica pura (sem mundo): fome 0–100, ritmo de gasto por atividade, relógio de calma pós-combate e acúmulo da regeneração. Salvo em `HydeVitals` no NBT da entidade. |
| `HydeDiet` + `data_maps/item/hyde_food.json` | Data map `merlins_inferno:hyde_food`: quanto de fome cada item devolve (e de vida, quando dado na mão). Item fora do mapa não é comida de Hyde. |
| `HydeForaging` | O ciclo de comer: procurar carne no chão, escolher presa, perseguir, comer os drops, parar saciado. Serve ao selvagem e ao domado; quem chama passa um `Host` com território, raio e tempo de perseguição. |
| `HydeEntity#liveVitals` | Lê a atividade (estado de movimento, investida, mordida, dano) e o chão (lava, Soul Lava), aplica o gasto e cura via `heal()`. |
| Tags `hyde_prey`, `hyde_prey_favoured`, `hyde_prey_minor` | Quem é presa e de que valor. |
| `/hyde vitals …` | Comandos de admin para testes. |

## Regeneração passiva

Igual para selvagem e domado, independente de fome, amizade, pelagem, dono, sela ou armadura.

| Ambiente | Ritmo (adulto de 130 HP) |
| --- | --- |
| Normal | 1 HP / 15 s |
| Lava (sobre ou dentro) | 1 HP / 7,5 s |
| Soul Lava (sobre ou dentro) | 1 HP / 5 s |

- Vale o melhor ambiente; nunca somam. O chão é lido no bloco do Hyde, no de baixo e no de apoio, então conta tanto quem anda **sobre** a lava (locomoção própria do Hyde) quanto quem está imerso.
- O ritmo escala com o HP máximo real: um filhote de 65 HP cura metade dos pontos no mesmo tempo, e um corpo maior cura mais. O tempo para encher a barra é igual para todos (de ¼ a cheio: 32,5 min no normal, 16 na lava, 10,8 na Soul Lava). Nada é instantâneo.
- **Suspensa** durante combate: mordendo, lutando, em investida (inclusive a de quem segue o dono), recuando do golpe (`hurtTime`) ou levando dano. Depois disso são **20 s** de calma antes de voltar. Hostis por perto, sem luta, não contam.
- Passa por `heal()`, que já aplica o modificador **Healing** dos traits (Resiliente +10%, limitado a 0,8–1,25). Não há sistema paralelo. A página de Atributos já mostra a linha Healing com o valor real.
- Não há bloco nem estação de cura.

## Fome

Escala 0–100, autoritativa no servidor.

| Estado (interno) | Faixa |
| --- | --- |
| Saciado | 80+ |
| Satisfeito | 50–79 |
| Com fome | 25–49 |
| Faminto | 0–24 |

Gasto base: **1 ponto/min andando**, multiplicado pela atividade e pelo tamanho (fator de 0,5 a 1,2: um filhote gasta metade).

| Atividade | × |
| --- | --- |
| Descanso (sentado, deitado) | 0,25 |
| Parado | 0,5 |
| Andando, trotando, nadando | 1 |
| Corrida, derrapagem | 1,5 |
| Escalada | 1,5 |
| Planeio, salto, pouso | 1 |
| Combate | 2 |
| Investida | 3 |

Na prática: de cheio a zero são 100 min andando, mais de 6 h descansando, e 1 h de corrida ainda deixa um terço. Um selvagem na sua rotina (média ≈ 0,4×) leva cerca de 75 min para ir de 70 a 40. O selvagem nasce com fome aleatória entre 30 e 90, então há sempre algum caçando.

- Dentro do Soul Vessel nada é simulado: a entidade não existe, e o valor volta igual.
- `HydeKin.satedUntil` e os campos `satiety_min/max` do habitat ficaram obsoletos: a fome substituiu esse relógio. Continuam lidos e salvos por compatibilidade (o `chasing()` do habitat ainda usa `satedUntil` como descanso após desistir de uma perseguição).

## Dieta

Data map `merlins_inferno:hyde_food` (`{"hunger": N}` por item). Outros mods ou datapacks acrescentam itens no mesmo arquivo.

| Item | Fome |
| --- | --- |
| Porkchop cru | 20 |
| Bife cru, carneiro cru | 15 |
| Frango cru, coelho cru | 10 |
| Porkchop assado | 25 |
| Bife assado | 20 |
| Carneiro assado | 18 |
| Frango assado, coelho assado | 15 |
| Carne podre | 5 |

- Dar comida na mão restaura **fome** e cura **¼ desse valor, no máximo 5 HP por pedaço** (porkchop 5, beef 3,75, chicken 2,5, rotten flesh 1,25; passa pelo modificador Healing). O Hyde só recusa a carne quando está cheio e sem ferimento: o clique não monta, ele vira a cara (evento `REFUSED`, clipe a cargo da sessão de animação). Cheio mas ferido, ainda aceita, pela cura. Comer sozinho (caça, carne no chão) enche a fome e cura metade do que o mesmo pedaço cura na mão (máx. 2,5 HP).
- Estilo Pou: carne que o **dono** solta a até 2,5 blocos dele é comida assim que pousa (um pedaço a cada meio segundo), com a cura da mão, se ele quiser (com fome ou ferido); carne de outros fica no chão. No perfil, soltar a carne do cursor sobre o modelo manda `HydeFeedPayload`, e o servidor alimenta pelo item carregado no menu aberto (só o dono).
- O vínculo CARE continua: no máximo uma vez a cada 10 s.
- A preferência por porco aparece no valor do item e na escolha de presa.
- A **Hyde Kibble** (crescimento) continua separada e não mexe na fome.

## Caça autônoma

### Presas

| Tag | Valor | Entidades |
| --- | --- | --- |
| `hyde_prey_favoured` | 10 | porco, hoglin |
| `hyde_prey` (resto) | 7 | vaca, mooshroom, ovelha |
| `hyde_prey_minor` | 4 | galinha, coelho |

Nunca são presa: jogadores, aldeões e NPCs, outros Hydes, armor stands, chefes (`c:bosses`), filhotes, animais com nome, presos em laço, domados ou com dono. A luta territorial continua separada (`HydeBehaviour`).

**Escolha:** `valor × risco ÷ (distância + 6)`, entre presas a até 16 blocos, com linha de visão, dentro do território e com caminho real (as 3 melhores passam por `createPath` + `canReach`).

| Personalidade | Risco aceito diante de um hostil (hoglin) | Persistência (perseguição) |
| --- | --- | --- |
| Ousado | 1,2 | 1,25 |
| Agressivo | 1,0 (e procura duas vezes mais rápido) | 1,5 |
| Curioso | 0,8 | 1,0 |
| Calmo | 0,6 | 0,8 |
| Cauteloso | 0,25 | 0,7 |

Ferido (menos de metade da vida) o risco cai a 40%; jovem adulto, a 70%. Resultado: o ousado vai no hoglin, o cauteloso pega a vaca ao lado, e uma galinha aos pés vence um porco a 30 blocos.

### Ciclo

1. Começa abaixo de **40**. Filhotes não caçam.
2. **Carne no chão primeiro** (até 12 blocos): comida do data map, sem dono ou do próprio dono, nunca algo jogado por outro jogador. Prefere o que alimenta mais e está mais perto.
3. Sem carne, escolhe presa e persegue com a navegação e o ataque existentes.
4. Matou (o golpe final ou o crédito é dele): espera os drops e come. Ignora o que não é comida e o XP.
5. Comer: chega à distância de mordida, espera o atraso de coleta, toca a animação (`eat`, com `sniff` de reserva, já que não há clipe próprio) e consome **uma unidade a cada 1,5 s**.
6. Para em **≥ 70**. A unidade que cruza 70 é comida inteira (75, não 70).
7. Volta ao que fazia: o selvagem retorna ao território se estiver a mais de 6 blocos da toca.

**Desistência:** perseguição acima do tempo do habitat × persistência, presa a mais de 24 blocos × persistência, ou fora do território. A presa fica recusada por 30 s e ele espera 15 s antes de procurar de novo. Cansado (sem fôlego) ou abaixo do limiar de recuo da personalidade, pausa.

**Disputa:** o consumo acontece na thread do servidor; o primeiro Hyde a comer leva a unidade e o segundo encontra o item menor ou já removido. Não há duplicação.

### Domados

- Botão **Allow Hunting** na página Comportamento ("Allows this creature to hunt nearby prey when hungry."). É individual e salvo, só o dono altera e começa desligado ao domar.
- Só caça em **Wander**. Stay, Follow e Guard nunca caçam. Montado, o jogador decide tudo.
- Trocar de ordem, montar ou chamar de volta cancela a caça em curso.
- Com o botão desligado, não há busca de nenhum tipo (nem carne no chão).
- Animais com nome, em laço, domados ou com dono já são protegidos. O sistema não tenta adivinhar o que é "criação" além disso.

### Prioridade

cavaleiro → ordens do dono → defesa/ameaça → sobrevivência (recuo, cansaço) → caça e comida → exploração → ócio. Levar dano interrompe a refeição e afasta o Hyde da comida por 7,5 s; ele não come sob ataque.

## Beber lava

`HydeDrinking`: como um animal bebe água, o Hyde vai até um poço de lava ou Soul Lava e bebe. É só rotina: não há medidor, não cura e não mexe na fome.

- **Quando:** de vez em quando (a cada 8–16 min) e logo depois de comer (10–45 s após uma refeição: caça, carne no chão, mão, cursor do perfil ou Hyde Kibble).
- **Onde:** fonte de lava ou Soul Lava com ar em cima, até 16 blocos na horizontal e 6 na vertical, dentro do território (selvagem) ou da área de Wander (domado). Prefere ficar na margem, em chão firme ao lado do poço; sem margem, fica sobre a lava (o Hyde pisa nela). Se já está em cima de lava, bebe ali.
- **Como:** anda até lá, para, vira o corpo inteiro de frente para o poço (12°/tick, até ficar a menos de 15°), abaixa a cabeça para a superfície e bebe por 4 s (estado `DRINK`; partículas de lava ou chama de alma e som de beber a cada segundo).
- **Quem:** o selvagem, quando não há ninguém para vigiar e ele não está caçando; o domado só em **Wander**. Stay, Follow e Guard nunca saem para beber; ordem, cavaleiro, recall ou dano cancelam.
- **Custo:** busca no máximo uma vez por segundo, pede caminho só aos 4 poços mais perto, poço inalcançável fica recusado por 1 min, e sem poço por perto o desejo some por 2 min.
- Debug: `/hyde vitals thirsty` faz o Hyde querer beber agora; `/hyde vitals` mostra fase, tempo até a próxima sede e quantas vezes bebeu.

## Comandos (admin)

```
/hyde vitals                    fome, estado, Allow Hunting, HP, calma, ritmo do chão, fase da caça
/hyde vitals hunger <0-100>
/hyde vitals health <valor>
/hyde vitals hunting <true|false>
/hyde vitals calm               pula os 20 s de espera
```

Agem no Hyde que o jogador está olhando ou montando.

## Persistência

`HydeVitals` (Hunger, AllowHunting, Calm) vai no NBT da entidade e, por isso, acompanha chunks, reinícios, troca de dimensão, Soul Vessel, crescimento, traits e troca de dono. Saves antigos sem a tag mantêm o valor inicial.

## Interface

- **HUD de montaria:** sem fome. Decisão do autor: a fome não aparece na tela durante o jogo.
- **Perfil (aba Profile):** terceira linha **Hunger** no painel de Vida e Fôlego, com ícone de coxa (`creature_profile/hunger.png`) e barra segmentada em cobre dessaturado `#B88462` (`creature_profile/hunger_bar.png`), com valor `N / 100`. As três linhas ficam 25 px uma da outra, no mesmo painel. A barra não tem animação, alerta, som nem piscar.
- **Perfil (aba Behavior):** faixa Allow Hunting abaixo das quatro ordens, com chave em pílula (cobre quando ligada). Para quem não é o dono, a chave fica apagada e o clique não envia nada.
- **Sincronização:** `HUNGER` (pontos inteiros) e `HUNTING` são dados sincronizados da entidade, gravados pelo servidor a cada tick (só trafegam quando mudam). O clique manda `HydeHuntingPayload`; o servidor só aceita do dono, com o perfil desse mesmo Hyde aberto.

## Testes

- `HydeVitalsTest` (unitário, 12): ritmos por ambiente, escala com HP máximo, atraso de 20 s, combate e investida bloqueando, fome zero sem efeito na cura, gasto por atividade e tamanho, limites e histerese 40/70, save/load, ordem de escolha de presa por distância, personalidade e condição, valores do data map e tags.
- `HydeVitalsGameTests` (no jogo, 20): cura em pedra, lava e Soul Lava; imerso em lava; Resiliente; 20 s após dano; faminto monta e investe; comida da mão restaura fome e vida, até 100, e cheio mas ferido ainda aceita; pão recusado; persistência e troca de dono; selvagem mata porco e come; carne no chão antes de matar; para em ≥ 70; dois Hydes e um item; domado em Wander com o botão ligado ou desligado; Stay não caça; ordem cancela; cavaleiro cancela; animais com nome, filhotes, em laço, aldeões e outros Hydes não são presa; o botão só obedece ao dono com o perfil aberto.

**Resultado (15/12/2026):** os 12 unitários e os 20 GameTests passam, estáveis em duas rodadas seguidas. As 5 falhas restantes da suíte (asas de rota, investida contra hostil, Soul Vessel montado, Vault da forja, exposição crítica) já existiam antes deste sistema.

Os GameTests acharam dois problemas, já corrigidos:

- **Busca no ar:** logo após surgir, num pulo ou numa queda, não há caminho possível. A busca falhava e recusava a comida que estava ao lado por 30 s. Agora só procura apoiado no chão ou em fluido.
- **Corpo largo:** com 1,35 de largura (mais com a escala), o caminho costuma parar um nó antes do alvo, e `canReach()` diz que não chega. Agora vale um caminho que termine a uma mordida do alvo.

