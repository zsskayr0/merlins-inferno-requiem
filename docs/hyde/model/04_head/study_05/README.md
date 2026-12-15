# Hyde — face recuada e cavidades orbitais, revisão 05

**Cabeça aprovada como base para desenvolver o corpo.** Preservada no [estudo corporal](../../06_full_body/README.md); novos refinamentos faciais adiados até a avaliação da criatura completa. Os arquivos desta pasta continuam exclusivamente cranianos, sem integração à entidade.

[Projeto fechado](hyde_head_v05_closed.bbmodel) · [Projeto aberto](hyde_head_v05_open.bbmodel) · [Prancha preliminar](prancha_preliminary.png) · [Prancha neutra](prancha_neutral.png) · [Detalhe da cavidade](cavidade_neutral.png)

## Construção da face

A frente anterior formada pelos volumes cranianos inteiros foi reorganizada. As massas temporais terminam atrás das órbitas; o núcleo central foi recuado. Duas superfícies frontais em V encontram-se na linha central, com o centro **1,33 unidade de modelo atrás das bordas laterais**. São polígonos quadrangulares representados por cubos nativos de espessura zero, não meshes nem um adaptador de renderização.

Os olhos ocupam cavidades diagonais adiantadas. Uma continuação larga do crânio forma o teto de cada cavidade, com o plano do olho aproximadamente **0,60 unidade atrás da borda externa**, em vez de ficar pintado numa caixa intacta. As superfícies de retorno das bochechas fecham as frestas inferiores/posteriores, preservando o espaço recuado.

A referência construtiva foi novamente examinada nos arquivos locais de Night Fury: `nightfury.bbmodel`, `nightfury.fmdl.json` e `nightfury.frig.json`. Os bones `R_eye/L_eye` têm rotações de repouso Y de aproximadamente ±41,36°; as pálpebras superiores e inferiores pertencem à cadeia orbital. O estudo adota uma orientação de ±42° e organiza as massas ao redor da abertura. Não copia as proporções ou o rosto do dragão.

A autoridade anatômica continua sendo a **concept art v11**, registrada com caminho e hash em [authored-head.json](authored-head.json). O desenho vermelho, estreito e horizontal escolhido pelo usuário foi preservado nos mesmos texels; a mudança desta revisão é o posicionamento numa superfície recuada e diagonal.

## Correções mantidas da revisão anterior

- Atlas **64 × 64**, desenhado diretamente nessa resolução, com agrupamentos de pixels maiores e sem textura final.
- Oito planos dentários independentes, com espessura zero e UV própria. As metades frontais usam o mesmo referencial das faixas laterais, coincidindo nas junções externas, tanto em repouso quanto na abertura.
- Orelhas com raiz volumétrica e duas metades lanceoladas unidas pela dobra central. Não há lâminas cruzadas com pontas independentes.
- Correção da orientação dos UVs entre a prévia e o Blockbench, conferida no código do aplicativo instalado. A inversão anterior podia mascarar o defeito das orelhas nas prévias offline.

São **15 volumes sólidos, 20 planos e quatro bones**. Os planos incluem dentes, recortes de pelo, folhas das orelhas, superfícies frontais e fundos das cavidades. A quantidade resulta dessas funções; não foi uma meta de contagem.

## Entrega e validação

Frontal, lateral e três quartos com boca aberta/fechada, em material preliminar e neutro. Os arquivos oficiais desta revisão têm o prefixo `hyde_head_v05_`; o atlas está incorporado aos `.bbmodel`. Há exports `.geo.json` nativos por cubos, sem `poly_mesh`.

O projeto fechado foi aberto no Blockbench, onde foi registrada [uma captura direta](blockbench/closed_textured_3q.png). A automação de tela foi posteriormente encerrada a pedido do usuário; a continuação e as demais verificações ocorreram exclusivamente nos arquivos e em renderização offline. Não foram feitas novas operações de desktop após esse encerramento.

[Validação de formato e preservação da engenharia](validation.json) e [validação das cavidades e junções](cavity-validation.json):

- Centro frontal recuado, sem ser preenchido pelo núcleo craniano.
- Olhos diagonais, atrás da borda das cavidades, sem estarem enterrados dentro dos volumes sólidos.
- Junções externas das arcadas e dobras das orelhas coincidentes nas duas poses, com erro numérico inferior a `1e-7` unidade.
- UVs de export e de prévia seguindo o contrato de vértices do Blockbench 5.2.4.
- Região de textura dos olhos idêntica à versão indicada pelo usuário.
- Arquivos registrados de engenharia, build e modelo ativo preservados por hash.

Scripts: `scripts/hyde/author_head_study.py`, `scripts/hyde/validate_head_study.py` e `scripts/hyde/validate_head_cavities.py`. Testes de arquivo não aprovam qualidade artística. Textura definitiva, corpo, animações finais e integração continuam pendentes da avaliação facial.
