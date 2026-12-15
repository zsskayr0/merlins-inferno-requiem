# Releitura craniana das quatro referências

Foram novamente abertos os quatro `.bbmodel`, os dados de cantos/rig do Book of Dragons e as geometrias canônicas de Bloodborne. [Fontes, hashes e medições](references/reopened-sources.json) e [script de inspeção](../../../../scripts/hyde/study_head_references.py) permitem conferir o que foi efetivamente lido. As capturas de referência mostram exclusivamente as cabeças; não são partes do Hyde.

## Night Fury

Arquivos: `book_of_dragons/mobs/dragons/nightfury.bbmodel`, `originais/decodificado/dragons/nightfury.fmdl.json` e `nightfury.frig.json`. [Cabeça original](references/nightfury-head.png).

`head0` possui 38 peças diretamente associadas; `lower_jaw`, 22. O pivô mandibular é aproximadamente `(-0,073; 21,765; -13,508)`, atrás da extensão anterior da boca. Nas peças 60/62, as coordenadas dos oito cantos descrevem planos inclinados e espelhados; não são caixas alinhadas aos eixos com uma decoração na testa. Os projetos extraídos usam meshes para preservar esses cantos, e não fornecem rotações autorais prontas de cada cubo.

Aplicação ao Hyde: duas seções temporais convergentes, órbitas que giram para a frente e ramos mandibulares ascendentes no pivô posterior. A mandíbula abre ao redor dessa ligação, mantendo a massa da bochecha como cobertura da articulação. Não foi copiado o focinho achatado do dragão.

## Gronckle

Arquivos equivalentes `gronckle.bbmodel`, `gronckle.fmdl.json` e `gronckle.frig.json`. [Cabeça original](references/gronckle-head.png).

São 30 peças diretamente em `head0` e 45 em `lower_jaw`. A mandíbula tem rotação de repouso X de aproximadamente 10°. As peças 19/20 mostram corpos laterais oblíquos, em lados opostos, compondo largura e curvatura em torno da boca. A robustez não vem apenas de aumentar a altura de uma segunda caixa frontal.

Aplicação ao Hyde: mandíbula posterior mais espessa, estreitamento anterior por segmentos e queixo unido aos dois corpos laterais. A base do focinho é mais larga que sua terminação. Foram preservadas proporções de mamífero predador, sem importar o focinho arredondado ou as protuberâncias do Gronckle.

## Rabid Dog

Arquivos `Bloodborne/mobs/rabid_dog/rabid_dog.bbmodel`, `rabid_dog.png` e `BloodborneInMinecraft-Alpha3.0.jar!/assets/bloodborne/geo/rabid_dog.geo.json`. [Cabeça original](references/rabid_dog-head.png).

`head2` usa uma seção de `7,96 × 8 × 6`, inclinada 27,5° em X no Geo. A cabeça principal tem `8,5 × 7 × 10`, seguida de seções faciais `5 × 3 × 7` e `5,5 × 5 × 6`. A mandíbula reúne três volumes de seções diferentes sob `jaw_root > jaw`; seu pivô fica atrás do focinho. A textura reforça essas mudanças de seção.

Aplicação ao Hyde: sequência caixa craniana → ponte nasal → maxila convergente → terminação facial dividida em duas metades oblíquas. O nariz continua pintado nas superfícies do focinho; não há um botão nasal sólido separado. A proporção esguia do cão não foi adotada.

## Scourge Beast

Arquivos `Bloodborne/mobs/scourge_beast/scourge_beast.bbmodel`, `scourge_beast.png` e geometria canônica no mesmo JAR, `assets/bloodborne/geo/scourge_beast.geo.json`. [Cabeça original](references/scourge_beast-head.png).

O crânio de `6 × 6,5 × 6` se liga à seção facial nominal de `5,4 × 6 × 10`, com `inflate -1,2`. Duas peças laterais nominais de `4³` giram ±45° em Z, também reduzidas por inflate. A mandíbula tem núcleo nominal `5 × 4,99 × 11`, `inflate -1,4`, além de tecido oral e região posterior próprios. Esses números nominais não são os tamanhos visuais finais após inflate.

Os dentes são lidos principalmente pelo contraste e recorte da textura, com comprimentos selecionados sobre tecido escuro. Aplicação ao Hyde: dez blocos dentários independentes de espessura zero, divididos para acompanhar a curvatura das duas arcadas. As faixas laterais têm dentes de larguras/comprimentos diferentes e caninos dominantes, com vãos entre eles. Os pixels e peças da referência não foram incorporados.

## Comparação com a v11 e correção da execução

A [concept art v11](../../concept/03a/hyde-concept-v11-basalt-organic.png) continua sendo a referência anatômica: crânio posterior largo, frente baixa, focinho desenvolvido, mandíbula forte, orelhas recuadas e pelo que altera o contorno. As referências acima orientam a construção em cubos; não substituem a identidade aprovada.

No estudo 02, a frente do focinho recuou aproximadamente uma unidade de modelo, ganhou base maxilar mais larga e passou a ter duas faces terminais oblíquas. O volume adicional empilhado na testa foi retirado. A mandíbula recebeu mais espessura atrás e no queixo, com mudança de eixo antes da frente. Três recortes de pelagem diferentes substituem a mesma franja repetida, e as mechas pintadas foram reunidas em fluxos maiores. Orelhas possuem raiz sólida larga, dobra interna e duas lâminas recortadas que se afunilam para trás, em vez de uma haste com ponta aplicada.

Os olhos vermelhos e a estrutura craniana geral foram preservados. Ainda cabe ao usuário avaliar o equilíbrio urso/Warg, o caráter demoníaco e a naturalidade das transições. Contagens, testes de arquivo e referências citadas não certificam qualidade artística ou fidelidade suficiente.

Para as orelhas, a referência visual prioritária foi a [imagem de Nargacuga fornecida](../../concept/03a/references-supplied/nargacuga-ears.png): implantação larga, lâmina lanceolada, afunilamento contínuo e orientação posterior. A raiz e a dobra permanecem volumétricas; transparência termina o contorno, em vez de substituir toda a orelha por uma lâmina isolada.
