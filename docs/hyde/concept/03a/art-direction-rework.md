# HYDE — ART DIRECTION REWORK

**Projeto:** Merlin's Inferno  
**Área:** Creature Design, Modeling, Texturing & Animation  
**Status:** Revisão integral da direção artística após rejeição da Etapa 2

## 1. Rejeição das propostas anteriores

As três propostas apresentadas na Etapa 2, Ursina, Primordial e Abissal, foram rejeitadas.

Embora exista uma evolução na economia geométrica em comparação com o primeiro protótipo, nenhuma das três apresenta qualidade artística, identidade visual, organicidade ou personalidade suficientes para representar o Hyde.

Os principais problemas identificados são:

- Anatomia excessivamente rígida e artificial.
- Construção corporal baseada em volumes retangulares anexados uns aos outros.
- Ausência de continuidade anatômica entre tronco, pescoço, ombros e membros.
- Cabeças genéricas, remetendo a bovinos, javalis, rinocerontes ou Ravagers.
- Articulações pouco naturais.
- Patas semelhantes a blocos de sustentação.
- Silhuetas pouco expressivas.
- Ausência de uma postura genuinamente predatória.
- Patágio visualmente desconectado da anatomia.
- Pouca percepção de agilidade.
- Falta de identidade artística compatível com as referências apresentadas.

As três propostas possuem diferenças de proporções, mas compartilham essencialmente a mesma metodologia de construção geométrica.

O problema, portanto, não está exclusivamente na quantidade de cubos, mas na maneira como a criatura está sendo concebida e traduzida para o ambiente tridimensional.

A redução da complexidade geométrica não deverá resultar em uma criatura composta por caixas simplificadas sem personalidade.

Não produza uma quarta proposta seguindo a mesma metodologia.

Preserve os três estudos anteriores exclusivamente como registro do desenvolvimento. Nenhum deles deverá ser utilizado como base para a geometria definitiva.

## 2. Preservação da engenharia

Esta revisão é exclusivamente artística.

Todos os sistemas de gameplay, arquitetura, especificações e funcionalidades previamente estabelecidos em `Hyde-game-design.md` permanecem válidos.

A sessão responsável pela engenharia deverá continuar trabalhando normalmente, utilizando o modelo temporário quando necessário.

Preserve:

- Entidade.
- Controlador de movimentação.
- Momentum.
- Drift.
- Salto.
- Planagem.
- Investidas.
- Sistemas de combate.
- Domesticação.
- Resolve.
- Friendship.
- Personality.
- Traits.
- Stamina e Exhaustion.
- Persistência.
- Sincronização.
- Contratos técnicos já estabelecidos.

Caso a nova anatomia exija adaptações em pontos de montagem, hitbox, bones ou parâmetros de animação, documente essas necessidades e discuta-as com a sessão de engenharia antes de realizar alterações.

Não descarte trabalho funcional devido à rejeição da direção artística.

# 3. Nova metodologia de desenvolvimento

Um dos problemas das etapas anteriores foi tentar conceber simultaneamente uma criatura original e sua representação dentro das limitações geométricas do Minecraft.

Isso fez com que os cubos determinassem a anatomia da criatura, quando a anatomia deveria determinar a utilização dos cubos.

A partir desta revisão, diferencie claramente:

- Creature Design.
- Anatomia e silhueta.
- Direção artística.
- Tradução geométrica.
- Texturização.
- Rigging.
- Animação.

Não trate o Hyde como uma lista de características anatômicas que precisam receber um elemento geométrico correspondente.

A criatura precisa ser concebida como um organismo completo, com continuidade anatômica, proporções intencionais e identidade visual própria.

O objetivo não é gerar um arquivo `.geo.json` estruturalmente válido.

O objetivo é produzir uma criatura artisticamente convincente, cuja geometria também seja tecnicamente funcional.

# 4. Referências artísticas obrigatórias

As novas referências deverão ser analisadas considerando suas funções específicas.

Não misture indiscriminadamente referências anatômicas, referências de modelagem e referências de equipamentos.

## 4.1. Warg branco — Kingdom Under Fire II

**Categoria: anatomia, silhueta e distribuição de massa corporal.**

Esta é a principal referência para a organização anatômica geral do Hyde.

Observe:

- A musculatura concentrada na região anterior.
- A continuidade entre pescoço, cernelha, tórax e quadril.
- A juba dorsal.
- A postura predatória.
- A relação entre robustez e agilidade.
- A anatomia dos membros.
- A cauda longa e expressiva.
- A maneira como a pelagem contribui para a silhueta.

A criatura possui presença física sem depender de armaduras, espinhos excessivos ou ornamentações artificiais.

Utilize essa organização anatômica como referência.

O Hyde não deverá ser uma reprodução direta de um Warg.

## 4.2. Black Bear with Armor

**Categoria: anatomia ursina, brutalidade, presença física e equipamentos.**

Utilize esta referência para compreender:

- A robustez dos ombros.
- A musculatura dos membros dianteiros.
- A postura corporal.
- A anatomia das patas.
- A presença das garras.
- A expressividade facial.
- A percepção de força física.

A armadura deverá ser analisada separadamente da criatura.

A estética de proteção óssea e placas agressivas será utilizada posteriormente como referência para os equipamentos do Hyde.

Não incorpore essas placas artificialmente à anatomia natural.

## 4.3. Night Fury — Book of Dragons

**Categoria: referência prioritária de modelagem, articulação e continuidade geométrica.**

Os modelos do Book of Dragons deverão assumir um papel central na nova metodologia de modelagem do Hyde.

Analise especificamente o Night Fury, desconsiderando inicialmente suas asas.

O interesse principal está na estrutura quadrúpede da criatura.

Observe como o modelo estabelece:

- Continuidade entre cabeça, pescoço, tronco e quadril.
- Membros organicamente integrados ao corpo.
- Articulações convincentes.
- Postura dinâmica.
- Proporções compatíveis com movimentação ágil.
- Volumes rotacionados que suavizam a anatomia.
- Uma silhueta reconhecível.
- Cauda segmentada.
- Expressividade facial e corporal.

O Night Fury representa uma referência particularmente importante de como uma criatura quadrúpede complexa pode parecer natural dentro da linguagem geométrica do Minecraft.

Não reproduza sua cabeça, anatomia dracônica, proporções ou identidade visual.

O Hyde deverá utilizar técnicas semelhantes de construção, não parecer um Night Fury sem asas.

### Estrutura das asas

Analise separadamente as asas e seus mecanismos de articulação, quando os arquivos e animações estiverem disponíveis.

Identifique técnicas que possam ser reinterpretadas para:

- Abertura do patágio.
- Recolhimento.
- Tensão da membrana.
- Transições entre poses.
- Integração da membrana aos membros.

O Hyde continuará sendo uma criatura quadrúpede sem asas independentes.

## 4.4. Gronckle — Book of Dragons

**Categoria: referência prioritária de construção de massa corporal e organicidade geométrica.**

O Gronckle demonstra uma abordagem interessante para representar criaturas robustas sem depender de grandes caixas rígidas ou detalhes geométricos indiscriminados.

Analise:

- Construção de grandes volumes.
- Transições entre seções corporais.
- Integração dos membros.
- Relação entre mandíbula, bochechas e crânio.
- Distribuição dos detalhes geométricos.
- Uso de rotações.
- Utilização da textura para complementar a percepção de volume.
- Organicidade da silhueta.

O Hyde não deverá possuir as proporções atarracadas do Gronckle.

A referência serve para compreender como representar robustez dentro do Minecraft, não para reproduzir a anatomia da criatura.

A combinação desejada é a agilidade e continuidade anatômica observadas no Night Fury com a organização de massa e organicidade observadas no Gronckle.

### Inspeção dos arquivos

Caso os arquivos originais do Book of Dragons estejam disponíveis, inspecione diretamente:

- Arquivos `.bbmodel`.
- Geometrias exportadas.
- Hierarquia de bones.
- Pivôs.
- Rotações.
- UVs.
- Texturas.
- Animações.

Caso necessário, localize os recursos no workspace ou no JAR do mod, utilizando-os exclusivamente para estudo técnico e artístico.

Se os arquivos não estiverem disponíveis, utilize as referências visuais fornecidas e documente a limitação. Não declare ter analisado hierarquias ou animações que não conseguiu acessar.

Não reutilize, importe, recolora ou modifique diretamente os assets do Book of Dragons para criar o Hyde.

## 4.5. Demon Boar — Hydra Team

**Categoria: economia geométrica, pelagem e pixel art.**

Observe como a criatura utiliza:

- Grandes massas anatômicas.
- Cubos rotacionados.
- Planos transparentes.
- Recortes de pelagem.
- Texturas com agrupamento intencional de pixels.
- Detalhes concentrados na cabeça e na silhueta.
- Geometria relativamente econômica.

A imagem demonstra que uma criatura robusta pode apresentar uma aparência orgânica sem representar individualmente cada músculo, pelo ou estrutura anatômica.

Utilize essa metodologia, especialmente na construção da juba dorsal e da pelagem do Hyde.

Não reproduza sua anatomia suína.

## 4.6. Bloodborne

**Categoria: monstruosidade, acabamento artístico e qualidade de construção.**

As referências continuam disponíveis em:

`D:\WorkspaceLocal\Minecraft Mods\src\Models\Bloodborne`

Consulte também o estudo anteriormente produzido:

`docs/hyde/reboot/reference-study.md`

Os modelos já analisados continuam relevantes:

- Rabid Dog.
- Giant Rat.
- Scourge Beast.
- Cleric Beast.
- Brick Troll.
- Maneater Boar.

Utilize-os para compreender:

- Linguagem visual.
- Anatomia monstruosa.
- Economia de elementos.
- Construção facial.
- Continuidade de massas.
- Expressividade.
- Texturização.
- Organização geométrica.

O estudo anterior não precisa ser integralmente repetido.

Entretanto, suas conclusões deverão resultar em decisões concretas de modelagem.

## 4.7. Merlin's Inferno

**Categoria: consistência artística interna.**

Analise os modelos, texturas e animações já existentes no projeto.

O Hyde deverá coexistir visualmente com as demais criaturas do Merlin's Inferno.

A utilização de referências externas não deverá resultar em uma entidade que pareça pertencer a outro mod.

# 5. Hierarquia das referências

| Área | Referências prioritárias |
|---|---|
| Anatomia e silhueta | Warg branco e Black Bear |
| Construção geométrica | Night Fury e Gronckle |
| Articulações e rigging | Night Fury e Gronckle |
| Pelagem e juba | Warg branco e Demon Boar |
| Pixel art | Demon Boar, Bloodborne e Merlin's Inferno |
| Monstruosidade | Bloodborne |
| Patágio | Mamíferos planadores, morcegos e técnicas de articulação do Book of Dragons |
| Armaduras | Black Bear e concept arts anteriores do Hyde |
| Consistência visual | Merlin's Inferno |

As referências deverão ser reinterpretadas de acordo com suas funções.

Não combine literalmente partes de diferentes animais ou modelos.

# 6. Identidade visual do Hyde

O Hyde é uma espécie de mamífero infernal quadrúpede, nativa do Oblivion.

É um animal robusto, territorial, predatório e surpreendentemente ágil, adaptado à exploração de ambientes hostis e irregulares.

Sua aparência deverá comunicar força física, agressividade, capacidade de impacto e mobilidade.

Entretanto, não deverá ser uma criatura colossal, excessivamente pesada ou desajeitada.

Sua identidade é construída através do contraste entre brutalidade e agilidade.

O Hyde deverá parecer capaz de derrubar uma criatura com uma investida, mudar bruscamente de direção, saltar sobre um obstáculo e continuar correndo sem perder sua fluidez corporal.

Apesar de sua origem infernal, trata-se de uma espécie animal.

Não é um demônio humanoide transformado em quadrúpede, um constructo, um golem ou uma criatura artificial.

Sua aparência deverá permitir que o jogador desenvolva uma relação emocional com ela.

O mesmo animal que inicialmente representa uma ameaça deverá ser capaz de transmitir confiança, curiosidade, lealdade e comportamento brincalhão.

## Diretriz central

**Pesado nas animações, brutal nos impactos e leve nos controles.**

# 7. Anatomia e silhueta

A anatomia deverá combinar influências ursinas e de Wargs, preservando identidade própria.

A influência ceratopsídea anteriormente estabelecida deverá ser consideravelmente reduzida.

Não existe mais necessidade de reproduzir uma cabeça semelhante à de um Triceratops, uma gola óssea ou uma anatomia predominantemente pré-histórica.

A presença dos chifres será suficiente para preservar parte dessa inspiração.

## 7.1. Corpo

Explore uma estrutura corporal compacta e atlética, com musculatura concentrada principalmente nos ombros e na região anterior.

A silhueta deverá apresentar continuidade entre as grandes massas anatômicas.

Evite a construção de um tronco retangular ao qual são anexados quatro membros e uma cabeça.

O Hyde precisa parecer um organismo completo.

Sua robustez deverá ser perceptível através das proporções, da postura e da musculatura, não de armaduras permanentes ou da sobreposição de cubos.

## 7.2. Juba e pelagem

A juba será um dos elementos mais importantes da identidade visual da espécie.

Ela deverá acompanhar naturalmente o pescoço, os ombros, a cernelha e parte da coluna.

Sua função visual será:

- Reforçar a massa corporal anterior.
- Criar uma silhueta irregular.
- Estabelecer uma transição natural entre cabeça e tronco.
- Comunicar a natureza selvagem da criatura.
- Auxiliar na ocultação do patágio recolhido.

Explore planos transparentes e recortes de textura, seguindo as técnicas observadas nas referências.

Não modele individualmente cada mecha de pelo.

A pelagem deverá contribuir para a anatomia, não esconder uma geometria mal construída.

## 7.3. Cabeça

A cabeça deverá possuir características genuinamente predatórias.

Explore uma combinação entre a robustez facial de um urso e a expressividade de um Warg.

A criatura deverá possuir:

- Mandíbula expressiva.
- Estrutura craniana própria.
- Olhos com posicionamento convincente.
- Focinho bestial.
- Capacidade de transmitir diferentes estados emocionais.

Não utilize como base cabeças de porcos, bovinos, cavalos ou Ravagers.

A cabeça deverá ser um dos elementos mais reconhecíveis do Hyde.

Não precisa possuir uma expressão permanentemente agressiva.

## 7.4. Chifres

O Hyde possuirá chifres naturais.

Eles deverão estar organicamente integrados ao crânio e possuir uma relação visual com sua capacidade de realizar investidas.

Evite chifres que pareçam acessórios, alças, coroas ou peças de armadura.

Quantidade, curvatura, orientação e proporções permanecem abertas à exploração artística.

Não transforme os chifres na característica dominante da criatura.

A cabeça deverá continuar interessante mesmo sem depender deles.

## 7.5. Membros e garras

Os membros deverão sugerir musculatura funcional, sustentação e capacidade de movimento.

Utilize as referências do Night Fury e do Gronckle para compreender como integrar os membros ao tronco sem produzir articulações visualmente desconectadas.

As patas dianteiras deverão comunicar força e capacidade de absorção de impacto.

As traseiras deverão transmitir impulsão e aceleração.

As garras serão um importante elemento visual.

Evite pés que pareçam sapatos retangulares ou simples blocos de contato.

## 7.6. Cauda

Explore uma cauda relativamente longa e expressiva, seguindo a direção anatômica da referência do Warg.

Ela deverá contribuir para a silhueta e para as animações de:

- Corrida.
- Frenagem.
- Drift.
- Mudanças de direção.
- Salto.
- Planagem.
- Estados comportamentais.

A cauda deverá parecer parte natural da anatomia mamífera, não uma cauda de dragão anexada ao corpo.

# 8. Patágio oculto

O patágio é uma das principais características funcionais do Hyde.

Entretanto, não deverá dominar sua aparência durante a movimentação terrestre.

A membrana terá uma aparência visual semelhante à de asas de morcegos, apresentando pigmentação orgânica, vincos e regiões de tensão.

Ela deverá permanecer integrada aos quatro membros existentes.

O Hyde não possuirá asas independentes.

## 8.1. Estado recolhido

Durante repouso, caminhada e movimentação convencional, o patágio deverá permanecer dobrado junto ao corpo, parcialmente oculto pela pelagem e pela anatomia lateral.

A criatura deverá apresentar uma silhueta predominantemente terrestre.

Um jogador que encontra um Hyde pela primeira vez não deverá necessariamente perceber que ele é capaz de planar.

Não represente o patágio recolhido como:

- Uma placa retangular lateral.
- Um tecido permanentemente pendurado.
- Uma asa externa dobrada.
- Uma superfície rígida.
- Um acessório anexado ao tronco.

A solução anterior, semelhante a um tapete estendido entre os membros, não deverá ser reutilizada.

## 8.2. Comportamento durante movimentação

| Estado | Representação visual |
|---|---|
| Idle | Praticamente invisível. |
| Walk | Recolhido. |
| Run | Discretamente perceptível em determinadas extensões dos membros. |
| Sprint | Pequenas exposições durante movimentos intensos. |
| Drift | Exposição parcial conforme inclinação e tensão corporal. |
| Jump | Preparação para abertura. |
| Glide Opening | Extensão progressiva. |
| Glide | Completamente aberto e tensionado. |
| Landing | Recolhimento progressivo. |

A abertura do patágio deverá transformar expressivamente a silhueta do Hyde.

A criatura deverá parecer um animal terrestre que subitamente revela uma adaptação anatômica especializada em planagem.

## 8.3. Solução técnica

Investigue soluções compatíveis com o formato de modelagem e animação utilizado pelo projeto.

Considere:

- Planos articulados.
- Bones independentes.
- Segmentos de membrana.
- Transparência.
- Transições de pose.
- Técnicas observadas nas asas do Book of Dragons.

Não é necessário implementar simulação física real de tecido.

A prioridade é produzir uma representação visual convincente, sem clipping grosseiro e sem comprometer a anatomia terrestre.

# 9. Fenótipos naturais

O Hyde possuirá inicialmente três fenótipos cromáticos.

Todos compartilharão a mesma anatomia fundamental.

## Basalt

Coloração predominantemente cinza-escura, próxima do preto.

- Pelagem cinza-carvão.
- Sombras profundas.
- Variações minerais.
- Chifres escuros.
- Patágio escuro e dessaturado.

Preserve contraste suficiente para a leitura da anatomia em ambientes pouco iluminados.

> Registro histórico. Os nomes e as paletas a seguir foram substituídos pelos [fenótipos oficiais Basalt, Quartz e Carmite](../../model/09_phenotypes/README.md).

## Ashen

Coloração predominantemente cinza-clara e esbranquiçada.

- Pelagem semelhante a cinzas.
- Sombras frias.
- Regiões claras.
- Chifres em tons naturais de osso.
- Patágio acinzentado.

Não deverá parecer simplesmente uma versão dessaturada do Basalt.

## Fawn

Coloração predominantemente amarronzada.

- Pelagem castanha.
- Tons terrosos.
- Regiões de pigmentação mais clara.
- Sombras quentes.
- Patágio marrom-escuro.

A aparência deverá preservar a natureza selvagem e infernal da espécie.

## Identidade dos fenótipos

Basalt, Ashen e Fawn representam inicialmente diferenças naturais de pigmentação, não subclasses mecânicas.

Não atribua bônus obrigatórios de velocidade, força ou resistência com base na coloração.

As diferenças individuais de desempenho deverão continuar relacionadas aos sistemas de atributos, genética, linhagem, personalidade, traits e treinamento.

As três texturas deverão ser desenvolvidas com intenção artística.

Não utilize apenas uma alteração global de matiz sobre a mesma textura.

Raridade, distribuição ambiental e regras exatas de herança permanecem em aberto.

# 10. Armaduras e equipamentos

A criatura selvagem deverá possuir uma anatomia inteiramente natural.

As placas ósseas presentes nas concept arts anteriores não deverão fazer parte permanente de seu corpo.

Essa estética será reservada às armaduras confeccionadas pelo jogador.

Utilize como referências:

- Black Bear with Armor.
- Concept arts anteriores do Hyde com proteção óssea.
- Linguagem visual dos materiais infernais do Merlin's Inferno.

As armaduras poderão proteger:

- Testa.
- Nuca.
- Ombros.
- Peito.
- Partes da coluna.

Os equipamentos deverão acompanhar a anatomia sem transformar o Hyde em uma criatura excessivamente pesada.

Preserve espaço para:

- Montagem do jogador.
- Articulações.
- Movimentação cervical.
- Abertura do patágio.
- Expressividade.
- Movimentação da cauda.

A geometria dos equipamentos deverá ser independente da geometria-base.

A progressão futura poderá considerar:

- Sela básica.
- Iron.
- Demonblood.
- Ebony.
- Materiais infernais do C3.

Não implemente toda essa progressão nesta etapa.

A prioridade é estabelecer a identidade visual da criatura natural.

# 11. Filosofia geométrica

Economia geométrica continua sendo uma exigência, mas não deverá ser confundida com simplificação artística excessiva.

O objetivo não é produzir o menor número possível de cubos.

O objetivo é utilizar cada elemento de maneira consciente.

Um modelo com mais cubos poderá ser superior a outro com menos, desde que essa complexidade produza benefícios concretos.

Utilize geometria para:

- Construção da silhueta.
- Articulações.
- Expressividade facial.
- Grandes massas anatômicas.
- Estruturas características.
- Funcionalidade.
- Animação.

Utilize textura e planos transparentes para:

- Pelagem.
- Pequenos detalhes musculares.
- Pigmentação.
- Cicatrizes.
- Vincos.
- Transições superficiais.
- Detalhes orgânicos.

Não represente músculos, ossos ou pelos através de cubos adicionais quando uma textura bem construída puder resolver o mesmo problema de maneira superior.

As técnicas observadas nos modelos do Night Fury, Gronckle, Demon Boar e Bloodborne deverão orientar essa decisão.

Não imponha uma contagem arbitrária de cubos ou bones.

A qualidade artística deverá determinar a complexidade necessária.

# 12. Filosofia de texturização

A textura deverá possuir qualidade de pixel art intencional.

Não utilize ruído procedural indiscriminado.

Observe como as referências distribuem informações visuais através de:

- Clusters de pixels.
- Direção da pelagem.
- Contraste.
- Sombras.
- Recortes transparentes.
- Diferenciação de materiais.
- Hierarquia de detalhes.

A textura deverá complementar a geometria.

Não tente esconder uma silhueta ruim através de detalhes superficiais.

A resolução deverá respeitar os padrões encontrados nos assets de referência e no próprio Merlin's Inferno.

Evite:

- Ruído aleatório.
- Excesso de emissivos.
- Veios de lava gratuitos.
- Texturas fotorrealistas incompatíveis com o Minecraft.
- Contrastes distribuídos indiscriminadamente.
- Paletas excessivamente sujas.

O Hyde deverá transmitir sua natureza infernal através de sua aparência geral, não pela obrigação de apresentar olhos brilhantes ou fogo permanente.

# 13. Nova organização das etapas

## Etapa 3A — Revisão conceitual

Suspenda temporariamente a construção de novas geometrias.

Analise as novas referências e desenvolva uma direção visual original para o Hyde.

Não produza novamente três criaturas genéricas apenas para cumprir uma quantidade de propostas.

Priorize qualidade sobre quantidade.

A exploração deverá estabelecer:

- Silhueta.
- Proporções.
- Organização anatômica.
- Identidade facial.
- Juba.
- Chifres.
- Cauda.
- Integração do patágio.
- Diferença entre criatura natural e equipada.

Apresente referências visuais ou estudos conceituais que permitam avaliar essa direção antes de iniciar a modelagem.

Caso a ferramenta ou o ambiente não permita produzir concept art visual satisfatória, informe essa limitação em vez de apresentar outra geometria procedural como substituto.

## Etapa 3B — Tradução para o Minecraft

Após aprovação da direção conceitual, construa o modelo utilizando principalmente as metodologias observadas no Night Fury e no Gronckle.

A anatomia deverá continuar fundamentada nas referências do Warg e do Black Bear.

Utilize o Demon Boar, Bloodborne e os assets internos para orientar a linguagem artística.

Produza um modelo original e editável no Blockbench.

Apresente:

- Vista lateral.
- Vista frontal.
- Vista traseira.
- Vista superior.
- Vista em três quartos.
- Estudo da cabeça.
- Patágio recolhido.
- Patágio completamente aberto.
- Comparação de escala com o jogador.
- Jogador montado.

Utilize materiais neutros ou texturas preliminares simples quando necessárias para demonstrar elementos como pelagem e transparência.

Não produza a textura definitiva antes da aprovação da geometria.

## Etapa 3C — Texturização

Após aprovação da geometria, desenvolva inicialmente a textura Basalt.

Ela estabelecerá a linguagem de texturização da espécie.

Somente após sua aprovação, desenvolva Ashen e Fawn.

Apresente as três colorações sob as mesmas condições de iluminação e enquadramento.

## Etapa 3D — Rigging e animação

Refine a hierarquia de bones e a articulação da criatura.

Priorize a continuidade das seguintes ações:

**Sprint → Jump → Glide → Landing → Drift → Sprint.**

As animações fundamentais deverão contemplar:

- Idle.
- Walk.
- Run.
- Sprint.
- Accelerate.
- Brake.
- Drift Left.
- Drift Right.
- Drift Recovery.
- Jump.
- Glide Opening.
- Glide.
- Glide Closing.
- Landing.
- Charge.
- Attack.
- Submission.
- Exhausted.
- Rest.

As demais animações comportamentais poderão ser implementadas progressivamente.

A criatura deverá comunicar massa, intenção, personalidade e movimento através de suas animações.

## Etapa 3E — Equipamentos

Somente após a aprovação da criatura natural, inicie o desenvolvimento das armaduras.

Preserve a possibilidade de adicionar equipamentos sem modificar permanentemente a geometria-base.

# 14. Contrato com a sessão de engenharia

A sessão artística deverá manter comunicação com a sessão de engenharia.

Documente os requisitos relativos a:

| Componente | Informação necessária |
|---|---|
| Escala | Altura, comprimento e largura visual. |
| Hitbox | Compatibilidade com a função de exploração terrestre. |
| Montaria | Posição e ergonomia do jogador. |
| Rig | Bones, pivôs e hierarquia. |
| Patágio | Estados, articulações e limites de abertura. |
| Drift | Inclinação corporal e parâmetros de animação. |
| Salto | Compressão e extensão dos membros. |
| Planagem | Postura e orientação da membrana. |
| Aterrissagem | Absorção de impacto e transição para corrida. |
| Equipamentos | Pontos de ancoragem e áreas protegidas. |
| Crescimento | Escalabilidade da anatomia. |

Não permita que a geometria determine arbitrariamente o comportamento físico.

Também não comprometa a qualidade artística apenas para preservar uma decisão técnica temporária.

Caso existam conflitos, apresente alternativas e discuta suas consequências.

# 15. Restrições obrigatórias

- Não reutilizar a geometria rejeitada.
- Não produzir outro Ravager modificado.
- Não produzir um javali ou bovino demoníaco.
- Não produzir um urso vanilla com chifres.
- Não reproduzir diretamente um Warg.
- Não transformar um Night Fury sem asas no Hyde.
- Não utilizar partes extraídas dos modelos de referência.
- Não construir a anatomia através de volumes desconectados.
- Não utilizar contagem de cubos como critério principal de qualidade.
- Não incorporar placas de armadura à criatura selvagem.
- Não manter o patágio permanentemente exposto.
- Não utilizar ruído procedural como substituto de pixel art.
- Não alterar a engenharia sem necessidade demonstrada.
- Não avançar para a texturização definitiva sem aprovação da geometria.
- Não integrar a nova geometria à entidade antes da aprovação artística.
- Não apresentar compilação bem-sucedida como evidência de qualidade visual.
- Não produzir justificativas elaboradas para defender resultados artisticamente insatisfatórios.

# 16. Critérios de avaliação

Antes de apresentar qualquer nova proposta, realize uma avaliação crítica considerando:

1. A criatura possui identidade visual reconhecível?
2. Sua silhueta permanece interessante sem armadura?
3. A anatomia transmite força e agilidade?
4. A cabeça possui personalidade própria?
5. Existe continuidade entre as massas corporais?
6. Os membros parecem organicamente integrados?
7. A juba contribui para a identidade da espécie?
8. A pelagem utiliza geometria e textura de maneira consciente?
9. O patágio parece parte natural do organismo?
10. A membrana permanece efetivamente oculta em repouso?
11. A abertura transforma convincentemente sua silhueta?
12. A geometria apresenta qualidade comparável às referências do Book of Dragons?
13. A criatura possui acabamento compatível com os modelos do Bloodborne?
14. O Hyde pode coexistir visualmente com as criaturas do Merlin's Inferno?
15. O modelo parece ter sido concebido por um artista, e não gerado mecanicamente a partir de uma lista de requisitos?

Caso a resposta a essas questões seja predominantemente negativa, a proposta deverá ser revisada antes de ser apresentada.

# 17. Direção artística consolidada

O Hyde deverá representar a combinação conceitual entre:

- A silhueta predatória e a juba do Warg branco.
- A força física e a expressividade do Black Bear.
- A continuidade anatômica e articulação do Night Fury.
- A organicidade geométrica e construção de massas do Gronckle.
- A economia geométrica e pixel art do Demon Boar.
- A identidade monstruosa do Bloodborne.
- A linguagem visual do Merlin's Inferno.

Essa combinação deverá resultar em uma espécie original.

O Hyde não deverá parecer uma coleção de características retiradas dessas referências.

Sua identidade deverá surgir da maneira como essas influências foram reinterpretadas.

# 18. Resultado esperado

O Hyde deverá possuir qualidade suficiente para se tornar uma das criaturas emblemáticas do Merlin's Inferno.

Deverá transmitir a força de um grande mamífero, a agressividade de um predador infernal e a agilidade de uma criatura especializada em terrenos hostis.

Sua aparência natural deverá ser suficientemente interessante para não depender de armaduras.

Os fenótipos Basalt, Ashen e Fawn deverão oferecer diversidade visual sem descaracterizar a espécie.

O patágio deverá permanecer discretamente oculto até que a movimentação revele sua presença.

A anatomia deverá favorecer a expressão de personalidade, comportamentos naturais e vínculos com o jogador.

**A complexidade do Hyde deve estar em sua identidade, anatomia, comportamento e movimentação, não no número de cubos que compõem seu modelo.**

Inicie pela revisão conceitual e análise das novas referências.

Preserve integralmente a engenharia existente.

Não retorne à modelagem definitiva até que exista uma direção visual convincente e devidamente fundamentada.