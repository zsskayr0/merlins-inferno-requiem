# Etapa 3A — estudo técnico e artístico do Book of Dragons

Escopo: análise de referências para a revisão conceitual do Hyde. Não foi construída geometria nova do Hyde, não houve integração de assets nem alteração da engenharia. Os modelos anteriores rejeitados não são base desta análise. O estudo de Bloodborne permanece em [reference-study.md](../../reboot/reference-study.md) e não é repetido aqui.

**Direção vigente:** preservar proporções, musculatura, cauda, orelhas alongadas e patágio da v9. A revisão orgânica remove todos os chifres e pede dentição superior/inferior exposta em repouso, olhos vermelhos emissivos e transição gradual de pelo para pele espessa escura nas extremidades, com garras retas/angulosas, sem luvas, armadura ou cascos. Basalt e patágio vinho-violáceo permanecem na ilustração. O patágio mantém área ampla, contorno curvo e vínculo **somente com membros dianteiros e flancos do tronco, deixando os posteriores livres**, quase inteiramente oculto em repouso. Esta configuração supera a ligação entre quatro membros da v7; não retorna à prega pequena das v3–v5. As referências de membrana abaixo orientam construção e articulação, sem determinar a anatomia do Hyde ou autorizar textura UV final.

## Fontes efetivamente abertas

Raiz local: `D:\WorkspaceLocal\Minecraft Mods\src\Models\book_of_dragons`.

| Espécie | Projeto reconstruído | Modelo compilado original | Rig e animações originais |
|---|---|---|---|
| Night Fury | `mobs/dragons/nightfury.bbmodel` | `originais/core/fauna/dragons/nightfury.fmdl` | `originais/core/fauna/dragons/nightfury.frig` |
| Gronckle | `mobs/dragons/gronckle.bbmodel` | `originais/core/fauna/dragons/gronckle.fmdl` | `originais/core/fauna/dragons/gronckle.frig` |

Foram também lidos `LEIA-ME.md`, `ferramentas/build_models.py`, `ferramentas/DumpModels.java`, `ferramentas/ExtractCore.java`, `ferramentas/validate_models.py` e `validacao.json`. Os dados legíveis examinados são exatamente:

- `originais/decodificado/dragons/nightfury.fmdl.json`;
- `originais/decodificado/dragons/nightfury.frig.json`;
- `originais/decodificado/dragons/gronckle.fmdl.json`;
- `originais/decodificado/dragons/gronckle.frig.json`.

As bindings de comportamento/animação lidas estão em `originais/jar/assets/bookofdragons/animation_bindings/nightfury.json`, `originais/jar/assets/bookofdragons/animation_bindings/gronckle.json` e no template herdado `originais/jar/assets/bookofdragons/animation_bindings/templates/dragon.json`.

O JAR atual `E:\Modding\Minecraft\Curseforge Modpacks\Instances\Cursed Chronicles\mods\bookofdragons-1.4.2-1.21.1.jar` foi conferido por SHA-256. O resultado `68a1a46931ee2902ee9e1c7763ede6b4fe203343e3c2fcfb2b4a8fcadbb0ed82` coincide com a origem registrada no `LEIA-ME.md`, mesmo com nome de arquivo diferente. Isso vincula a análise ao mesmo conteúdo extraído, sem presumir que versões distintas sejam equivalentes.

## Formato e limites: não são exports GeckoLib comuns

Os `.fmdl` e `.frig` são binários Fauna. O projeto local já os decodificou com classes do próprio motor; o conversor não tentou lê-los como `minecraft:geometry`. O `.fmdl` descreve cantos, faces, UV por vértice, materiais, referências de bone e perfis de membrana. O `.frig` descreve hierarquia, pivôs, rotações de repouso, sockets, expressões e clips.

Os `.bbmodel` usam `model_format: free` e elementos do tipo `mesh`: 284 no Night Fury e 282 no Gronckle. São reconstruções editáveis, não os projetos autorais. Usar malhas preserva coordenadas dos cantos e UV individual, inclusive orientações já incorporadas nos vértices. Isso não significa que cada peça seja uma superfície orgânica arbitrária: muitas preservam a construção de um cubo rotacionado. O envelope alinhado aos eixos de uma peça não equivale às dimensões autorais de seu cubo.

O relatório `validacao.json` registra uma conferência anterior de Nightfury no Blockbench, mas essa conferência pertence à extração original. **Nesta sessão não foram abertos Blockbench, Minecraft, cliente ou servidor.** Foram inspecionados os arquivos e produzidas capturas offline de referência.

O script [study_book_of_dragons.py](../../../../scripts/hyde/study_book_of_dragons.py) calcula a pose de repouso a partir dos cantos e da hierarquia decodificada. A interpretação foi confrontada com `Pose.rest`, `PoseFk` e `ModelMath.corner` da biblioteca local `faunaengine-1.3-1.21.1-neoforge.jar`, por inspeção de bytecode: cada canto segue a matriz de seu `follow`, e as matrizes dos bones compõem suas rotações ao redor dos pivôs com a hierarquia dos pais.

As capturas usam material opaco neutro. Não simulam alpha, camadas genéticas, sombreamento do jogo, subdivisão ou dinâmica das membranas. As asas estão abertas na pose estrutural; isso não é a pose de repouso animada da criatura em jogo. O recorte sem asas remove também os perfis de membrana pertencentes a bones do corpo, não apenas os elementos cujo nome contém `wing`. Cada quadro tem enquadramento independente: não é uma comparação de escala entre espécies.

## Inventário verificado

| Dado | Night Fury | Gronckle |
|---|---:|---:|
| Peças compiladas / meshes no `.bbmodel` | 284 / 284 | 282 / 282 |
| Bones do rig | 158 | 92 |
| Clips originais | 47 | 23 |
| Resolução UV do modelo | 512 × 512 | 256 × 256 |
| Perfis de membrana | 30 | 18 |
| Peças com cantos seguindo mais de um bone | 30 | 18 |

Detalhes extraídos: [Night Fury](references/nightfury-structure.json) e [Gronckle](references/gronckle-structure.json). A contagem explica a estrutura, mas não mede qualidade artística. Reduzir esses modelos a poucas caixas, usando apenas seus envelopes, apagaria justamente as transições que o usuário pediu para estudar.

## Night Fury: continuidade do quadrúpede sem depender das asas

![Construção de referência Night Fury](references/nightfury-construction.png)

### Tronco, pescoço e cabeça

O eixo corporal é separado em `upper_body`, `upper_torso` e `lower_torso`, com controles intermediários de rotação. `upper_body` tem repouso X de aproximadamente -15°; `lower_torso`, +10°. A linha de ação já está distribuída na hierarquia. O corpo não é uma caixa uniforme à qual o pescoço foi acrescentado horizontalmente.

`upper_torso` contém quatro peças. A peça compilada 30 tem largura de 13 unidades e arestas laterais inclinadas nos planos Y/Z; a peça 31 tem largura de 11.75 e outra orientação; as peças 36 e 38 ampliam e recompõem planos superiores/laterais. As coordenadas dos cantos demonstram essas orientações diretamente. Por exemplo, na peça 30, uma aresta vai de Y/Z `(17.030453, -3.864051)` a `(25.842953, 0.854700)`. Substituir a peça por sua caixa alinhada aos eixos destruiria esse plano inclinado.

O pescoço usa `neck1rot > neck1` e `neck2rot > neck2`, antes de `head0rot > head0`. Cada segmento possui cinco peças. Entre as principais, `neck1` possui uma seção de largura 12 e `neck2`, largura 10. As peças complementares inclinam o contorno e evitam um único degrau entre peito e crânio. Os pivôs de `neck1` e `neck2` estão em Z aproximadamente 1.79825 e -5.20175; o pivô de `head0` está em -12.14764. Há espaço distribuído para curvatura cervical em vez de toda a mudança ocorrer numa junta isolada.

O crânio concentra 38 peças em `head0`, além de estruturas faciais em filhos. Essa distribuição é significativa: o aspecto reconhecível da cabeça não vem de um cubo craniano com um focinho retangular aplicado. Peças oblíquas constroem teto, laterais e bochechas. As peças 60 e 62 têm envelopes locais semelhantes, cerca de 9.92 × 5.27 × 10.31 unidades, mas estão orientadas em lados opostos do rosto; ler só os três tamanhos perderia sua função.

Não se propõe copiar o rosto achatado do Night Fury. A técnica relevante é orientar planos faciais e encaixar sua transição cervical com intenção, depois de a face do Hyde ter sido aprovada conceitualmente.

### Mandíbula e expressão

`lower_jaw` é filho de `head0`, com pivô aproximadamente `(-0.07287, 21.76507, -13.50779)`. Há 22 peças diretamente associadas à mandíbula, e dentes/partes da boca possuem controles próprios. A relação de massa é construída ao redor da articulação posterior, não por desenhar uma faixa de boca num bloco frontal.

O clip `animation.nightfury.bite` dura 0.5833 s e possui tracks de `lower_jaw`, `bottom_teeth`, `top_teeth`, `neck1rot`, `neck2rot` e `head0rot`. A mordida envolve pescoço e cabeça, além de abrir uma peça isolada. `animation.nightfury.blink`, de 0.1667 s, controla as quatro pálpebras separadamente. Os bones `L_eye`, `R_eye`, `L_pupil`, `R_pupil` e as pálpebras também permitem que direção do olhar e fechamento não sejam a mesma operação.

A binding acrescenta overlays como `alert_left`, `alert_right`, `sniff`, `side_eye`, `surprised`, `look_back` e estados de cansaço. Isso confirma uma intenção expressiva além de agressividade constante. Não significa que todos esses estados tenham de ser copiados para o Hyde nesta etapa.

### Membros integrados

A cadeia dianteira é nomeada explicitamente `L_F_upperarm > L_F_forearm > L_F_paw`, com dedos filhos; o lado direito possui a cadeia correspondente. Os pivôs esquerdos são aproximadamente:

- úmero: `(-6.43677, 19.87341, 2.77503)`;
- antebraço: `(-6.36854, 10.85579, 4.13548)`;
- pata: `(-5.95403, 2.15748, 4.31642)`.

As rotações de repouso não são zero: úmero em X ≈ -34.07°, antebraço ≈ +60.50° e pata ≈ -31.28°, acompanhados de pequenas rotações laterais. A cadeia distribui o contraângulo antes de animação ou correção de apoio. Há uma peça no úmero, quatro no antebraço, duas na pata e dedos separados. A geometria próxima ao antebraço alarga e recompõe sua seção em vez de manter um pilar da mesma espessura.

A cadeia traseira tem `L_B_thigh`, `L_B_lowerleg` e `L_B_paw`, com controles intermediários e dedos. A coxa e a porção inferior têm pivôs e orientações distintos. A binding de passos referencia exatamente root/mid/foot para cada um dos quatro membros, com alcance vertical e região de contato. Portanto, a postura percebida em jogo depende também da adaptação procedural ao chão, não apenas dos clips do `.bbmodel`.

### Cauda segmentada

A binding declara a sequência `tail`, `tail2`, `tail3`, `tail4`, `tail5`, `tail6`, `tail7`. A cadeia real também intercala controles de rotação; não são sete caixas desconectadas. As três primeiras seções principais medem aproximadamente 9 × 7.5 × 10, 7.5 × 6 × 10 e 6 × 4.5 × 11 unidades. Há redução progressiva de seção e alongamento, mantendo pivôs consecutivos. Outras peças pertencem às estruturas caudais dracônicas.

O comportamento axial inclui rigidez, limite de dobra, cones e atraso entre segmentos. A técnica relevante para uma futura cauda mamífera do Hyde é distribuir curvatura e atraso; nadadeiras, espinhos e proporções da cauda do dragão não são transferíveis.

## Gronckle: robustez construída por planos e transições

![Construção de referência Gronckle](references/gronckle-construction.png)

### Massas do tronco

O Gronckle tem 12 peças em `lower_torso` e cinco em `upper_torso`. Entre as principais, a peça 0 de `lower_torso` tem envelope aproximado 23 × 15.20 × 10 unidades; a peça 1, 17.80 × 17.30 × 14.39. No tórax anterior, a peça 2 mede aproximadamente 16 × 20.55 × 12 e a peça 4, 21.64 × 14.44 × 10.09. São seções com larguras e profundidades cruzadas e sobrepostas, não um único barril com pequenos enfeites cobrindo as bordas.

`upper_body` e `upper_torso` têm repousos X de cerca de -7.5° e +7.5°; `lower_torso`, +7.5°. As orientações dos cantos e a hierarquia alteram a sequência dorsal/ventral. A captura neutra mostra que grande parte da massa robusta existe antes da textura, embora por ser opaca também deixe mais evidentes todas as superfícies de suporte.

O Hyde não deve herdar a largura, ventre, pescoço curto ou proporção atarracada do Gronckle. A aplicação útil é recompor uma massa em seções orientadas e contínuas, sem confundir robustez com placas sobrepostas em todas as faces.

### Pescoço, bochechas e mandíbula

`neck1` possui três peças. Uma delas tem largura de 17 unidades, enquanto a peça craniana 9 tem largura de aproximadamente 16.80. Essa proximidade de seção permite encaixar a cabeça no pescoço sem um tubo fino sustentando uma cabeça larga. Partes inclinadas da frente e das laterais modificam o contorno da face.

`head0` contém 30 peças; `lower_jaw`, 45. A mandíbula tem muitas peças laterais e curvas de contorno, com articulação própria, não uma tampa plana única. O pivô mandibular está aproximadamente em `(-0.40874, 24.52507, -11.08748)`, e seu repouso X é +10°. A peça mandibular 19, por exemplo, possui cantos que mudam simultaneamente X, Y e Z; reduzir seu envelope local 8.64 × 10.09 × 13.20 a uma caixa fixa apagaria o eixo que compõe a bochecha.

O clip `animation.gronckle.bite`, de 0.8333 s, coordena `neck1`, `head0` e `lower_jaw`. O `blink`, de 0.1667 s, controla pálpebras superiores e inferiores dos dois olhos. A personalidade da face depende dessas relações, além dos materiais.

### Apoio e extremidades

O membro anterior tem uma peça proximal de aproximadamente 4.5 × 9 × 4.5 unidades e cinco peças em cada antebraço. A pata possui três peças, além de dedos segmentados; os dentes, garras e extremidades não são um simples bloco retangular de contato. As seis peças em cada porção inferior da perna posterior recompõem planos da articulação e do apoio.

A binding usa a mesma separação root/mid/foot por membro e parâmetros próprios de adaptação ao terreno. A relação entre núcleo corporal largo e membros curtos é específica do Gronckle. O aprendizado não é copiar os pés ou os comprimentos, mas evitar que a simplificação da planta de apoio retire dedos, articulação e personalidade da pata do Hyde.

A cauda do Gronckle usa apenas `tail > tail2` na cadeia axial, ao contrário dos sete segmentos do Night Fury. Ela concentra 14 e 19 peças nessas regiões, incluindo detalhes. Isso demonstra que quantidade de segmentos de rig e quantidade de peças visuais são decisões diferentes; não existe uma contagem universal a adotar.

## Asas e membranas: estudo separado do quadrúpede

Ambos possuem asas independentes. A arquitetura não deve ser transplantada para criar um segundo par de braços no Hyde.

No Night Fury, a cadeia esquerda inclui:

`L_wing > L_wing_base_rot > L_wing_base > L_wing_humerus_rot > L_wing_humerus > L_wing_radius > L_wing_sixthfinger > L_wing_fifthfinger > L_wing_fourthfinger > L_wing_ringfinger > L_wing_middlefinger > L_wing_forefinger > L_wing_fingertip`.

Vários dedos compartilham um pivô próximo de `(-49.67439, 26.87941, 2.6205)`, mas têm orientações e peças diferentes. Isso permite abrir um leque a partir de uma articulação comum. O Gronckle usa uma estrutura semelhante, mais curta, começando por `L_wing_base` e `L_wing_humerus`, além de bones próprios de membrana.

O achado principal está nos cantos: **as peças de membrana não pertencem rigidamente a apenas um bone**. Exemplo direto no Gronckle, peça compilada 268:

- o proprietário é `R_wing_humerus_membrane`;
- cantos diferentes seguem `R_wing_humerus_membrane`, `R_wing_humerus`, `R_wing_radius` e `R_wing_fifthfinger_membrane`;
- o perfil registra âncora, referências de dobra, proporção de repouso e flags de fixação/extensão.

No Night Fury, a peça 278 tem cantos que seguem `R_wing_radius` e `R_wing_sixthfinger`. A peça 265 é de propriedade de `lower_torso`, embora participe da membrana. Esconder apenas bones chamados `wing` não elimina todas as superfícies da asa. O modelo registra 30 perfis/peças multibone no Night Fury e 18 no Gronckle. Há valores de subdivisão 1 e 35, além de parâmetros `foldRef`, `restRatio`, `pinU0`, `pinU1`, `peakScale` e `edgeExtension`; o estudo preserva seus nomes, sem supor que sejam ângulos ou uma fórmula de tecido já resolvida para outro motor.

No projeto Blockbench, o conversor calculou os cantos em repouso pelo motor original e os colocou no grupo proprietário. **A deformação multibone e a física não são reproduzidas por esse agrupamento.** Girar o grupo inteiro no editor não demonstra como a membrana original se tensiona no jogo.

Para o Hyde, a consequência conceitual é desenhar a membrana ampla sustentada pelos membros anteriores e pelo tórax, sem vínculo com membros posteriores: onde o tecido fica guardado sob a pelagem e que bordas curvas se tensionam durante abertura. O tamanho, a distribuição e a função das asas dos dragões não são prescrição para essa membrana. Uma superfície retangular lateral que gira inteira, ainda que atravesse vários bones de suporte, não resolve por si só essa relação anatômica. A solução GeckoLib futura terá de respeitar o motor do mod; não há decisão ou implementação de adicionar Fauna Engine nesta etapa.

## Animação: clips, poses e controladores não são a mesma coisa

Nos arquivos originais, `animation.nightfury.glide` e `animation.gronckle.glide` têm duração `null` nos JSONs decodificados porque o motor usa uma sentinela de duração indefinida. O `.bbmodel` lhes atribui três segundos para prévia. **Não são clips autorais comprovadamente limitados a três segundos.** Suas curvas incluem expressões de `query.life_time`, além de constantes e funções periódicas. O estado de voo não se resume a uma sequência finita de keyframes.

Em repouso animado, o raio da asa do Night Fury recebe rotações muito diferentes da pose estrutural aberta; no Gronckle, `L_wing_radius` também possui uma orientação de recolhimento própria. Isso explica por que uma captura apenas de rest FK não pode ser chamada de “asa recolhida em idle”. Não foram renderizadas essas curvas como se fossem o runtime.

As bindings das duas espécies usam `extends: dragon`, definem locomoção terrestre/aérea e adaptação de passos. A binding específica do Night Fury acrescenta camadas de `fidget`, `grip`, `overlay`, `attack` e `blink`, condições de ativação e transições. Entre os exemplos, um overlay de surpresa reage à condição `fauna_startled`; o comportamento de curiosidade/observação recebe pools e condições distintas. A binding do Gronckle remapeia `sit` para `sit1` e ajusta os controladores e parâmetros de marcha/voo.

O template herdado `templates/dragon.json` também foi inspecionado. Ele separa `ground`, ativado por `q.transport_grounded`, e `air`, ativado por `q.transport_airborne`, com tempos próprios de entrada/saída e suavização. Em terra, seleciona postura e movimento separadamente: `idle`, `sleep`, `sit`, `warn`, `stalk`, `eat` e preparação de decolagem não são a mesma decisão que `walk`/`run`. O controller de ataque possui estados como `charge1_hold`, `charge2`, `breath_once`, `bite_once` e retorno a `still`, selecionados por condições de gameplay. As bindings específicas ajustam esse template em vez de duplicá-lo inteiro. Isso demonstra separação de responsabilidades nos dados, mas não prova todas as transições no jogo; os clips não foram testados no editor, sob física ou latência.

## UV, texturas e o que não confundir com forma

As faces possuem UV por vértice. Os `.bbmodel` conservam essa associação em cada mesh; não é seguro substituir tudo por UV de caixa automático esperando preservar o material. A orientação da face deve continuar associada à intenção do desenho.

O Night Fury inclui 34 opções de textura no projeto reconstruído. A primeira é `entity/genetics/nightfury/nametags/toothless.png`, 512²; as demais incluem `base.png`, máscaras de padrão e partes de equipamento. O Gronckle inclui nove opções, começando por `entity/genetics/gronckle/base.png`, 256², além de máscaras e materiais de equipamento. Essas listas não significam 34 ou nove skins completas prontas para alternância.

O motor compõe paletas e camadas genéticas em runtime. Uma máscara `base` ou `d_dorsal_stripe` não deve ser analisada como a coloração final do animal. As capturas de construção foram deliberadamente mantidas neutras para estudar a contribuição geométrica sem inventar a composição genética do jogo. O estudo não avalia acabamento final de textura desses dragões apenas pelas máscaras.

## Decisões concretas para o conceito do Hyde, sem modelá-lo agora

1. A linha cabeça–pescoço–cernelha–tórax–quadril precisa existir no desenho do organismo antes de decidir peças ou bones. O Night Fury demonstra uma cadeia cervical e dorsal distribuída, não uma cabeça presa a um tubo.
2. Membros anteriores fortes devem nascer de massa escapular funcional e terminar em punho, palma e dedos com direção. A força ursina não equivale a quatro pilares ou sapatos retangulares.
3. A face deve ser concebida em planos de crânio, órbitas, bochechas, focinho e ramo mandibular. O aprendizado das referências é o encaixe entre esses planos, sem copiar cabeça de dragão, expressão do Night Fury ou mandíbula do Gronckle.
4. A juba pode acompanhar e reforçar o arco anatômico, mas não substituir o pescoço nem esconder falhas de ligação entre massas. A nova diretriz do Warg e do urso é anatômica; as referências de dragão orientam a futura tradução geométrica.
5. A cauda longa mamífera pode distribuir curvatura, atraso e expressão em segmentos futuros, mantendo continuidade de seção. As nadadeiras e proporções dracônicas não pertencem ao Hyde.
6. Conforme os refinamentos pedidos sobre a v7, o patágio mantém superfície ampla, contorno mais curvo e recolhimento quase oculto, mas se liga somente aos membros dianteiros e tórax. Os posteriores ficam livres. A experiência Fauna mostra a importância de vínculos múltiplos e espaço para recolhimento; não fornece anatomia, área ou membrana pronta para importar.
7. A complexidade deve resultar das necessidades da anatomia aprovada. Nem o teto de poucas dezenas de cubos nem copiar centenas de peças das referências resolve identidade artística.

**Conclusão da Etapa 3A neste estudo:** os arquivos foram acessíveis e interpretáveis, com limitações explícitas de reconstrução/editor e dinâmica. Eles sustentam decisões de continuidade, articulação e membrana; não autorizam iniciar a geometria do Hyde antes de aprovação conceitual. Nenhuma peça, UV, textura, rig ou animação de terceiros foi usada para compor o Hyde.
