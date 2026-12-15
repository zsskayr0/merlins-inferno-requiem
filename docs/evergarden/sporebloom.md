# Sporebloom

O ramo úmido do Evergarden que selecionava Elderwood agora seleciona Sporebloom. O registro antigo continua disponível para paletas de chunks salvos. O servidor releu uma célula gravada com esse ID após reiniciar. A troca de vegetação ocorre em chunks novos.

## Estruturas e cultivo

O catálogo por arquivo está em `sporebloom_catalog.json`. Os 160 BO2 de Lentebriesje representam dez silhuetas repetidas em 16 cores. Nove cores alimentam o bioma. As dez formas em escala original usam jigsaw com colocação por chunk. As duas reduções de cada forma dão vinte modelos de jardim por espécie. Redcap Bloom também recebe dezenove amanitas de EREMILION. O conjunto instalado tem 49 templates, compartilhados por cor e espécie.

A terracota fornece o chapéu, a argila representa as manchas, a madeira vira haste e o antigo bloco de cogumelo expõe o interior sob o chapéu. Os detalhes de esponja viram poros. O modelo 03 recebe uma extensão da pele e das lamelas nas bordas retas. No modelo 07, o importador ajusta o chapéu a um disco de raio 18. A folha de silhuetas mostra os dez perfis na mesma escala. O modelo 07 passou de 4.154 para 4.360 blocos.

Os 176 arquivos MCEdit complementares foram catalogados. O mapa de PixelNinja112 contém 12 regiões. Os três Sponge v2 avulsos contêm um exemplar de grande porte e duas áreas de demonstração. As fontes e os materiais de cada schematic constam no catálogo. Os arquivos originais ficam fora do mod.

## Colheita

Cada espécie possui muda e fruto próprios. O crescimento usa o sistema de saplings, com luz, solo e espaço para o template. A geração natural favorece grupos de uma família e intercala clareiras. O fruto lateral passa pelos três estágios do cacau. Interagir com ele maduro dá um fruto, reinicia o estágio e tem 20% de chance de entregar uma muda. O pardo-manso concede regeneração. O falso-pardo tem borda escura, pequenas marcas no chapéu e causa envenenamento.

## Medição

Na seed 468112, a amostra inicial de duas áreas de 7 × 7 chunks continha cinco inícios de monumentos e 481 frutos das dez espécies. O perfil JFR comparou a segunda área com um mundo descartável de mesma seed e vegetação de Elderwood restaurada. Em 169 eventos da etapa de decoração, o tempo médio foi de 3,99 ms no Sporebloom inicial e 7,22 ms no controle. Os máximos foram 30,32 e 50,68 ms. Na etapa de início das estruturas, as médias foram 0,64 e 0,40 ms. A taxa de alocação global da JVM foi de 102 e 131 MB/s, respectivamente. Uma execução por configuração, antes do arredondamento final. A medição não isola o custo dos random ticks nem mede clientes simultâneos.

## Autoria

A página de Lentebriesje apresenta os modelos para uso em mapas e não especifica a redistribuição de templates em JAR. A condição de redistribuição continua pendente de confirmação. EREMILION pede crédito e link para projetos públicos. Ambos foram incluídos nos créditos do mod. [Mushroom Repository](https://www.planetminecraft.com/project/mushroom-repository/) · [Realistic Mushrooms](https://www.planetminecraft.com/project/download--130-realistic-mushrooms--/)


## Conferência dos contornos

Na revisão anterior, no servidor dedicado, o modelo amarelo 07 ocupou 44 × 38 blocos na horizontal. A comparação do save com o template encontrou os 4.420 blocos esperados nas respectivas coordenadas, incluindo as duas bordas novas. A imagem sporebloom-yellow.png mostra os dois mundos descartáveis nas mesmas coordenadas e escala.

A revisão circular mede 37 × 37 blocos. A leitura do NBT confirmou todas as 1.009 colunas do disco. A comparação em planta está em sporebloom-yellow-circle.png.
