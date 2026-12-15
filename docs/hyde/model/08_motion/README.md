# Hyde · Motion 02

O projeto [hyde_motion.bbmodel](hyde_motion.bbmodel) contém 25 animações com a textura embutida. Os elementos, pivôs, hierarquia, atlas e máscara emissiva são os mesmos do Basalt 01. O recurso [hyde.animation.json](hyde.animation.json) é comum a Basalt, Quartz e Carmite. A integração atual exibe Basalt. Esta entrega não cria skins ou um seletor de fenótipos.

## Como avaliar

- [Percurso no Minecraft](MP4/Minecraft%20-%20percurso.mp4) · 26,7 s. De 0 a 7 s, escala e caminhada livre. Aos 7 s, montaria, degraus de meia altura e cascalho. Aos 13 s, corrida e primeiro salto. Aos 16 s, drift nos dois sentidos. Aos 19 s, salto em velocidade e planagem em curva. Aos 22 s, frenagem. Aos 23,5 s, salto parado e pouso forte.
- [Detalhes no Minecraft a meia velocidade](MP4/Minecraft%20-%20detalhe%200.5x.mp4) · impulsão, trocas de apoio e recolhimento antes do pouso.
- [Antes e depois](MP4/Antes%20e%20depois.mp4) · dez movimentos com o mesmo modelo e luz. Cada lado conserva o seu tempo de ciclo. Nas ações curtas, a indicação 0,5× permite comparar a entrada e a recuperação.
- [Reel por capítulos](MP4/Hyde%20-%20Todas%20as%20animacoes.mp4) · [25 clipes individuais](MP4/Clipes) · [Sequência aérea de estudo](MP4/Hyde%20-%20Salto,%20planagem%20e%20pouso.mp4). Estas prévias são renderizações 3D dos arquivos em duas vistas a 60 fps, com os movimentos curtos desacelerados quando indicado. A sequência aérea usa fusões de poses para estudo. No jogo, o controlador reage aos eventos da entidade.
- [Capturas do Blockbench](blockbench) e [fotogramas do cliente](minecraft). As capturas drift_left_final e drift_right_final mostram a versão publicada. A captura drift.jpg registra a revisão anterior à correção de direção.

## Auditoria e decisões

**Repouso.** O ciclo antigo de quatro segundos repetia um olhar com o tronco imóvel. O novo tem duas respirações desiguais em 7,6 s. O tórax sobe entre ombros apoiados, o pescoço compensa, a garupa reage com atraso. Uma orelha interrompe a quietude. Alerta, farejo e aproximação relaxada entram com intervalos. A presença do dono sincronizado ou do cavaleiro permite o gesto de confiança.

**Marcha.** Antes, as duas duplas passo/trote e corrida/disparada compartilhavam essencialmente o desenho de uma passada. O dorso quase não articulava. Agora o passo transfere peso em quatro tempos, o trote cruza diagonais, a corrida tem três batidas com dianteira líder e a disparada alterna recolhimento e extensão em quatro contatos assimétricos. Em perfil, acompanhar a distância entre as mãos e os pés durante a passagem sob o ventre. Na primeira revisão os pés voltavam cedo demais. Prolonguei a impulsão e o alcance antes da suspensão.

Os apoios foram construídos no espaço do corpo em deslocamento. Durante o contato, o alvo da pata recua à velocidade prevista do chão. A resolução de cotovelo, joelho e jarrete é feita durante a autoria e gravada em chaves locais editáveis. As posições de ombro distribuem o alcance sem alongar cubos. As curvas de carga, recolhimento e extensão foram amostradas com redução de chaves redundantes e interpolação linear. As distâncias de ciclo de 23, 41, 55 e 79 unidades do modelo determinam a cadência no cliente.

**Curvas.** O drift anterior congelava os membros. Agora a pata externa recebe uma base mais larga, a interna recolhe com maior folga, o quadril se opõe ao peito e o olhar entra primeiro na curva. A cauda prolonga a mudança de direção. A frenagem usa os dois braços estendidos e uma retomada escalonada. O contato de parede tem recuo próprio. Na versão anterior, impacto e pouso eram iguais.

**Ar.** Preservei a extensão lateral aprovada. O salto parado tem um arco mais vertical, o salto lançado alonga a linha do dorso e projeta as mãos. A queda prepara o contato, com mãos abertas e traseiros independentes. O patágio usa apenas os dois grupos dianteiros e os flancos. A tensão cresce com o quadrado da abertura do braço. O giro em planagem combina inclinação do corpo, compensação da cabeça e leme da cauda, sem batimento. As patas traseiras acompanham o fluxo de ar sem sustentar membrana. No pouso, cedem primeiro os ombros, depois o quadril. A velocidade de descida observada distingue as duas cargas.

## Referências estudadas

Em book_of_dragons/originais/decodificado/dragons, comparei os canais e os tempos dos arquivos frig de Night Fury, Gronckle e Speed Stinger. No Night Fury a compensação de antebraço e pata tem muito mais amostras que a orientação da cabeça. O Gronckle conserva um eixo pesado mesmo com grande mobilidade distal. No Speed Stinger as expressões temporais dão movimento ao tronco. Apliquei essa separação de ritmos, sem transferir curvas, partes ou expressões. Os arquivos reconstruídos não garantem a reprodução de todos os controladores originais.

Em Bloodborne/mobs, examinei os arquivos de animação e a articulação dos respectivos projetos. No Rabid Dog, as duas seções do corpo atingem extremos em momentos diferentes. No Giant Rat, a mandíbula e as orelhas quebram o ritmo da cabeça. O Maneater Boar orienta a massa pelo pescoço. Scourge Beast e Cleric Beast mostram, respectivamente, assimetria facial e movimento distribuído entre apoio e caixa torácica. As curvas Catmull-Rom do Cleric ajudaram a comparar a suavidade dos arcos com o contato mais definido de chaves lineares.

Outras referências orientaram decisões específicas. A [mecânica dos anteriores do urso](https://bpb-us-w1.wpmucdn.com/sites.usc.edu/dist/1/927/files/2023/02/JEB_Shine_GB_IDA_2017.pdf) inspirou a carga no peito. O [trote do lobo](https://wolf.org/wolf-info/wolf-ethogram/wolf-ethogram-t-z/) orientou a coordenação diagonal. O [estudo do galope do guepardo](https://www.nature.com/articles/s41598-021-88879-0) orientou o contraste entre recolhimento e extensão. A [planagem dos esquilos](https://pmc.ncbi.nlm.nih.gov/articles/PMC3565731/) e o [estudo de impulsão e pouso](https://pubmed.ncbi.nlm.nih.gov/17401124/) sugeriram separar sustentação e preparação de contato. Usei o [Nargacuga](https://news.capcomusa.com/lets/browse/from-a-to-z-heres-every-monster-revealed-for-monster-hunter-world-iceborne-so-far) como referência de postura predatória e o [Ravager](https://ark.wiki.gg/wiki/Ravager) como referência de montaria ágil.

## Integração e revisão no cliente

HydeEntity mantém os estados e a física do servidor. HydeMotion acumula observações por entidade no cliente. Um controlador GeckoLib integra o tempo por diferenças entre quadros, evitando reescalar retroativamente a fase quando a velocidade muda. HydeModel soma curva, transferência de carga, resposta a desníveis e tensão do patágio. HydeSeat aplica ao desenho do jogador o deslocamento do saddle_anchor em relação ao pivô do corpo. A posição lógica, a câmera, o alcance e os pacotes permanecem os mesmos.

O cliente de teste usou o renderizador do mod, jogador real em mundo plano isolado, câmera de observação e comandos de movimento programados pelo canal normal de entrada. Sem shaders externos. A montagem foi preparada com a autorização de desenvolvimento existente. As metas de IA foram suspensas na bancada e a caminhada livre foi conduzida pelo controle de movimento. Não é um teste de domesticação ou de condução manual.

1. A primeira gravação revelou movimento livre abaixo do limiar de marcha, um comando curto perdido e um reposicionamento inadequado da bancada. O cliente passou a observar o deslocamento real quando não há passageiro. O teste passou a percorrer o terreno continuamente.
2. A segunda confirmou a abertura em curva mas mostrou fechamento em um tick. Agora uma consulta visual à colisão até 0,58 bloco abaixo da montaria inicia a preparação de contato em quatro ticks. Duas amostras de apoio inclinam suavemente o eixo peito–garupa nos degraus.
3. O [registro da terceira passagem](minecraft.csv) contém 1.069 amostras consecutivas a 40 por segundo. Nos quadros 830 a 838, a escala da membrana cai de 20,44 para cerca de 1,10. A coluna state ainda indica GLIDE enquanto clip passa a fall para preparar as patas. A tomada de escala inicial do MP4 vem da segunda passagem para manter o jogador inteiro no quadro. O restante e a câmera lenta vêm da terceira.

Foram aprovados 23 testes do pacote hyde, incluindo sete de animação. Os 30 arquivos MP4 foram decodificados para verificação. [Inventário de vídeos](videos.json) em nome, quadros e segundos. A autoria repetível está em scripts/hyde/basalt_motion.py na raiz do mod. Executar esse script regrava a cópia de trabalho e o JSON ativo. Preserve edições manuais antes de regenerar.

## Limites conhecidos

- O repositório em uso é NeoForge 1.21.1 com GeckoLib 4.8.4. A geometria e os canais permanecem no formato Bedrock/GeckoLib 4. Não houve execução em Forge 1.20.1. O código Java de eventos de renderização exige adaptação para esse loader.
- A antecipação do salto começa no primeiro instante visual disponível. A física não fornece um estado de preparação anterior à impulsão. Abertura no jogo usa transição contínua para glide e tensão calculada pelo braço. deploy é o estudo editável isolado.
- Não há ajuste independente de cada dedo ao terreno. Nas bordas, em viradas fechadas, na marcha à ré e em mudanças bruscas de velocidade pode haver deslizamento ou interseção breve. As garras penetram uma fração de pixel no plano de apoio. O drift inclui derrapagem intencional.
- O cavaleiro acompanha a translação da sela. A pose padrão continua sentada e pode sobrepor as coxas ao pelo. O ajuste visual pode usar a amostra do quadro anterior conforme a ordem de desenho. Não validei multiplayer, outros renderizadores de jogador ou câmera em primeira pessoa.
- A reação a dano está ligada ao repouso. Investida e exaustão possuem clipes para os estados reservados, sem disparo natural no protótipo. Rosnado, rugido e mordida estão preparados como assets. Ataque de garras, sentar, deitar, dormir, despertar e rendição ficaram para outra etapa. Não foram criadas regras de combate, fadiga ou vínculo.


