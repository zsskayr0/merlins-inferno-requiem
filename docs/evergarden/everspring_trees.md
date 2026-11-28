# Everspring: árvores importadas

## Seleção

Implementação do handoff recebido em 26/11/2026, com a alteração solicitada
na conversa: **12 Cherry**, evitando os extremos de tamanho, em vez de seis,
e depois **15 Oak** para ampliar a variedade. Após a revisão visual, quatro
modelos foram excluídos; a seleção atual tem **12 Oak e 11 Cherry**.

- Oak: 12 modelos, nove de Luna (`OakTree_1` a `_9`) e três
  árvores individuais da exposição em litematic do AndywaysMC. Altura efetiva:
  8–26 blocos. A menor do AndywaysMC tem copa estreita.
- Cherry: `CherryTree2` a `CherryTree10`, exceto `CherryTree8`, mais `Big_CherryTree1` a `3`.
  Não são usados `CherryTree1`, os dois `Small` nem os dois `Dark_Small`.
  Depois de retirar somente as margens de ar, altura efetiva: 9–21 blocos.
  Cada modelo Big tem um terço do peso individual de cada modelo normal.
- Quatro rotações e espelhamento em tempo de geração: até oito orientações
  por modelo, sem redimensionar ou gerar novas formas.
- O atlas legado `squarishtreepack.schematic` foi inspecionado (1041 × 81 × 781).
  Não foi necessário usá-lo: os dois pacotes Oak já fornecem as variantes necessárias.

O manifesto `everspring_import_manifest.json` registra arquivos de origem,
SHA-256 dos pacotes, recortes de cada árvore, dimensões, quantidade de blocos
e substituições de material. Os arquivos enviados permanecem intactos.

## Exclusões após revisão em jogo

As quatro referências visuais do usuário foram comparadas aos blocos do mundo
local `New World (47)` (somente leitura) e às geometrias das estruturas:

- Primeira Oak estreita com tronco interrompido: `andyways_04`.
- Segunda Oak mostrada entre exemplares altos: `andyways_02`.
- Terceira Oak alta com copa separada do tronco: `andyways_05`.
- Cherry de tronco sinuoso na quarta imagem: `luna_cherrytree8`.

Esses modelos foram removidos dos arquivos NBT, dos conjuntos de seleção e
anotados como exclusões no importador para não voltarem numa nova importação.
A proporção de famílias e a densidade permanecem iguais. Árvores já geradas
no mundo não foram modificadas.

## Materiais e folhas

Por solicitação posterior do usuário, os modelos finais contêm **somente**
`oak_log`/`oak_leaves` ou `cherry_log`/`cherry_leaves`. Somente posições
originalmente ocupadas por troncos/madeira e folhas são mantidas. Blocos
`wood` são normalizados para logs da família, preservando seu eixo.
Lajes, cercas, escadas, muros, alçapões, portões e tábuas são **removidos**,
sem substituição por troncos. Musgo, barris, vinhas, pétalas, grama e outros
enfeites também são removidos, conforme a correção posterior do usuário.
A validação rejeita qualquer outro bloco nas 23 estruturas finais.

**Decisão sobre folhas ainda pendente na conversa:** as folhas alcançadas por
troncos/madeira vanilla dentro de seis passos recebem distância recalculada e
`persistent=false`, permitindo decaimento vanilla. As demais permanecem
persistentes para evitar destruir a copa autoral automaticamente. Isso afeta 2.098 das 12.873 folhas.
principalmente nos modelos com galhos decorativos removidos. Essas folhas distantes
precisam ser quebradas manualmente; portanto, o requisito de decaimento de
100% da copa ainda não está atendido. Não foi implementado rastreamento de
origem, nem alterado o comportamento global das folhas ou mudas.

## Distribuição e terreno

`worldgen/configured_feature/evergarden/everspring_trees.json` define os
conjuntos de modelos, pesos (pela repetição dos IDs), proporção Cherry de 25%,
escala dos agrupamentos de 64 blocos e desnível máximo de dois blocos.
A seleção de família usa manchas dependentes da seed; as posições das árvores
continuam aleatórias. A proporção de 75/25 é a referência de seleção;
rejeições por terreno e espaço podem alterar a proporção efetivamente gerada.

`worldgen/placed_feature/evergarden/everspring_trees.json` controla a densidade
separadamente, com contagem por ruído e filtro de raridade para preservar
campos abertos. Cherry procura uma margem seca próxima quando disponível,
mas também pode nascer longe de água.

Antes de escrever qualquer bloco, a feature verifica:

- Bioma Everspring no ponto inicial e em todos os voxels da árvore.
- Limites de escrita do worldgen e altura do mundo.
- Desnível em todas as colunas da área da copa.
- Solo apropriado sob cada contato com o chão.
- Ausência de água, blocos sólidos, outras copas/troncos ou block entities
  nos voxels que a árvore ocupará.

As antigas features Oak, Birch e Ashwood deixam a lista de vegetação do
Everspring. As estruturas monumentais Oak/Birch também deixam de escolher
esse bioma, mantendo seus outros biomas elegíveis. O gerador Python de dados
foi atualizado para preservar essa seleção ao regenerar os biomas.
Áreas já geradas de um mundo não são reescritas.

## Validação

- `gradlew.bat compileJava --offline`: passou.
- `python tools/check_feature_order.py`: passou.
- Importação: comparação de todos os voxels salvos contra os originais,
  após normalização de coordenadas, remoção dos galhos decorativos e dos enfeites documentados.
- Verificação dos 23 NBT: IDs referenciados, quantidade de variantes,
  limites, posições únicas, quantidade de blocos e estados de folhas: passou.
- Prévia isométrica técnica em `output/everspring/`: geometria importada,
  sem texturas de jogo e com blocos de detalhe desenhados como cubos.
  As prévias iniciais estão desatualizadas: mostram os detalhes anteriores
  à limpeza e apenas oito variantes Oak.
- Não houve inicialização de Minecraft, servidor ou GameTest, nem criação
  de jar/release. Distribuição visual, colocação em mundo real e servidor
  dedicado continuam sem validação em jogo.

Para repetir a importação, com `nbtlib` disponível:

```powershell
python scripts/import_everspring_trees.py C:/Users/roque/Downloads
```
