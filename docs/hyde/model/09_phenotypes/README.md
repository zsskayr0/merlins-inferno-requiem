# Hyde · Fenótipos clássicos

[Abrir galeria local](Galeria.html) · [Prancha](Prancha.png) · [Vistas](Vistas.png) · [Patágio](Patagio.png) · [Estudos A e B](Estudos.png) · [Movimento sincronizado](Hyde.mp4)

## Direção de cor

| Fenótipo | Pelagem | Pigmentação secundária | Patágio |
| --- | --- | --- | --- |
| [Basalt](texturas/hyde.png) | Cinza-carvão | Marrom escuro terroso | Vinho |
| [Quartz](texturas/quartz.png) | Branco mineral, prata nas sombras | Bordô nas patas, focinho e interior das orelhas | Vinho rosado |
| [Carmite](texturas/carmite.png) | Carmim profundo, linha dorsal escura | Cinza dessaturado e frio | Grafite com fundo violáceo |

**Quartz.** No estudo A, a prata azulada predominava no rosto e a cor dos pés começava abruptamente. Escolhi o branco levemente quente de B sobre subpelo frio. Quebrei o limite nos punhos com pontas de pelo e sombras intermediárias. A pigmentação avermelhada acompanha dobras, nós dos dedos e cartilagem da orelha. A repetição desses tons no nariz e no patágio ajuda a identificá-los como pele natural. Conservei uma faixa de sombra junto ao olho e escureci as pontas das orelhas.

**Carmite.** A primeira opção ferruginosa aproximava demais a testa da luz vermelha do olho. A versão final concentra os vermelhos claros na escápula e nas mechas da bochecha. A órbita, a garganta e a faixa dorsal descem até o vinho quase preto. O cinza mineral sobe entre as mechas dos punhos e volta na face interna das orelhas. A membrana mais fria mantém a leitura da dobra quando se abre sobre o flanco vermelho.

O desenho dos pixels segue as ilhas de UV existentes. A autoria em [Coats.java](autoria/Coats.java) usa a grade de [ilhas do Basalt](autoria/islands.txt), rampas por material e desenhos locais de mechas, dobras e nervuras. A e B são as propostas comparadas nas mesmas condições de luz, câmera e pose. Para reproduzir os PNGs de estudo em uma pasta de trabalho com esses dois arquivos e JDK 21, execute `java Coats.java`. O gerador só escreve os quatro PNGs de estudo e produção na pasta atual.

## Avaliação visual

- Compare [campo aberto](minecraft/day.png), [noite](minecraft/night.png), [câmara sem luz](minecraft/cave.png), [floresta](minecraft/forest.png) e [ambiente infernal](minecraft/infernal.png). Nas imagens de grupo a ordem é Basalt, Quartz e Carmite.
- Veja cada montaria com o patágio aberto em [Basalt](minecraft/basalt_glide.png), [Quartz](minecraft/quartz_glide.png) e [Carmite](minecraft/carmite_glide.png). Há também repouso, cavaleiro e disparada na [pasta do cliente](minecraft).
- As 17 capturas são do cliente NeoForge 1.21.1, GeckoLib 4.8.4, em bancada isolada sem shaders externos. Usei cenários de teste construídos no mundo plano, com árvores e cobertura de folhas, câmara de ardósia e câmara de blocos infernais iluminada por fungiluz. Não houve validação em geração natural do Nether ou do Oblivion. A câmera e os comandos foram programados. O [registro](minecraft/registro.json) identifica as tomadas.
- O vídeo é uma renderização 3D comparativa, em 1080p60. Nas pranchas e no vídeo, as poses são sincronizadas. Em jogo, cada indivíduo conserva sua própria fase de animação.
- A luz direta ainda separa os grupos de pelo do Quartz. Em luz quente ele assume um reflexo mais bege. O Carmite perde algum contraste contra a vegetação carmesim, mas conserva órbitas escuras e patas cinzas. Na escuridão profunda a identificação pela pelagem fica limitada. Só os olhos permanecem emissivos.

## Contrato de integração

O modelo do cliente seleciona a textura por indivíduo. A camada AutoGlowingGeoLayer resolve a máscara correspondente pelo sufixo `_glowmask.png`. Os 23 pixels emissores são idênticos. As três texturas de 256 × 128 mantêm exatamente o mesmo canal alfa. O arquivo original do Basalt continua com o nome `hyde.png`. Geometria e animações foram conferidas por hash com Motion 02.

O servidor mantém o identificador de pelagem em `HydePhenotype` e o sincroniza com o cliente. Não havia seletor de pelagem implementado. Saves sem a chave usam Basalt. A leitura aceita também `HydeVariant` como alternativa de compatibilidade, com Ashen convertido para quartz e Fawn para carmite. A gravação usa os nomes atuais. Identificadores desconhecidos são preservados no dado salvo e exibidos como Basalt.

Para teste por operador, use `/hyde devspawn basalt`, `/hyde devspawn quartz` ou `/hyde devspawn carmite`. Sem argumento, o comando mantém o Basalt. O comando `/hyde status` mostra a variante montada. Nenhum atributo, probabilidade, regra de reprodução ou comportamento varia por cor. A futura genética poderá atribuir a pelagem expressa no servidor por `setPhenotype`. Herança e linhagem ainda não estão implementadas.

Os 28 testes do pacote Hyde passaram. Na bancada foram verificados leitura e gravação NBT, conversão dos dois nomes antigos, seleção da textura no cliente e montagem de cada fenótipo. O teste de persistência foi uma releitura dos dados em memória, sem reinicialização de servidor dedicado.

## Referências

Examinei as camadas de membros e dorso do Night Fury e as máscaras de órbita e cauda do Gronckle em book_of_dragons. Nos atlas de Bloodborne, comparei as mudanças de material no Rabid Dog, Giant Rat e Maneater Boar e os recortes de pelo do Scourge Beast e Cleric Beast. A separação entre desenho de mecha e cor regional orientou o trabalho. Nenhuma parte das referências foi incorporada.

Para estudar diversidade natural de pigmentação consultei as [pelagens dos lobos de Yellowstone](https://home.nps.gov/yell/learn/nature/wolf.htm), as [variações do urso-negro](https://www.nps.gov/articles/000/american-black-bear.htm), as [fases de cor das raposas](https://www.adfg.alaska.gov/static-f/education/educators/pdfs/furs_of_alaska_mammals_teachers_guide.pdf#page=47) e o [melanismo no leopardo-do-amur](https://beardsleyzoo.org/about-us/press/can-you-spot-the-black-leopard-melanistic-amur-leopard-cub-is-extremely-rare/).
