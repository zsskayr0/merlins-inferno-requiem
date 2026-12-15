# Hyde — Etapa 1: estudo das referências reais

> Etapa 1 aprovada pelo usuário em 12/12/2026. Este documento preserva o estudo e seu ponto de aprovação original. As três propostas posteriores estão na [Etapa 2](../explorations/02/README.md), aguardando decisão anatômica.

Data: 12/12/2026. Esta entrega é análise, não uma proposta visual do Hyde. A geometria, anatomia, silhueta, UV e textura do protótipo rejeitado não são base para a próxima versão. Não foram produzidas novas silhuetas, rig ou textura do Hyde nesta etapa.

## O que foi efetivamente examinado

Foram abertos como dados os arquivos `maneater_boar.bbmodel`, `rabid_dog.bbmodel`, `giant_rat.bbmodel`, `scourge_beast.bbmodel`, `cleric_beast.bbmodel` e `brick_troll.bbmodel`, cada um em sua subpasta de `D:\WorkspaceLocal\Minecraft Mods\src\Models\Bloodborne\mobs`, com seus respectivos PNG e `.animation.json`. Para distinguir reconstrução de fonte canônica, suas geometrias também foram lidas diretamente de `BloodborneInMinecraft-Alpha3.0.jar`, em `assets/bloodborne/geo/<nome>.geo.json`.

No mod, foram examinados `imp.geo.json`, `flesh_golem.geo.json` e `starved.geo.json`, com suas texturas, animações e classes de modelo/render. São exemplos presentes em `src/main/resources/assets/merlins_inferno/{geo,animations,textures/entity}` e em `src/main/java/dev/zsskayr/merlins_inferno/client`.

As referências de design consultadas incluem `Hyde-game-design.md`, o pedido do Project Hyde, `task-Wyverns.md` e `note-O papel das Wings, Wyverns e o Halo na progressão de mundo.md`, os dois últimos na pasta Ecos `Dev/Merlin's Inferno Requiem/RM - Rota Mundana`. A anatomia do Hyde continua própria: a especialização de mobilidade, as idades, os números de atributos e a escala das Wyverns não definem a forma ou o crescimento do Hyde.

O script [study_reference_assets.py](../../../scripts/hyde/study_reference_assets.py) produz as medições, hashes das fontes e capturas em [references](references). O utilitário [reference_renderer.py](../../../scripts/hyde/reference_renderer.py) contém apenas matrizes e rasterização; não contém anatomia, UV, paleta ou poses do protótipo rejeitado. Nenhum pixel ou cubo das referências foi colocado nos assets de runtime do Hyde.

## Confiabilidade da inspeção

Os projetos Blockbench locais foram reconstruídos a partir de um JAR; o `LEIA-ME.txt` informa que as animações foram preservadas em arquivos separados. Eles são úteis para estudar organização, mas não devem ser tratados como a fonte final do render em jogo.

Há uma divergência concreta de convenção: no Scourge Beast, o cubo `rightforearm` de origem `[-9.7, 1.96243, -11.69139]` e rotação X de `-27°` no Geo canônico aparece espelhado em X e com X de `+27°` no `.bbmodel`. A reconstrução converteu os cubos, mas preservou as rotações originais dos grupos. Misturar essas duas convenções no mesmo rasterizador produzia membros separados. As capturas antigas não sustentavam uma análise de silhueta e foram descartadas como evidência.

As novas capturas usam o Geo canônico com as conversões verificadas nos sources locais de GeckoLib 4.8.4: pivô X negado; origem X do cubo igual a `-(originX + sizeX)`; rotações `(-X, -Y, +Z)` em cubos **e bones**; composição Z × Y × X. Não foi alterado nenhum arquivo de referência.

Outro cuidado concreto é a resolução UV: Scourge Beast tem PNG 256² com UV lógico 128²; Cleric Beast, PNG 512² com UV lógico 256²; Brick Troll, PNG 256² com UV lógico 128². Isso consta em `textures[].uv_width/uv_height` dos projetos e nas propriedades do Geo canônico. O script aplica o fator de escala; amostrar a primeira metade do PNG dava uma leitura incorreta da textura.

As imagens são capturas **offline da pose de repouso/exportação**. Cleric Beast e Brick Troll estão com braços abertos nessa pose; ela não representa a postura de jogo. O rasterizador simplifica `mirror_uv`, inflação dos cubos, iluminação, transparência parcial e render layers. Os quadros recortam cada vista independentemente e não compartilham escala entre espécies. Portanto, eles permitem comparar a contribuição das massas e máscaras, mas não certificam pixels finais, clipping animado ou proporções montadas no jogo. Blockbench e Minecraft não foram iniciados.

No painel “SOLID VOLUMES”, os planos de espessura exatamente zero são ocultados para não transformar recortes de pelo em placas opacas. Nos estudos de alpha há três versões com a mesma câmera: material original; RGB neutro preservando a máscara original; todos os planos opacos. A última é explicitamente um diagnóstico da malha de suporte, não a silhueta da criatura.

## Inventário medido

Dimensões de cubos abaixo são unidades do arquivo, na ordem X × Y × Z, antes da escala de render. Não são blocos nem medidas comparáveis diretamente entre espécies.

| Referência | Cubos | Sólidos / planos zero | Bones | PNG / UV lógico |
|---|---:|---:|---:|---|
| Maneater Boar | 99 | 97 / 2 | 83 | 256² / 256² |
| Rabid Dog | 79 | 70 / 9 | 72 | 128² / 128² |
| Giant Rat | 99 | 73 / 26 | 64 | 128² / 128² |
| Scourge Beast | 177 | 152 / 25 | 85 | 256² / 128² |
| Cleric Beast | 201 | 153 / 48 | 87 | 512² / 256² |
| Brick Troll | 117 | 101 / 16 | 65 | 256² / 128² |
| Imp | 44 | 44 / 0 | 11 | 64² / 64² |
| Flesh Golem | 138 | 131 / 7 | 76 | 256² / 256² |
| Starved | 195 | 195 / 0 | 93 | 256² / 256² |

“Poucos volumes” descreve a organização das massas principais, não a contagem total dos modelos. Dedos, mandíbula, dentes, orelhas, planos de pelagem, pivôs intermediários e adereços consomem parte relevante dos elementos. O Imp, por exemplo, não tem plano matematicamente zero, mas partes das membranas têm apenas aproximadamente `0.00124` unidade de espessura: classificar por contagem sem olhar a função seria enganoso. A contagem de bones também não mede detalhe geométrico.

## 1. Rabid Dog: transição entre tórax, pescoço e focinho

[Prancha de volumes, material e cabeça](references/rabid_dog-study.png) · [Atlas ampliado sem suavização](references/rabid_dog-atlas.png) · [Medições](references/rabid_dog-measurements.json)

O quadrúpede tem três massas de tronco fáceis de identificar: `hip` 13 × 16 × 14; `body1` 11 × 15 × 18; `body2` 14 × 18 × 17. O tórax anterior é mais largo e profundo que a seção intermediária; esta estreita antes da pelve, em vez de manter uma caixa uniforme. A diferença de largura entre `body1` e `body2` é cerca de 27%. Não é necessário esculpir uma placa para cada músculo para comunicar essa distribuição.

O pescoço, 7 × 9.5 × 15, sai desse tórax mais largo e recebe uma inclinação no grupo. Antes do crânio, `head2` adiciona uma massa 7.96 × 8 × 6, rotacionada em X no arquivo canônico. O crânio principal mede 8.5 × 7 × 10. Dois volumes de focinho, 5 × 3 × 7 e 5.5 × 5 × 6, mudam largura e profundidade da face. A cabeça não é uma caixa única com um nariz aplicado na frente: há mudança de seção entre nuca, crânio, ponte do focinho e ponta.

A mandíbula possui volumes próprios de 8 × 3 × 9, 5.5 × 2.5 × 5.1 e 5 × 3.5 × 7.1, ligados a `jaw_root > jaw`. Isso permite fechar a boca mantendo articulação posterior. O atlas coloca áreas escuras de cavidade, dentes claros e bandas de tecido nos volumes correspondentes; não exige um cubo por dente visível. As bandas claras acompanham a face e o pescoço, enquanto o vermelho aparece em regiões específicas de carne exposta e extremidades. A aparência não vem de um campo de ruído com a mesma amplitude no corpo todo.

O membro dianteiro afunila de 5 × 14 × 9 para 4 × 10 × 6 e depois 3 × 12 × 4. Há transição de espessura e hierarquia até o pé e seus dedos. A textura reforça tendões e exposição de tecido, enquanto o esqueleto de volumes determina onde o membro flexiona.

As animações confirmam a separação funcional: `walk` tem 1.54167 s e `run`, 0.66667 s. Em `run`, mandíbula, cabeça e pescoço têm canais separados; o canal da mandíbula alterna valores X de 72.5° e 47.5°. São valores de animação do arquivo, não abertura absoluta certificada da boca no jogo. A lição é coordenação entre peças articuladas, não usar a cabeça inteira como uma peça rígida.

**Aplicável ao estudo do Hyde:** distribuição de seções e transição cervical. **Não transferir:** proporção esguia, focinho canino ou postura de cão, que descaracterizariam a espécie.

## 2. Maneater Boar: massa anterior contínua e rosto encaixado no pescoço

[Prancha](references/maneater_boar-study.png) · [Atlas](references/maneater_boar-atlas.png) · [Medições](references/maneater_boar-measurements.json)

A sequência dorsal é construída por massas grandes e sobrepostas: `body` 25.23 × 31.32 × 15.66; `body2` 27 × 35.67 × 18.27; `body3` 28.9 × 35.67 × 16.53; `body4` 27.2 × 36.54 × 17.4. As rotações X dos cubos principais incluem +7.5°, -17.5° e +2.5° no Geo canônico. Sobreposição, diferença de largura e inclinação criam um arco contínuo; empilhar caixas de tamanhos iguais não teria o mesmo resultado.

Da frente do tórax ao rosto, a largura reduz progressivamente: `neck` 23.49, `neck2` 19.9, crânio 18.096 e focinho principal `nose2` 9.048. O estreitamento acontece em várias seções, sem um colar arbitrário separando cabeça e tronco. A cabeça recebe também uma cobertura superior fina, ponte do focinho e volumes distintos de lábio. Os seis cubos da mandíbula e três segmentos da língua explicam o espaço interno da boca; a cavidade não é somente uma faixa preta no lado de fora.

Há poucos cubos grandes para o ventre e pescoço, mas muitos pontos específicos para o rosto, dedos e articulações. O atlas cria dobras verticais nas seções cervicais e valores mais escuros sob o corpo. Áreas claras largas sugerem mudanças de superfície; o sangue é localizado em marcas e zonas inferiores. Não há necessidade de transformar cada dobra pintada em lâmina geométrica.

O membro anterior tem seção proximal 6.525 × 12.528 × 11.223, seguida de 7.308 × 9.57 × 10.092 e peças distais mais estreitas. A seção intermediária mais robusta ajuda a quebrar a leitura de coluna reta. Os grupos de membro têm rotações e pivôs próprios; a conexão não depende de colar uma caixa de pé na base de um cilindro imaginário.

Em `walk` (1 s), `neck`, `neck2`, `head` e `jaw` trabalham separadamente, com deslocamentos pequenos do corpo. Em `attack1`, o arquivo distribui rotação, posição e escala entre pescoço e cabeça. Isso mostra que articulação e compressão podem reforçar a transição de massas. Não é justificativa para copiar durações nem deformações específicas dessa criatura.

**Aplicável:** continuidade de massa anterior e integração do rosto. **Não transferir:** ventre muito volumoso, pernas pequenas, largura e caráter pesado do javali; esses aspectos contradizem o Hyde ágil.

## 3. Giant Rat: cabeça construída por metades e pelagem que participa da borda

[Prancha](references/giant_rat-study.png) · [Contribuição do alpha](references/giant_rat-alpha-study.png) · [Atlas](references/giant_rat-atlas.png) · [Medições](references/giant_rat-measurements.json)

As massas do corpo reduzem de `hip` 16 × 15.6 × 16.8 para `body1` 12 × 13.5 × 13.2 e `body2` 10.2 × 10.2 × 9.8. Isso produz um corpo traseiro mais desenvolvido e uma frente mais baixa, outra distribuição anatômica que não é uma simples escala do cão ou do javali.

Em `heads`, dois volumes principais de 6 × 6.96812 × 10.37668 têm rotações Y opostas de aproximadamente ±7.5°, além de pequena inclinação em X/Z. O encontro dessas peças altera o plano da face. Pequenos volumes próximos dos olhos e uma mandíbula separada completam o rosto. O fechamento frontal não depende de acrescentar vários cubos decorativos sobre um cubo central intacto.

O maxilar inferior começa em 8.64 × 3.81846 × 9.14701 e tem peças mais estreitas adiante. Os incisivos claros e a região dos olhos concentram contraste; o resto do animal usa variação menor de valor. Há 26 planos matematicamente sem espessura. Parte da pelagem e dos bigodes depende da máscara alpha: a prancha compara a superfície recortada com seus retângulos de suporte opacos. Os retângulos não são placas anatômicas.

O atlas tem mechas agrupadas que seguem o fluxo do corpo. A silhueta recebe pontas de pelo espaçadas; isso não equivale a espalhar protuberâncias sólidas em todas as superfícies. A textura e os planos mudam o contorno de modo localizado, enquanto os volumes centrais mantêm a anatomia legível.

**Aplicável:** construir planos faciais por orientação e usar bordas orgânicas pontualmente. **Não transferir:** identidade de roedor, incisivos, olhos ou cauda dessa espécie.

## 4. Scourge Beast: poucos núcleos de tronco sob uma periferia complexa

[Prancha](references/scourge_beast-study.png) · [Contribuição do alpha](references/scourge_beast-alpha-study.png) · [Atlas](references/scourge_beast-atlas.png) · [Medições](references/scourge_beast-measurements.json)

O total de 177 cubos não significa 177 músculos. Os primeiros núcleos de `body` medem 9 × 8 × 11 e 7 × 7 × 14, com X de -3° e +21° no Geo canônico. Em `torso`, as massas principais são 11 × 7 × 13, 7 × 11 × 13 e 12 × 8 × 6, com X de +2°, -5° e +12°. A sobreposição dessas seções dá direção ao lombo e ao tórax antes de qualquer detalhe de pelo.

O braço anterior usa massas 4 × 9 × 4 e 3 × 10 × 3.5. O antebraço é dividido em seções 3 × 7 × 3.5 e 3 × 10 × 3.5, com rotações próprias. As mãos têm palma, dedos e falanges; é nessa periferia articulada e na cabeça que uma parte relevante da complexidade se concentra. Não há uma cobertura de blocos iguais para sugerir força.

Na cabeça, volumes 6 × 6.5 × 6 e 5.4 × 6 × 10 definem crânio e extensão frontal. Dois cubos 4 × 4 × 4 rotacionados em Z de ±45° mudam os planos laterais. A mandíbula tem um núcleo 5 × 4.99 × 11 e peças mais finas; os dentes de alto contraste são principalmente lidos no material correspondente. Essa combinação dá mais informação ao rosto que aumentar a quantidade de blocos sobre a testa.

Os 25 planos zero e a textura de pelos ampliam a periferia dos ombros e costas. No estudo de alpha, o núcleo sólido permanece relativamente estreito; a máscara produz a borda irregular da pelagem. O atlas é majoritariamente escuro, mas contém mechas com direção e grupos reconhecíveis. Dentes, áreas dos olhos e garras recebem faixas de valor distintas. É um padrão com intenção espacial, não ruído uniforme.

O `walk` de 2 s distribui rotação em torso, pescoço, cabeça, corpo e antebraço. Alguns canais não fecham no mesmo valor exato; por isso a mera existência de um loop não é prova de uma transição perfeita. Não foi reproduzida a animação no runtime.

**Aplicável:** hierarquia entre tórax forte, cintura e periferia articulada; contraste focal. **Não transferir:** anatomia de fera lupina, membros muito longos ou a aparência do rosto.

## 5. Cleric Beast: a distinção entre suporte geométrico e superfície percebida

[Prancha](references/cleric_beast-study.png) · [Contribuição do alpha](references/cleric_beast-alpha-study.png) · [Atlas](references/cleric_beast-atlas.png) · [Medições](references/cleric_beast-measurements.json)

Este é o caso que mais demonstra por que olhar só cubos ou só textura é insuficiente. Há 201 cubos, dos quais 48 são planos zero. O `ribcage` combina núcleos 10 × 18 × 8, 16 × 5 × 4 e 12 × 12 × 10 com grandes planos de pelagem. Vistos opacos, esses planos parecem enormes placas retangulares; com o alpha correto, viram feixes irregulares.

As seções `torso` 7 × 6 × 5 e `uppe` 7 × 8 × 5 são muito mais estreitas que a região superior. A hierarquia de largura sustenta a imponência antes dos galhos, pelo e assimetria de braços. Os braços e antebraços da pose de exportação estão estendidos; não devem ser usados como referência de uma postura quadrúpede pronta.

O rosto não depende de uma esfera detalhada: há um núcleo 8.5 × 6 × 8 e comprimentos estreitos de 4 × 2 × 12 e 3 × 2 × 12, além de peças inclinadas para mandíbula/estruturas frontais. As pequenas seções e o encontro de eixos comunicam a estrutura; pelo e coloração acrescentam informação superficial e assimetria visual.

A textura possui feixes longos e áreas de carne estreitas, com muito espaço transparente ao redor. A versão de RGB neutro mantendo alpha continua mostrando o grande contorno orgânico. Isso prova que parte desse contorno vem da máscara, sem atribuir volume sólido ao retângulo que a carrega.

**Aplicável:** separar massa, periferia e material na avaliação. **Não transferir:** a silhueta colossal, galhada, assimetria ou a estrutura corporal da criatura.

## 6. Brick Troll: músculo por mudança de seção e superfície pintada

[Prancha](references/brick_troll-study.png) · [Atlas](references/brick_troll-atlas.png) · [Medições](references/brick_troll-measurements.json)

O tronco combina `onaka` 13 × 9.9 × 10.4 com `uppertorso` 14 × 10 × 12. Este recebe ainda peças 8 × 5 × 10 e 13 × 4 × 9.6, inclinadas em X de -26° e -18° no arquivo canônico. São camadas que mudam o plano do peito e da parte superior, não uma repetição de ressaltos do mesmo tamanho.

O braço tem duas massas 9 × 6 × 8 e 13 × 5 × 6; o antebraço reduz para 7 × 4 × 5 e 5 × 3 × 4. A diferença entre proximal, distal, mão e dedos distingue músculos e articulações. Planos adicionais pertencem à superfície e à roupa, não substituem essas massas.

O rosto parte de um volume 6 × 7 × 6 e outro 5.8 × 6 × 6 inclinado em X de -30°, com peças menores para a região frontal. A textura usa faixas escuras e claras para sugerir cavidade orbital e tecido ao redor, sem modelar cada sulco. A roupa tem linhas direcionais próprias, enquanto a pele trabalha com manchas maiores e bordas de valor. Essa distinção de materiais evita que toda a criatura receba o mesmo tratamento visual.

**Aplicável:** diferença entre músculo, articulação e superfície. **Não transferir:** postura humana, roupas ou aparência do troll.

## 7. Três criaturas do mod: o que preservar da identidade existente

### Imp

[Prancha](references/imp-study.png) · [Atlas](references/imp-atlas.png) · [Medições](references/imp-measurements.json)

São 44 cubos em 11 bones e atlas 64². Quarenta e dois cubos têm rotação própria. A cabeça principal mede aproximadamente 7.426 × 6.189 × 7.426 e o focinho, 4.951 × 2.475 × 2.475. Os chifres e volumes laterais saem em eixos diferentes; a leitura é feita por orientação de poucas peças grandes e por olhos claros sobre o rosto escuro. O tronco tem duas massas grandes inclinadas cerca de -55° em X, fazendo a postura curva aparecer na própria geometria.

As asas têm estruturas de suporte e lâminas quase sem espessura. Isso é uma referência técnica de material fino e pivôs, não uma autorização para colocar asas de Imp no Hyde. O material usa valores vermelhos agrupados e contraste focal dos olhos. O vermelho saturado pertence à identidade do Imp; o Hyde não precisa repeti-lo para parecer infernal.

### Flesh Golem

[Prancha](references/flesh_golem-study.png) · [Atlas](references/flesh_golem-atlas.png) · [Medições](references/flesh_golem-measurements.json)

Há 138 cubos e 76 bones, com muita articulação de mãos e dedos. `Body` tem massas 12 × 10 × 6 e 7.35 × 7.35 × 6.4. `Body2` amplia a seção superior com 14.355 × 11.9 × 7.83 e 10.9 × 12.905 × 9.28. `Neck` reduz para 5.1 × 6 × 5.1. A mudança de seção faz o torso convergir para a cabeça, em vez de usar um pescoço do mesmo diâmetro do peito.

O crânio `face_head` mede 10.4 × 7.8 × 10.4, e a mandíbula começa em 10.4 × 2.6 × 10.4. Os chifres curvos usam uma sequência de sete bones por lado; a curva depende de redução de seção e rotação acumulada. É um exemplo concreto de continuidade articulada, não de blocos isolados flutuando sobre o crânio.

O atlas organiza carne vermelha, osso claro, cavidades e costuras. O contraste mais claro distingue ossos, garras e dentes. Ele não transforma todos os contornos em linhas igualmente claras. O renderer aplica escala 0.6 e uma camada de glow separada; a captura offline não reproduz esse emissivo nem usa a escala como medida do Hyde.

### Starved

[Prancha](references/starved-study.png) · [Atlas](references/starved-atlas.png) · [Medições](references/starved-measurements.json)

São 195 cubos e 93 bones. A silhueta é magra, de membros anteriores longos, tórax elevado, cintura reduzida e cabeça muito projetada. Essa distribuição tem identidade forte e é uma referência para pensar relações de comprimento; não deve ser adaptada ao Hyde por deformação.

O torso inclui massas 7.2 × 9.8 × 8.6 e peças compridas inclinadas para coluna e peito. O braço esquerdo tem uma seção 2.3 × 13.211 × 2.65 e o antebraço, uma seção 1.65 × 16.782 × 2.05. Há uma mudança clara para a mão 3.65 × 2.1 × 3.6 e dedos separados. A própria geometria distingue suporte ósseo fino e extremidade de contato mais ampla.

A mandíbula é um bone de articulação, com peças filhas; procurar cubos diretamente em `jaw` e concluir que não existe mandíbula seria incorreto. Da mesma forma, `head` contém estruturas ramificadas e partes da face em grupos filhos. A leitura exige seguir a hierarquia.

Grande parte do atlas fica transparente para mechas, e a região facial concentra branco e vermelho sobre o preto. O corpo não é uniformemente salpicado: grandes zonas quase negras mantêm a massa unificada, enquanto pelos, boca, dentes e extremidades recebem detalhes específicos. Não é a quantidade total de variação cromática que produz a qualidade.

## Linguagem geométrica a levar à próxima avaliação

Esta seção define critérios para analisar futuras propostas, sem escolher uma anatomia ou gerar uma delas.

1. **A massa primária precisa funcionar antes da superfície.** Tórax, cintura, pelve, pescoço e cabeça devem ter relações de largura, profundidade e altura perceptíveis em frontal, perfil e três quartos. Um cubo por “parte nomeada” não garante anatomia.
2. **Mudança de eixo constrói forma.** Rotacionar e sobrepor volumes com uma função definida pode criar testa, ponte nasal, músculo e articulação. Repetir placas pequenas sobre uma caixa intacta acrescenta ruído e preserva a leitura da caixa.
3. **As transições precisam ser desenhadas.** Ombro não termina em degrau abrupto antes de um braço cilíndrico; nuca não precisa de um colar artificial; focinho não deve parecer um acessório encaixado no crânio.
4. **Cada detalhe deve ter uma responsabilidade.** Geometria altera seção, contorno, articulação ou superfície funcional. UV descreve pigmento, volume local, sulco, pelo, material e cavidade. Alpha pode recortar mechas ou membranas, mas o suporte retangular não é uma placa sólida.
5. **Contraste deve ter hierarquia.** Olhos, boca, garras e planos de proteção podem concentrar informação. Áreas grandes e quietas permitem ler músculos e peso. Textura granulada sobre todas as faces destrói essa hierarquia.
6. **Patágio precisa de anatomia demonstrável.** As referências não entregam um patágio de Hyde pronto. A próxima etapa terá que mostrar onde a membrana nasce, onde acompanha membros anteriores e posteriores, como tensiona e onde se guarda. Abertura não pode ser apenas escalar um retângulo ao lado do corpo.
7. **A função de montaria deve ser julgada na escala do jogador.** Apenas a próxima etapa, depois de aprovada esta análise, deverá comparar pelo menos três anatomias realmente distintas em frontal, perfil, três quartos e pose de planagem, com o mesmo jogador de referência. Não basta alterar chifres, cor ou quantidade de cubos de uma mesma estrutura.

## Limites e próximo ponto de aprovação

Esta análise não estabelece o crânio, a postura, a paleta, a topologia, a hitbox, o rig ou a dimensão final do Hyde. Não reaproveita a geometria rejeitada e não declara o protótipo anterior artisticamente aproveitável.

Foram feitas leitura de arquivos e inspeção de capturas offline, sem abrir aplicativos nem iniciar o Minecraft. Não houve validação de animação no Blockbench, teste de clipping em jogo, iluminação dos biomas ou posição real do cavaleiro. Os planos e UVs de terceiros são evidência de estudo e não material de produção do Hyde.

**Etapa 1 entregue para revisão. A Etapa 2 — três propostas anatômicas novas, simples e comparáveis — permanece bloqueada até aprovação do usuário.** Rigging refinado e textura elaborada também aguardam suas respectivas aprovações posteriores.
