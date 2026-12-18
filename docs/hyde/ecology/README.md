# Hyde · ecologia selvagem

14/12/2026 · [Handoff de arte](arte.md) · [Entrega de sobrevivência](../gameplay/entrega.md)

Hydes selvagens agora vivem em territórios persistentes, com tocas geradas no mundo, grupos sociais com parentesco real, reprodução vivípara limitada e recolonização lenta de tocas vazias. Os números de design foram aprovados em 18/12/2026 e ficam em dados, não em código.

## Progressão

A origem continua em Oblivion (rota infernal). O portal de Oblivion exige o Círculo 2, e o documento de design no Ecos coloca o Hyde no C2, antes das Wyverns. A ecologia segue essa porta: `min_circle: 2` no habitat bloqueia o spawn natural de errantes antes do C2. Tocas geradas e seus residentes existem desde a geração do chunk, mas só são alcançáveis pelo portal. **Risco anotado:** se Oblivion for movido para o C3, o Hyde passa a exigir C3 completo; basta mudar `min_circle` e decidir se as tocas devem continuar existindo antes disso.

## Arquitetura

| Peça | Papel |
|---|---|
| `ecology/Territory`, `TerritoryRegistry` | Infra **sem espécie**, reaproveitável pelas Wyverns: âncora, raio, toca, residentes, estado (ocupado, vago, abandonado), relógio de vacância. `SavedData` por dimensão com índice espacial em células de 128 blocos, índice por âncora e por residente. |
| `HydeHabitat` + `data/<ns>/hyde_habitat/*.json` | Habitat em dados (recarrega com `/reload`): dimensões, bioma ou tag, superfícies, altitude, luz, círculo, chance de errantes, pesos sociais, pesos de pelagem, raios, tempos de vida, caça. |
| `HydeSocial`, `HydeKin` | Configuração social, papéis (adulto, jovem, mãe, filhote, par, errante), sexo, mãe, pai, par, território, crescimento, gestação. Salvo na entidade em `HydeKin`. |
| `HydeDenStructure`, `HydeDenPiece`, `HydeDenSites`, `HydeDenTemplate` | Toca como estrutura de worldgen própria, colada de moldes NBT (`structure_set` `hyde_dens`, espaçamento 9, separação 5, só nos biomas `has_structure/hyde_den`). |
| `HydeEcology` | Eventos: entrada/saída de entidade, morte, colocação de blocos, tick do nível; população, recolonização, auditoria, métricas. |
| `HydeWildLife` | Rotina selvagem quando nada ameaça: descansar na toca, explorar, voltar, seguir a mãe, dispersar ao crescer, vagar. Ameaça, caça e luta continuam em `HydeBehaviour`. |
| `HydeSpawnRules` | Spawn natural de errantes com motivo para cada recusa. |
| `HydeEcologyCommands`, `HydeEcologyDebug` | `/hyde ecology …` e visualização por partículas. |

## Tocas

Moldes em `data/merlins_inferno/structure/hyde_den/`, listados em `worldgen/structure/hyde_den.json` com categoria, tamanho, peso, piso, camada de chão (`base`), cama, boca, relevo máximo e, nos penhascos, a altura mínima da encosta (`drop`). Mistura de projeto: abrigo rochoso 45, encosta de penhasco 30, caverna 20, exposta 5.

| Molde | Categoria | Tamanho | Peso | Forma |
|---|---|---|---|---|
| `small_shelter` | rock_shelter | 24×16×21 | 22 | lajes sobrepostas em cobertura inclinada, frente e meia lateral abertas; a menor toca |
| `medium_grotto` | rock_shelter | 27×19×42 | 8 | gruta de rocha com poça de lava |
| `medium_peak` | rock_shelter | 58×32×52 | 8 | pico de rocha com caverna |
| `large_lake` | rock_shelter | 72×41×67 | 7 | cúpula sobre lago de lava |
| `cliffside_small` | cliffside | 22×24×22 | 18 | saliência a 9 blocos de altura num contraforte de rocha, gruta atrás dela |
| `cliffside_medium` | cliffside | 28×30×26 | 12 | saliência a 14 blocos, com um degrau mais baixo no meio da face |
| `cavern_medium` | cavern | 26×23×46 | 12 | boca de rocha na superfície, corredor descendo 12 blocos, câmara com ossada |
| `cavern_large` | cavern | 32×27×60 | 8 | o mesmo, 16 blocos abaixo, câmara maior e uma poça de lava longe da cama |
| `exposed_small` | exposed | 21×11×16 | 3 | bacia rasa entre pedras grandes, uma laje inclinada como única cobertura |
| `exposed_medium` | exposed | 26×12×21 | 2 | bacia maior, com uma pedra solta no meio |

- **Escolha:** os moldes são sorteados por peso, sem reposição: o primeiro é a rolagem, os demais são tentados quando o terreno recusa. A mistura real segue a topografia. Só alturas-base do ruído são lidas, e a boca vira para o lado mais baixo.
- **Encaixe por categoria:**
  - Abrigo e exposta: relevo limitado sob a pegada (6/9/12; exposta 5).
  - Penhasco: o pé do molde vai no chão à frente, e o terreno atrás precisa subir ao menos até a saliência, com chão aberto na frente (nada de fenda entre dois paredões). O Hyde escala a face (`climbGoal`), e a trilha de ossos começa no pé do penhasco.
  - Caverna: a boca fica no chão da superfície e a câmara embaixo do morro. A câmara precisa ter terreno por cima, ficar acima do mar de lava e não tocar fluido.
- **Caverna, por função:**
  - Corredor de 4 a 7 de largura e 4 a 6 de altura, com patamares e descidas de inclinação diferente.
  - Câmara aberta para luta e domesticação, só com pontas pendendo do teto.
  - Cama num nicho baixo, ligado à câmara por uma passagem de 3 por 3.
  - Um Hyde montado (2×2×4) vai da câmara até a boca.
  - Restos de presas concentrados numa ossada grande e num monte de ossos. A entrada é só rocha.
- **Encaixe geral:** `terrain_adaptation: beard_thin`. Rocha é escorada sob bordas no ar, e fluido encostado no oco do molde vira rocha (a lava do próprio molde fica). O molde nunca sobrescreve baús, spawners ou bedrock.
- **Integração com o relevo (`HydeDenApron`):** em volta da pegada, o chão sobe contra a rocha numa saia côncava de 5 a 9 blocos (pelo tamanho da toca), feita com o bloco de superfície e o subsolo da própria coluna; plantas sobem junto. A subida tem teto de 8 blocos (4 do lado da entrada), ruído para não desenhar curva de nível, e pula a trilha de entrada, fluidos e árvores. Depois, o bloco de superfície mais comum em volta cobre os degraus de rocha expostos até 2 a 5 blocos acima do chão, para a massa brotar do solo em vez de pousar nele.
- **Visibilidade:** árvores sobre a toca e numa cunha de 14 blocos à frente da entrada são removidas; a trilha vira cascalho e soul soil com ossos ao lado.
- **Paleta:** blightstone com veios de netherrack, soul soil, cascalho, blightstone nylium, flora preta e ossos.
- Os moldes são gerados por scripts fora do repositório: o abrigo pequeno e as categorias novas a partir de primitivas de rocha, os demais a partir de construções de referência. O JUnit (`HydeDenTemplatesTest`) valida cada um: cama com espaço e teto (a exposta é aberta), caminho de um Hyde 2×2 da cama até a boca e lava contida.
- Nem todo Hyde vive em toca: errantes (adultos solitários e jovens) nascem soltos no habitat e são sempre sozinhos; filhotes crescidos dispersam e viram errantes.

## População

- **Geração inicial:** cada toca construída recebe um grupo, nunca um animal só (10% ficam vagas): família (par com 1–2 filhotes) 40, mãe com 1–2 filhotes 25, par reprodutor 20, alcateia pequena (par, um filho adulto que ficou e um filhote) 15. Média de cerca de 3 por toca. Toca pequena comporta 3 (o excedente, filhotes primeiro, fica de fora), as outras 4 (`max_residents`). Todos os membros nascem juntos e já conhecem os UUIDs uns dos outros e dos pais. Os pesos solitários continuam no JSON, zerados, para habitats de outras espécies ou mods.
- **Errantes:** spawn natural (biome modifier, peso 8, chance 45%) passa pelas regras de habitat: dimensão, bioma, círculo, altitude, superfície natural da tag, sem fluido, luz de bloco ≤ 7, regras vanilla, fora de territórios, 64 blocos de outro errante, 48 de qualquer Hyde domado. Errantes longe de jogadores (> 64 blocos) podem desaparecer; residentes, domados, nomeados e jovens em submissão nunca.
- **Reprodução vivípara:** só em tocas, com par presente, chance por tentativa, gestação de 1 dia e intervalo de 4 dias, sem passar da lotação da toca (3 na pequena, 4 nas outras). Filhote herda a pelagem de um dos pais com 90% (sem genética). Crescimento selvagem em 4 dias carregados. Filhote crescido dispersa e vira errante; jovem solitário residente fica com a toca como adulto. Errantes reivindicam tocas vagas próximas depois de metade do cooldown.
- **Formação de par:** um residente adulto sem par (a mãe sozinha, quem perdeu o par ou o filho que herdou a toca) espera um parceiro do outro sexo. Errante adulto do sexo certo a até 64 blocos entra na toca como par, antes de procurar toca vaga. Se nenhum aparecer em metade do cooldown (1,5 dia), a própria toca traz um, com as mesmas regras da recolonização. Os pais da toca têm a vez antes dos filhos crescidos, e uma toca com solteiros dos dois sexos (viúva e filho) nunca forma par nem recebe ninguém, para não juntar pais e filhos. O relógio fica em memória: reiniciar o servidor só atrasa a chegada.
- **Recolonização:** toca vaga só volta a ser ocupada após 3 dias, dentro da área carregada de um jogador entre 40 e 112 blocos, nunca com alguém perto, nunca a 48 blocos de um Hyde domado, toca íntegra e escura, uma rolagem (35%) por minuto no máximo. Não é spawner disfarçado: sem toca, sem jogador na faixa ou com perturbação, nada acontece.
- **Perturbação e abandono:** cada bloco colocado por jogador no raio de 7 da toca conta; 6 abandonam a toca para sempre. Seis auditorias seguidas com a toca entupida, alagada, sem piso ou iluminada também abandonam.

## Persistência e consistência

- Descarregado não é morto: residente em chunk descarregado mantém a vaga. Só morte, descarte, troca de dimensão, domesticação, ausência inexplicada em chunk carregado (3 auditorias) ou 7 dias sem ser visto liberam a vaga.
- Um animal pertence a no máximo um território. Ao voltar, é reconhecido pelo UUID e não é contado de novo. Se a vaga foi dada a outro enquanto estava fora, volta como errante.
- O animal guarda âncora e raio: se o registro perder o território, ele é reconstruído na primeira carga.
- Registros ilegíveis são descartados; estado incoerente (ocupado sem ninguém) é corrigido ao carregar; membro listado em dois territórios fica só no primeiro.
- Domesticar tira o animal da população selvagem e preserva sexo, pais, pelagem e identidade.

## Compatibilidade com bases

Limites documentados e simples: errantes só nascem em superfícies naturais da tag `hyde_spawn_surface` e com luz de bloco ≤ 7, nunca perto de Hydes domados. Tocas nunca sobrescrevem baús, spawners nem bedrock. Construir dentro de uma toca a abandona. Não há detecção de "base" por varredura.

## Desempenho

- Por tick de nível: um jogador por segundo, em rodízio. Varre os inícios de estrutura dos chunks já carregados num raio de 4 (cada chunk uma vez por sessão) e audita os territórios a 112 blocos via índice espacial. Nenhum chunk é carregado ou forçado.
- `/hyde ecology metrics` mostra o custo real medido (média e pior caso por observação), chunks lidos, auditorias e eventos de população. `metrics reset` zera.
- A sonda de worldgen (GameTest abaixo) mede o tempo de encaixe do molde por chunk candidato sobre o gerador real de Oblivion.

## Comandos de desenvolvimento (op 2)

`/hyde ecology nearest` · `info` · `density [raio]` · `spawncheck` · `den <categoria|tamanho|molde> [social|vacant]` · `group <social>` · `family` · `vacate [purge]` · `recolonize` (numa toca ocupada, traz o par) · `audit` · `metrics [reset]` · `debug`

`debug` liga partículas por jogador: anel do território na cor do estado, coluna na âncora, chama sobre a última posição de cada residente, alvo de navegação, e a atividade do Hyde selvagem mais próximo na action bar.

## Testes

- JUnit puro (`./gradlew test --tests '*ecology*'`): 44 testes de territórios, registro espacial, persistência NBT, distribuição social e tamanho dos grupos, parentesco, regra de formação de par, parse do habitat, herança de pelagem, escolha de sítio em terrenos sintéticos, perfil da saia de terreno.
- GameTests (`HydeEcologyGameTests`, `HydeDenProbeGameTests`): mãe e filhotes num território real, morte, domesticação, par reprodutor, mãe sozinha que ganha par de um errante e depois da própria toca, descarga e retorno sem duplicar, recolonização com cooldown, Hyde domado perto e toca bloqueada, recusa de spawn fora do habitat. A sonda roda o encaixe sobre o ruído real de Oblivion, confere que todo molde carrega e grava um relatório em `<gametest>/hyde_den_probe`. JUnit (`HydeDenSitesTest`, `HydeDenTemplatesTest`) cobre rotação, encaixe por categoria e a validade de cada molde. A sonda também exporta a primeira toca de cada categoria com o relevo real em volta para `<gametest>/hyde_den_probe/gallery/`.

## Reprodução de Hydes domados

`HydeBreeding`. Nada é dado na mão para isso: macho e fêmea adultos do mesmo dono formam par sozinhos.

- **Condições:** os dois a até 8 blocos, em Stay ou Wander, com fome ≥ 70, 20 s sem luta, sem cavaleiro. Uma tentativa por minuto, com a `conceive_chance` do habitat (25%).
- **Parentesco:** pai ou mãe com a cria, irmãos e meio-irmãos não formam par.
- **Gestação e intervalo:** os mesmos das tocas (`gestation` de 1 dia, `birth_cooldown` de 4 dias), contados em ticks carregados. Sem espaço ao lado da mãe, o parto espera.
- **Filhote:** nasce com idade 0, já do dono da mãe, com vínculo próprio a construir, pelagem pela regra selvagem (decidida na concepção) e os dois pais registrados.
- **Aviso:** corações nos dois e mensagem na action bar do dono na concepção e no parto.
- **Loot:** só Hydes a partir de Young Adult deixam loot (`loot_table/entities/hyde.json`): Devil Flesh, Monster Leather, Infernal Sinew, Demon Blood, Infernal Essence (50%) e Daedric Essence (25%).
- Testes: `HydeBreedingTest` (JUnit) e `HydeBreedingGameTests`.

## Decisões aprovadas (configuráveis)

Pesos sociais e de tocas, taxa de tocas vagas, raios, tempos de crescimento, gestação e intervalo de nascimento, cooldown e chance de recolonização, limite de perturbação, herança de pelagem a 90%, pelagens com peso igual e sem relação com atributos, biomas (Oblivion Forest, Ashen Fields e Withered Hills, este adicionado pelas encostas). Biomas vanilla do Nether ficaram de fora para não povoar o Nether comum.

## Wyverns

Para Wyverns, reaproveitar `Territory`/`TerritoryRegistry` (já têm espécie) e o padrão estrutura + peça + construtor puro. Habitat, social, papéis e IA ficam por espécie: não foram generalizados de propósito.
