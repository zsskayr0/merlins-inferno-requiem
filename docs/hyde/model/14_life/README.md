# Hyde: vida e expressão

145 clipes: 38 dos 40 aprovados, sem alteração, e 107 feitos depois. `exhausted` e `exhausted_extreme` foram refeitos a pedido; os originais estão no backup. Gerado por `scripts/hyde/life_catalogue.py`; não edite à mão.

- **Projeto:** `Hyde_Animations_V2.bbmodel` (modelo, rig, textura e todos os clipes)
- **Prévia:** `viewer.html`, abre direto no navegador
- **Pesos:** `assets/merlins_inferno/hyde/pools.json`, ajustáveis sem recompilar os clipes
- **No jogo:** `/hyde animation play <clipe>`, `next`, `previous`, `stop` e `/hyde animation` (lista), no Hyde montado ou no mais próximo em 8 blocos

## Como a escolha funciona

Cada entrada tem um peso base, multiplicado pelas etiquetas que valem para o indivíduo: personalidade, traits, idade,
amizade, `wild` ou `tame`, e a situação (`near`: dono a menos de 4,5 blocos; `tired`; `ridden`; `equipped`; `night`).
Os dois últimos gestos ficam fora do sorteio. Postura, mordida ou aviso que acabou de sair vale um quarto.

Tudo roda no cliente, a partir do que já era sincronizado. Movimento, combate e ordens têm prioridade e interrompem
qualquer gesto na hora. Nada aqui altera velocidade, hitbox, dano ou amizade.

As tabelas mostram a chance, em %, de um adulto domado, na amizade Friends e com o dono por perto. Onde a amizade decide,
a tabela mostra os cinco estágios para um Hyde Calm. A última coluna traz os fatores aplicados a qualquer Hyde.

## Listas e probabilidades

### Postura em pé (`stand`)

Parado. Troca a cada 20 a 50 s.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `idle` | 33 | 39 | 40 | 40 | 63 |  |
| `idle_proud` | 57 | 8 | 8 | 8 | 12 | bold ×9; young_adult ×1.4; adult ×1.3; baby ×0.3; uneasy ×0.6 |
| `idle_hipshot` | 7 | 47 | 3 | 2 | 13 | calm ×6; senior ×2; sluggish ×1.6; cautious ×0.2; aggressive ×0.4; restless ×0.4; baby ×0.2; **nunca** ridden |
| `idle_tense` | 3 | 3 | 45 | 3 | 5 | aggressive ×14; uneasy ×1.8; bonded ×0.5; senior ×0.7; **nunca** baby |
| `idle_wary` | 1 | 4 | 4 | 48 | 6 | cautious ×12; wild ×1.8; uneasy ×2; loyal ×0.6; bonded ×0.4; bold ×0.2; **nunca** ridden |

### Postura deitado (`lie`)

Deitado e acordado. Troca a cada 20 a 50 s.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `lie` | 29 | 32 | 40 | 21 | 30 |  |
| `lie_watch` | 47 | 16 | 40 | 62 | 45 | cautious ×3; bold ×1.6; wild ×1.5; calm ×0.5; curious ×1.5 |
| `lie_chin` | 24 | 52 | 19 | 17 | 24 | calm ×2; senior ×1.8; aggressive ×0.6; restless ×0.5; tired ×2 |

### Como dorme (`sleep`)

Depois de um tempo deitado (relógio `doze`). Dorme de 80 a 240 s por vez.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `sleep_chin` | 48 | 36 | 53 | 62 | 42 | cautious ×2; aggressive ×1.6; equipped ×1.6; wild ×1.5 |
| `sleep_side` | 29 | 35 | 20 | 4 | 25 | bonded ×2.5; loyal ×1.6; calm ×1.6; baby ×1.8; cautious ×0.2; uneasy ×0; **nunca** equipped |
| `sleep_curl` | 23 | 29 | 27 | 35 | 33 | baby ×2.2; child ×1.6; cautious ×1.4; bold ×0.6 |

### Gestos em pé (`ambient_stand`)

Entre um e outro passam de 4,5 a 13 s, vezes o relógio `gap`.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `look_around` | 15 | 12 | 13 | 20 | 10 | cautious ×2; bold ×1.2; calm ×0.8; **nunca** ridden |
| `listen` | 10 | 8 | 10 | 18 | 7 | cautious ×2.4; wild ×1.4; calm ×0.7 |
| `alert` | 10 | 3 | 6 | 9 | 5 | cautious ×1.8; bold ×1.5; wild ×1.5; calm ×0.4; **nunca** ridden |
| `sniff` | 11 | 13 | 11 | 9 | 19 | curious ×2.2; child ×1.5; baby ×1.4 |
| `sniff_air` | 10 | 11 | 10 | 11 | 13 | curious ×1.8; cautious ×1.4; wild ×1.4; bold ×1.1 |
| `head_tilt` | 3 | 4 | 1 | 3 | 10 | curious ×4; baby ×2.5; child ×1.8; senior ×0.3; aggressive ×0.4; **nunca** ridden |
| `yawn` | 5 | 10 | 5 | 4 | 4 | calm ×1.8; senior ×1.6; tired ×2; night ×1.8; restless ×0.5 |
| `stretch` | 5 | 6 | 5 | 4 | 4 | athletic ×1.8; nimble ×1.5; senior ×1.4; sluggish ×1.3; **nunca** ridden |
| `shake_coat` | 6 | 8 | 6 | 5 | 5 | robust ×1.3; restless ×1.4 |
| `shift_paws` | 10 | 9 | 10 | 8 | 7 | restless ×2; clumsy ×1.6; robust ×1.2; calm ×0.8 |
| `paw_ground` | 3 | 2 | 10 | 1 | 1 | aggressive ×6; bold ×2; explosive ×2; teen ×1.6; senior ×0.4; **nunca** baby |
| `head_toss` | 1 | 1 | 1 | 1 | 1 | teen ×7; young_adult ×2; restless ×2; senior ×0; calm ×0.5 |
| `play_bow` | – | – | – | – | – | curious ×1.6; bold ×1.3; cautious ×0.4; aggressive ×0.6; teen ×0.35; tired ×0.1; **só** baby, child, teen; **nunca** ridden |
| `pounce` | – | – | – | – | – | curious ×1.5; explosive ×1.5; teen ×0.25; tired ×0.1; **só** baby, child, teen; **nunca** ridden |
| `trust` | 6 | 8 | 6 | 5 | 5 | friends ×1; loyal ×1.6; bonded ×2.2; **só** friends, loyal, bonded; **exige** near |
| `nuzzle` | – | – | – | – | – | bonded ×3; calm ×1.3; curious ×1.3; aggressive ×0.5; cautious ×0.7; **só** loyal, bonded; **exige** near; **nunca** ridden |
| `curious_muzzle` | 5 | 6 | 5 | 4 | 11 | curious ×3; tolerant ×1.5; uneasy ×0.6; bonded ×0.4; **exige** near; **nunca** ridden |
| `stumble` | – | – | – | – | – | **só** clumsy, baby |

### Gestos sentado (`ambient_sit`)

Mesmo intervalo dos gestos em pé.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `look_around_sit` | 31 | 26 | 28 | 35 | 22 | cautious ×2; bold ×1.2 |
| `listen_sit` | 23 | 18 | 25 | 34 | 19 | cautious ×2.2; calm ×0.8 |
| `head_tilt_sit` | 8 | 8 | 4 | 5 | 27 | curious ×4; baby ×2.5; child ×1.8; senior ×0.4; aggressive ×0.5 |
| `yawn_sit` | 13 | 23 | 14 | 9 | 11 | calm ×1.8; senior ×1.6; tired ×2; night ×1.8 |
| `scratch_sit` | 16 | 16 | 18 | 11 | 14 | restless ×1.6; baby ×1.3; **nunca** equipped |
| `lick_muzzle_sit` | 10 | 10 | 11 | 7 | 8 |  |

### Gestos deitado (`ambient_lie`)

Mesmo intervalo dos gestos em pé.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `look_around_lie` | 25 | 20 | 25 | 33 | 25 | cautious ×2 |
| `listen_lie` | 25 | 20 | 25 | 33 | 25 | cautious ×2; wild ×1.3 |
| `yawn_lie` | 18 | 26 | 18 | 12 | 18 | calm ×1.8; senior ×1.6; night ×1.8 |
| `lick_paw_lie` | 21 | 24 | 21 | 14 | 21 | calm ×1.4; young_adult ×1.2 |
| `lick_muzzle_lie` | 11 | 9 | 11 | 7 | 11 |  |

### Ameaça (`threat`)

Estado THREAT do servidor: cada aviso vai até o fim e dá lugar a outro.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `growl` | 22 | 26 | 19 | 41 | 29 | cautious ×1.6; senior ×1.4 |
| `snarl` | 28 | 26 | 38 | 26 | 29 | aggressive ×2; bold ×1.3 |
| `snap` | 11 | 8 | 24 | 8 | 14 | aggressive ×2.5; cautious ×0.6; teen ×1.6; calm ×0.6 |
| `guard` | 39 | 39 | 19 | 26 | 29 | bold ×1.8; calm ×1.5 |

### Mordidas (`bite`)

Sorteada quando a mordida começa. Dano e tempo são os de sempre.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `bite` | 33 | 33 | 27 | 38 | 33 |  |
| `bite_left` | 22 | 22 | 18 | 25 | 22 | nimble ×1.5 |
| `bite_right` | 22 | 22 | 18 | 25 | 22 | nimble ×1.5 |
| `bite_lunge` | 22 | 22 | 36 | 12 | 22 | aggressive ×2; powerful ×1.6; explosive ×1.6; cautious ×0.5; senior ×0.7 |

### Comendo (`eat`)

Estado EAT, depois de `eat_reach`.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `eat` | 60 | 45 | 73 | 60 | 60 | aggressive ×1.8; powerful ×1.3; wild ×1.3 |
| `eat_chew` | 40 | 55 | 27 | 40 | 40 | calm ×1.8; senior ×1.6; baby ×1.5 |

### Recebe comida em pé (`food_stand`)

O dono deu carne ou Hyde Kibble e ela foi consumida.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `take_food` | – | 38 | 87 | 100 | 100 | uneasy ×0; tolerant ×0.6 |
| `take_food_wary` | 100 | 62 | 13 | – | – | cautious ×1.5; loyal ×0; bonded ×0; friends ×0.15 |

### Recusa comida em pé (`refuse_stand`)

O dono oferece carne a um Hyde cheio e sem ferimento.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `food_refuse` | 100 | 79 | 54 | 45 | 39 | aggressive ×1.4; cautious ×1.3; bold ×1.2 |
| `food_refuse_nudge` | – | 21 | 46 | 55 | 61 | uneasy ×0; tolerant ×0.3; loyal ×1.4; bonded ×1.8; calm ×1.3; curious ×1.4; aggressive ×0.6 |

### Carinho em pé (`pet_stand`)

Clique esquerdo do dono com a mão vazia.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `pet_refuse` | 44 | 5 | – | – | – | aggressive ×1.8; cautious ×1.3; calm ×0.4; tolerant ×0.15; **só** uneasy, tolerant |
| `pet_tolerate` | 56 | 67 | 22 | 2 | – | uneasy ×0.6; friends ×0.4; loyal ×0.05; bonded ×0; bold ×1.2 |
| `pet_lean` | – | 28 | 78 | 59 | 32 | uneasy ×0; tolerant ×0.3; calm ×1.4; aggressive ×0.6 |
| `pet_bask` | – | – | – | 39 | 54 | loyal ×0.7; bonded ×1.8; calm ×1.3; **só** loyal, bonded |
| `nuzzle` | – | – | – | – | 14 | curious ×1.5; **só** bonded |

### Dono voltou, em pé (`greet_stand`)

O dono passou 10 s ou mais além de 16 blocos e chegou a 8.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `greet` | – | – | 24 | 62 | 89 | friends ×0.5; bonded ×2; **só** friends, loyal, bonded |
| `trust` | – | – | 47 | 38 | 11 | friends ×1.6; bonded ×0.4; **só** friends, loyal, bonded |
| `curious_muzzle` | – | 50 | 29 | – | – | curious ×1.6; **só** tolerant, friends |
| `listen` | 60 | 50 | – | – | – | **só** uneasy, tolerant |
| `pet_tolerate` | 40 | – | – | – | – | **só** uneasy |

### Dono voltou, sentado (`greet_sit`)

Idem.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `greet_sit` | – | – | 77 | 100 | 100 | bonded ×2; **só** friends, loyal, bonded |
| `head_tilt_sit` | – | 27 | 23 | – | – | curious ×3; **só** tolerant, friends |
| `listen_sit` | 100 | 73 | – | – | – | **só** uneasy, tolerant |

### Dono voltou, deitado (`greet_lie`)

Idem.

| Clipe | Uneasy | Tolerant | Friends | Loyal | Bonded | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `look_around_lie` | 50 | 50 | 50 | 50 | 50 |  |
| `listen_lie` | 50 | 50 | 50 | 50 | 50 |  |

### Jeito de caminhar (`walk`)

Sorteado quando começa a andar e mantido até parar. Montado, usa sempre o passo normal.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `walk` | 83 | 80 | 61 | 61 | 54 |  |
| `walk_prowl` | 8 | 8 | 30 | 30 | 5 | aggressive ×5; cautious ×5; wild ×2; uneasy ×1.5; bonded ×0.5; baby ×0.3; **nunca** ridden |
| `walk_sniff` | 9 | 12 | 9 | 9 | 41 | curious ×5; child ×1.8; wild ×1.4; bold ×0.7; **nunca** ridden |

### Pouso leve (`land`)

Pouso sem velocidade e sem impacto forte.

| Clipe | Bold | Calm | Aggressive | Cautious | Curious | Fatores |
|---|--:|--:|--:|--:|--:|---|
| `landing` | 100 | 100 | 100 | 100 | 100 |  |
| `stumble` | – | – | – | – | – | baby ×0.8; **só** clumsy, baby |

### Estilo de marcha (`gait`)

Sorteado uma vez por indivíduo. Só muda se os traits ou a idade mudarem.

| Clipe | baby | child | teen | young_adult | adult | senior | athletic | robust | clumsy | Fatores |
|---|--:|--:|--:|--:|--:|--:|--:|--:|--:|---|
| `plain` | – | 67 | 100 | 100 | 100 | 23 | – | – | – | baby ×0; clumsy ×0; athletic ×0; nimble ×0; robust ×0; sluggish ×0; senior ×0.3 |
| `loose` | 100 | 33 | – | – | – | – | – | – | 100 | child ×0.5; baby ×50; clumsy ×50; **só** baby, child, clumsy |
| `heavy` | – | – | – | – | – | 77 | – | 100 | – | child ×0.2; **só** robust, sluggish, senior |
| `fluid` | – | – | – | – | – | – | 100 | – | – | senior ×0.5; **só** athletic, nimble |

Listas de um clipe só: `food_sit` → `take_food_sit`, `food_lie` → `take_food_lie`, `refuse_sit` → `food_refuse_sit`, `refuse_lie` → `food_refuse_lie`, `pet_sit` → `pet_lean_sit`, `pet_lie` → `pet_lean_lie`.

### Relógios

| Relógio | O que mede | Fatores |
|---|---|---|
| `gap` | intervalo entre gestos | curious ×0.6; cautious ×0.75; aggressive ×0.9; calm ×1.4; baby ×0.5; child ×0.6; teen ×0.75; senior ×1.35; restless ×0.75; sluggish ×1.2 |
| `doze` | tempo acordado deitado (base de 20 a 50 s) | calm ×0.6; cautious ×1.7; aggressive ×1.4; curious ×1.2; baby ×0.5; child ×0.8; senior ×0.6; night ×0.5; uneasy ×1.6; wild ×1.2; bonded ×0.8; restless ×1.5; tired ×0.6 |

## Por cima de qualquer clipe

Calculado a cada quadro em `HydeExpression`: olhar que acompanha o dono ou quem está perto, orelhas independentes,
piscada, olhos fechados ao dormir e morrer, boca aberta quando está sem fôlego e a altura de cabeça de cada personalidade
e idade. O olhar desliga durante gestos, corrida, combate e com alguém montado.

## Todos os clipes

### Approved

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `walk` | 0.95 s ↻ | lista `walk` |  |
| `trot` | 0.65 s ↻ | estado de movimento do servidor, como antes |  |
| `run` | 0.55 s ↻ | estado de movimento do servidor, como antes |  |
| `sprint` | 0.45 s ↻ | estado de movimento do servidor, como antes |  |
| `charge` | 0.45 s ↻ | estado de movimento do servidor, como antes |  |
| `idle` | 7.60 s ↻ | lista `stand` |  |
| `alert` | 3.10 s | lista `ambient_stand` |  |
| `sniff` | 2.85 s | lista `ambient_stand` |  |
| `trust` | 2.40 s | lista `ambient_stand`, `greet_stand` |  |
| `growl` | 1.85 s | lista `threat` |  |
| `roar` | 2.20 s | disponível, sem uso no jogo |  |
| `bite` | 0.65 s | lista `bite` |  |
| `hurt` | 0.55 s | golpe de frente, de trás ou sem origem |  |
| `drift_left` | 0.55 s ↻ | estado de movimento do servidor, como antes |  |
| `drift_right` | 0.55 s ↻ | estado de movimento do servidor, como antes |  |
| `landing` | 0.40 s | lista `land` |  |
| `landing_heavy` | 0.55 s | pouso com impacto |  |
| `impact` | 0.60 s | estado de movimento do servidor, como antes |  |
| `brake` | 0.55 s | estado de movimento do servidor, como antes |  |
| `jump` | 0.35 s | estado de movimento do servidor, como antes |  |
| `jump_run` | 0.35 s | estado de movimento do servidor, como antes |  |
| `fall` | 1.25 s ↻ | estado de movimento do servidor, como antes |  |
| `glide` | 3.40 s ↻ | estado de movimento do servidor, como antes |  |
| `deploy` | 0.30 s | disponível, sem uso no jogo |  |
| `swim` | 0.90 s ↻ | estado de movimento do servidor, como antes |  |
| `swim_idle` | 2.40 s ↻ | estado de movimento do servidor, como antes |  |
| `climb` | 0.40 s ↻ | estado de movimento do servidor, como antes |  |
| `climb_idle` | 3.20 s ↻ | estado de movimento do servidor, como antes |  |
| `climb_down` | 0.40 s ↻ | estado de movimento do servidor, como antes |  |
| `climb_left` | 0.35 s ↻ | estado de movimento do servidor, como antes |  |
| `climb_right` | 0.35 s ↻ | estado de movimento do servidor, como antes |  |
| `dry_idle` | 1.65 s | estado de movimento do servidor, como antes |  |
| `dry_trot` | 1.30 s | estado de movimento do servidor, como antes |  |
| `dry_run` | 1.10 s | estado de movimento do servidor, como antes |  |
| `dry_sprint` | 1.35 s | estado de movimento do servidor, como antes |  |
| `sit` | 6.00 s ↻ | sentado |  |
| `lie` | 8.00 s ↻ | lista `lie` |  |
| `climb_slide` | 0.65 s ↻ | estado de movimento do servidor, como antes |  |

### Stances

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `idle_proud` | 9.00 s ↻ | lista `stand` | Cabeça alta, peito aberto, olhar direto |
| `idle_hipshot` | 10.00 s ↻ | lista `stand` | Descansa uma pata traseira, cabeça baixa, respiração lenta |
| `idle_tense` | 7.00 s ↻ | lista `stand` | Baixo e carregado, mandíbula trabalhando, cauda chicoteando |
| `idle_wary` | 8.00 s ↻ | lista `stand` | Peso para trás, cauda baixa, cabeça e orelhas nunca paradas ao mesmo tempo |
| `wounded` | 3.20 s ↻ | parado com menos de 25% da vida | Uma pata dianteira fora do chão, ainda encarando a ameaça |
| `guard` | 2.80 s ↻ | parado até 6 s depois de morder ou apanhar; também no pool de ameaça; lista `threat` | De frente, balançando o peso, pronto para atacar |
| `pant` | 2.40 s ↻ | parado com menos de 30% do fôlego, até recuperar 55% | Recupera o fôlego de pé |
| `exhausted_ease` | 2.40 s | ao passar do colapso (EXHAUSTED_EXTREME) para a exaustão comum | Recolhe as dianteiras, tira o peito do chão e só depois a cabeça acompanha |
| `exhausted_recover` | 3.00 s | ao sair da exaustão para o idle, já com fôlego | A respiração acalma, as patas voltam pra baixo do corpo e a cabeça sobe num fôlego longo |
| `exhausted` | 5.40 s ↻ | parado e cansado (estado EXHAUSTED) ou rendido na doma (SUBMITTED) | Cabeça pendente sobre as dianteiras abertas, arfando e balançando; só para pra engolir |
| `exhausted_extreme` | 6.40 s ↻ | parado sem nenhum fôlego (estado EXHAUSTED_EXTREME) | Peito quase no chão, pernas tremendo; uma cede e segura, a cabeça tenta subir e não aguenta |

### Ambient

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `look_around` | 4.70 s | lista `ambient_stand` | Observa um lado e depois o outro |
| `look_around_sit` | 4.70 s | lista `ambient_sit` | Observa um lado e depois o outro, sentado |
| `look_around_lie` | 4.70 s | lista `ambient_lie`, `greet_lie` | Observa um lado e depois o outro, deitado |
| `listen` | 3.30 s | lista `ambient_stand`, `greet_stand` | Congela; cada orelha procura por conta própria |
| `listen_sit` | 3.30 s | lista `ambient_sit`, `greet_sit` | Congela; cada orelha procura por conta própria, sentado |
| `listen_lie` | 3.30 s | lista `ambient_lie`, `greet_lie` | Congela; cada orelha procura por conta própria, deitado |
| `sniff_air` | 3.60 s | lista `ambient_stand` | Focinho erguido, lê o vento de dois lados |
| `head_tilt` | 3.00 s | lista `ambient_stand` | Inclina a cabeça, tentando entender |
| `head_tilt_sit` | 3.00 s | lista `ambient_sit`, `greet_sit` | Inclina a cabeça, tentando entender, sentado |
| `yawn` | 3.00 s | lista `ambient_stand` | Bocejo completo, mandíbula fecha num estalo e um leve sacudir |
| `yawn_sit` | 3.00 s | lista `ambient_sit` | Bocejo completo, mandíbula fecha num estalo e um leve sacudir, sentado |
| `yawn_lie` | 3.00 s | lista `ambient_lie` | Bocejo completo, mandíbula fecha num estalo e um leve sacudir, deitado |
| `stretch` | 5.20 s | lista `ambient_stand` | Curva-se sobre as dianteiras e depois estica uma traseira |
| `shake_coat` | 1.90 s | lista `ambient_stand` | Sacode o pelo, começando no crânio e saindo pela cauda |
| `scratch_sit` | 4.00 s | lista `ambient_sit` | Coça as costelas atrás do ombro com a pata traseira, em duas investidas |
| `shift_paws` | 2.70 s | lista `ambient_stand` | Reajusta uma dianteira e a traseira oposta |
| `lick_paw_lie` | 4.40 s | lista `ambient_lie` | Limpa uma pata dianteira com lambidas lentas |
| `paw_ground` | 2.50 s | lista `ambient_stand` | Raspa o chão duas vezes com a pata |
| `head_toss` | 1.50 s | lista `ambient_stand` | Joga a cabeça, energia sobrando |

### Play

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `play_bow` | 2.60 s | lista `ambient_stand` | Peito no chão e traseiro para cima, chamando para brincar |
| `pounce` | 2.30 s | lista `ambient_stand` | Espreita o nada, salta em cima e olha debaixo das patas |

### Rest and sleep

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `sit_down` | 1.35 s | em pé → sentado | As traseiras entram sob o corpo e o quadril desce com peso |
| `sit_rise` | 1.15 s | sentado → em pé | Inclina-se sobre as dianteiras e o quadril sobe |
| `lie_down` | 1.75 s | sentado → deitado | As dianteiras caminham para a frente, o peito acompanha |
| `lie_rise` | 1.70 s | deitado → em pé | Primeiro a cabeça, depois as dianteiras, por fim o quadril |
| `lie_watch` | 8.00 s ↻ | lista `lie` | De barriga, cabeça erguida, vigiando |
| `lie_chin` | 7.00 s ↻ | lista `lie` | Cabeça apoiada nas patas, acordado |
| `doze_off` | 4.20 s | deitado → cabeça no chão | A cabeça afunda, desperta de susto e cede |
| `sleep_chin` | 6.40 s ↻ | lista `sleep` | Dormindo sobre as patas |
| `sleep_side` | 7.00 s ↻ | lista `sleep` | Dormindo de lado, o flanco sobe e desce |
| `sleep_curl` | 6.60 s ↻ | lista `sleep` | Dormindo enrolado, respirando |
| `wake` | 2.90 s | cabeça no chão → deitado | Primeiro as orelhas, depois a cabeça sobe e se orienta |
| `roll_side` | 2.00 s | deitado → de lado | Tomba sobre o quadril e solta o resto do corpo |
| `side_rise` | 1.90 s | de lado → deitado | Ergue a cabeça, recolhe as patas e gira para cima |
| `curl_up` | 2.60 s | deitado → enrolado | Enrola-se; a cauda fecha o círculo por último |
| `curl_rise` | 1.80 s | enrolado → deitado | Desenrola-se a partir da cabeça |
| `sleep_twitch` | 3.40 s | dormindo de lado, a cada 25 a 70 s | Corre enquanto sonha |

### Feeding

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `eat_reach` | 0.40 s | primeiros 9 ticks do estado EAT | Desce até a carne abrindo a mandíbula no caminho |
| `eat` | 1.10 s ↻ | lista `eat` | Prende no chão e rasga puxando com o pescoço inteiro |
| `eat_chew` | 1.10 s ↻ | lista `eat` | Mastiga com os dentes de trás |
| `eat_swallow` | 2.10 s | o item foi consumido e a refeição acabou | Ergue a cabeça, mastiga e engole em dois goles |
| `lick_muzzle` | 1.70 s | depois de `eat_swallow` | Limpa um lado do focinho e depois o outro |
| `lick_muzzle_sit` | 1.70 s | lista `ambient_sit` | Limpa um lado do focinho e depois o outro, sentado |
| `lick_muzzle_lie` | 1.70 s | lista `ambient_lie` | Limpa um lado do focinho e depois o outro, deitado |
| `take_food` | 2.50 s | lista `food_stand` | Pega a comida da mão com cuidado, mastiga e engole |
| `take_food_sit` | 2.50 s | lista `food_sit` | Pega a comida da mão com cuidado, mastiga e engole, sentado |
| `take_food_lie` | 2.50 s | lista `food_lie` | Pega a comida da mão com cuidado, mastiga e engole, deitado |
| `take_food_wary` | 2.30 s | lista `food_stand` | Abocanha depressa e vira o rosto para mastigar |
| `drink_reach` | 1.10 s | primeiros 22 ticks bebendo numa poça de lava (estado DRINK) | Abaixa até a borda e testa a superfície antes de mergulhar o focinho |
| `drink` | 1.60 s ↻ | bebendo numa poça de lava (estado DRINK) | Lambe rápido e depois dá um gole longo |
| `drink_rise` | 2.00 s | ao terminar de beber, se a cabeça chegou à poça | Levanta pingando, sacode o focinho e lambe |
| `food_refuse` | 2.60 s | lista `refuse_stand` | Cheira, bufa e vira o rosto, com uma orelha ainda no dono |
| `food_refuse_sit` | 2.60 s | lista `refuse_sit` | Cheira, bufa e vira o rosto, com uma orelha ainda no dono, sentado |
| `food_refuse_lie` | 2.60 s | lista `refuse_lie` | Cheira, bufa e vira o rosto, com uma orelha ainda no dono, deitado |
| `food_refuse_nudge` | 2.40 s | lista `refuse_stand` | Enfia o focinho por baixo da carne e a empurra de volta para a mão |

### Social

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `pet_lean` | 2.90 s | lista `pet_stand` | Empurra o crânio contra a mão, orelhas baixas e soltas |
| `pet_lean_sit` | 2.90 s | lista `pet_sit` | Empurra o crânio contra a mão, orelhas baixas e soltas, sentado |
| `pet_lean_lie` | 2.90 s | lista `pet_lie` | Empurra o crânio contra a mão, orelhas baixas e soltas, deitado |
| `pet_bask` | 3.60 s | lista `pet_stand` | Entrega o peso do corpo, garganta erguida, ronco grave |
| `pet_tolerate` | 2.00 s | lista `pet_stand`, `greet_stand` | Aguenta o carinho, rígido, orelhas para trás |
| `pet_refuse` | 1.70 s | lista `pet_stand` | Sai do alcance e mostra os dentes |
| `nuzzle` | 3.00 s | lista `ambient_stand`, `pet_stand` | Esfrega a bochecha e a testa no dono |
| `greet` | 2.50 s | lista `greet_stand` | Reconhece o dono: cabeça alta, pisoteia, cauda em movimento |
| `greet_sit` | 2.20 s | lista `greet_sit` | Reconhece o dono sem se levantar |
| `curious_muzzle` | 2.90 s | lista `ambient_stand`, `greet_stand` | Estica o focinho para cheirar, pronto para recuar |

### Combat, injury and death

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `snarl` | 2.30 s | lista `threat` | Abaixa-se e arreganha os dentes, balançando a cabeça |
| `snap` | 1.15 s | lista `threat` | Morde o ar: último aviso |
| `bite_right` | 0.65 s | lista `bite` | Mordida em gancho para a direita |
| `bite_left` | 0.65 s | lista `bite` | Mordida em gancho para a esquerda |
| `bite_lunge` | 0.65 s | lista `bite` | Impulsiona-se nas traseiras e rasga para cima |
| `hurt_right` | 0.60 s | golpe pela direita | Golpeado pela direita: cede e se volta contra o agressor |
| `hurt_left` | 0.60 s | golpe pela esquerda | Golpeado pela esquerda: cede e se volta contra o agressor |
| `hurt_heavy` | 0.95 s | golpe que tira mais de 12% da vida máxima | Golpe que dobra as dianteiras |
| `death` | 2.60 s | morte parado ou devagar | As dianteiras cedem, o quadril segue, o corpo tomba e a cabeça cai por último |
| `death_run` | 2.20 s | morte em velocidade | Abatido em corrida: ombro primeiro, tomba e para |

### Effort

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `launch` | 0.40 s | do repouso à corrida em até 12 ticks | Carrega o quadril e dispara |
| `launch_burst` | 0.40 s | o mesmo, com o trait Explosive | Afunda mais e explode para a frente |
| `brake_hard` | 0.80 s | freada depois de 1 s ou mais de galope | Senta sobre as traseiras e desliza até parar |
| `stumble` | 0.95 s | lista `ambient_stand`, `land` | Uma pata dobra e a cauda devolve o equilíbrio |

### Strides and flight

| Clipe | Duração | Quando | O que mostra |
|---|--:|---|---|
| `walk_prowl` | 0.95 s ↻ | lista `walk` | Baixo, nivelado e silencioso |
| `walk_sniff` | 1.90 s ↻ | lista `walk` | Focinho rente ao chão, seguindo um rastro |
| `walk_limp` | 0.95 s ↻ | caminhando com menos de 25% da vida | Poupa uma das dianteiras; a cabeça sobe quando ela recebe peso |
| `walk_fluid` | 0.95 s ↻ | marcha do estilo `fluid` | Espinha quieta e cabeça estável, nada desperdiçado |
| `walk_heavy` | 0.95 s ↻ | marcha do estilo `heavy` | Base larga, cada passo sentido pelo corpo |
| `walk_loose` | 1.90 s ↻ | marcha do estilo `loose` | Nunca dois passos iguais |
| `trot_fluid` | 0.65 s ↻ | marcha do estilo `fluid` | Espinha quieta e cabeça estável, nada desperdiçado |
| `trot_heavy` | 0.65 s ↻ | marcha do estilo `heavy` | Base larga, cada passo sentido pelo corpo |
| `trot_loose` | 1.30 s ↻ | marcha do estilo `loose` | Nunca dois passos iguais |
| `run_fluid` | 0.55 s ↻ | marcha do estilo `fluid` | Espinha quieta e cabeça estável, nada desperdiçado |
| `run_heavy` | 0.55 s ↻ | marcha do estilo `heavy` | Base larga, cada passo sentido pelo corpo |
| `run_loose` | 1.10 s ↻ | marcha do estilo `loose` | Nunca dois passos iguais |
| `sprint_fluid` | 0.45 s ↻ | marcha do estilo `fluid` | Espinha quieta e cabeça estável, nada desperdiçado |
| `sprint_heavy` | 0.45 s ↻ | marcha do estilo `heavy` | Base larga, cada passo sentido pelo corpo |
| `sprint_loose` | 0.90 s ↻ | marcha do estilo `loose` | Nunca dois passos iguais |
| `jump_high` | 0.35 s | salto com 80% ou mais de carga (60% com Explosive) | Salto pleno: dianteiras recolhidas, traseiras soltas para trás |
| `fall_long` | 0.90 s ↻ | queda de mais de 1,3 s | Queda longa: as patas procuram o chão, a cauda corrige |
