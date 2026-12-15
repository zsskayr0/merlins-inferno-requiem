# Hyde — cabeça com massas simplificadas, estudo 03

> **Superado pela revisão 05.** O usuário pediu corrigir arcadas, resolução do atlas e orelhas, preservar o olho escolhido e criar cavidades diagonais numa frente recuada. A [versão atual](../study_05/README.md) reúne essas alterações.

**Revisão em resposta ao excesso de pequenos volumes. Cabeça somente; corpo suspenso.** Esta versão não é aprovação facial definitiva.

[Prévia com seis vistas](prancha_preliminary.png) · [Prévia neutra](prancha_neutral.png) · [Boca fechada editável](hyde_head_closed.bbmodel) · [Boca aberta editável](hyde_head_open.bbmodel) · [Captura real no Blockbench](blockbench/closed_textured_3q.png)

## Decisões de modelagem

O crânio passa a ter duas metades principais contínuas, com núcleo central de fechamento interno. Foram eliminados os cubos separados para órbitas e bochechas. As órbitas e a expressão ficam pintadas nas faces cranianas; os olhos vermelhos e a máscara emissiva permanecem.

Uma transição facial larga e inclinada liga o crânio ao focinho. Cada lado do focinho é um volume convergente, incorporando ponte e terminação; o nariz é textura, sem peça própria. A cabeça mantém as mudanças de seção e a inclinação anatômica, com menos degraus e interseções aparentes.

A mandíbula usa um corpo contínuo por lado e uma união anterior robusta, além do piso oral e uma língua interna discreta. Foram retirados os blocos separados para cada subdivisão posterior/anterior e a franja mandibular sobreposta. A abertura de estudo permanece em 31°, com o pivô posterior preservado.

As orelhas mantêm implantação larga e contorno lanceolado recuado: um volume incorpora raiz e dobra de cada orelha, enquanto duas lâminas recortadas completam seu afunilamento e espessura aparente. Uma franja agrupada por bochecha substitui os vários planos de pelo sobrepostos. A textura preliminar tem contraste superficial menor para favorecer a leitura das massas.

Os dentes irregulares continuam texturizados em **seis blocos de espessura zero**, com UV própria. Cada faixa lateral acompanha exatamente a rotação da superfície que a sustenta, com afastamento local de 0,035 unidade; não há um cubo por dente.

O conjunto tem **14 volumes sólidos, 12 planos e quatro bones**, comparados a 27 sólidos e 20 planos do estudo anterior. Essas contagens são consequência das funções preservadas, não limites estabelecidos antes da modelagem. Cada elemento tem uma justificativa em [authored-head.json](authored-head.json).

## Entrega e verificação

Frontal, lateral e três quartos com boca aberta/fechada, em iluminação e escala iguais; versões preliminar e neutra preservando o alpha. Os dois `.bbmodel` têm atlas incorporado; os `.geo.json` são nativos por cubos e UV de face, sem meshes.

O arquivo de boca fechada foi aberto na interface do Blockbench e a [captura deste estudo](blockbench/closed_textured_3q.png) foi registrada diretamente. As capturas sem textura do estudo 02 pertencem àquela geometria anterior; não são apresentadas como prova desta revisão. A inspeção sem cores da versão atual está na prancha neutra rasterizada da geometria real.

Atlas e máscara emissiva são preliminares. A máscara não foi integrada ao runtime. [Validação técnica](validation.json): hierarquia, UV, export nativo, planos dentários, invariância do crânio entre poses e hashes dos arquivos de engenharia registrados. Nenhum teste técnico certifica a qualidade artística.

Não foi alterado o corpo, o modelo ativo da entidade, a engenharia ou as dependências. A direção facial continua aguardando avaliação do usuário.
