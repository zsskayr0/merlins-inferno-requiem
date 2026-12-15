# Hyde — revisão corporal 02

**Base de proporções e distribuição de massa preservada no estudo 03, após avaliação do usuário.** O [estudo 03](../study_03/README.md) contém os refinamentos atuais. Esta pasta registra a entrega anterior, sem integração. A [v11](../../../concept/03a/hyde-concept-v11-basalt-organic.png) determina constituição ursina, postura, cauda, orelhas e membranas anteriores.

[Repouso editável](hyde_full_rest.bbmodel) · [Corrida editável](hyde_full_run.bbmodel) · [Planagem editável](hyde_full_glide.bbmodel) · [Pacote completo](hyde_corpo_estudo_02.zip)

[Prévia principal](preview.png) · [Todas as vistas com textura](prancha_preliminary.png) · [Todas as vistas neutras](prancha_neutral.png) · [Comparação corporal](comparacao_corporal.png)

## Refinamento do corpo

| Região | Decisão anatômica |
|---|---|
| Ombros e dorso | Peito elevado e inclinado, com dois grandes volumes formando uma seção chanfrada. O ápice torácico está em Y 31,56 e o quadril em Y 20,44; a linha dorsal desce para trás. |
| Pescoço | Uma transição larga e inclinada entra na base posterior do crânio e no tórax, sem acrescentar uma gola/juba. A cabeça não foi remodelada. |
| Abdômen | Seção de 11,3 unidades contra 15,8 do peito; altura menor e ventre recolhido distinguem caixa torácica e cintura. |
| Dianteiros | Braço de 6,3 × 14 × 8, antebraço alargado e palma de 6,4 × 3,5 × 7. Os volumes se encontram na região do punho; a textura prolonga o pelo em terminações irregulares, com pele exposta restrita à região distal. Sem elemento de armadura ou bloco de punho adicional. |
| Posteriores | Quadril e coxas rebaixados, preservando contraângulo de joelho/jarrete e apoio no solo. A massa da coxa é uma peça por lado. |
| Cauda | Quatro seções maiores, alongadas e progressivamente afuniladas, em arco descendente e ponta elevada. Um recorte transparente complementa o pelo da ponta. |
| Pelagem | Dois planos laterais do tórax e um na ponta da cauda. Grupos de pixels grandes estabelecem luz superior, meio-tom lateral e sombra inferior; sem ruído aleatório nem um cubo para cada músculo/tufo. |
| Patágio | Reserva recolhida junto ao flanco; duas superfícies abertas em planagem com borda posterior recortada. Não há vínculo, superfície ou bone ligando a membrana à coxa/pata traseira. |

A revisão mantém **69 elementos: 36 cubos volumétricos e 33 planos; 27 bones, zero meshes**. Desses, **35 elementos são a cabeça preservada**; o corpo acrescenta 21 volumes e 13 planos. A contagem foi consequência das funções acima, não uma meta ou teto artificial. Cada elemento contém sua justificativa no campo de comentário do projeto e em [authored-body.json](authored-body.json).

## Referências realmente examinadas e aplicação

Arquivos locais principais: `D:/WorkspaceLocal/Minecraft Mods/src/Models/book_of_dragons/mobs/dragons/nightfury.bbmodel` e `gronckle.bbmodel`, além dos respectivos `.fmdl.json` e `.frig.json` em `originais/decodificado/dragons`. Caminhos e hashes estão em [reference-application.json](reference-application.json). O [estudo técnico anterior](../../../concept/03a/book-of-dragons-study.md) contém imagens e inventário das peças.

- **Night Fury:** o tronco divide a direção entre `upper_body`, `upper_torso` e `lower_torso`; há repouso X de aproximadamente −15° no primeiro e +10° no último. No Hyde isso orientou peito, cintura e quadril com seções/eixos distintos. O contraângulo da cadeia `L_F_upperarm > L_F_forearm > L_F_paw` inspirou o apoio articulado anterior; não foi copiada a perna do dragão. A redução de seção nas primeiras partes da cauda orientou quatro volumes sucessivos, ampliados nesta revisão para seguir a v11.
- **Gronckle:** os planos inclinados do tronco e o pescoço largo demonstram robustez com continuidade de seção. O Hyde usa peito profundo, transição cervical larga e ombros assentados na mesma massa torácica. Não transfere a barriga arredondada, placas, espinhos ou cabeça do Gronckle.

Os projetos de referência são reconstruções Fauna com meshes que preservam seus cantos originais. Foram examinados como evidência de construção, sem conversão automática para o Hyde, cópia de peças ou pixels. A geometria do Hyde continua sendo inteiramente nativa de cubos/planos.

## Arquivos e leitura das prévias

Os três `.bbmodel` incluem textura preliminar embutida, hierarquia nomeada e comentários. Os `.geo.json` correspondentes são exports nativos separados para inspeção; não foram instalados em `src/main/resources`.

As pastas `preliminary` e `neutral` contêm frente, lateral, traseira, três quartos, corrida, planagem, superior aberto e escala indicativa com jogador de 1,80 m. Luz, escala de render e materiais são consistentes entre as vistas correspondentes das revisões. A vista superior usa enquadramento mais afastado para acomodar a abertura. As imagens são renderizações offline da própria geometria; não são capturas do Blockbench.

Atlas **128 × 64**: a metade esquerda conserva exatamente os pixels 64² da cabeça aprovada; a direita acrescenta os materiais corporais de baixa resolução. Não houve aumento da resolução dos olhos, dentes ou focinho. `hyde_full_neutral.png` permite avaliar massas e recortes; `hyde_full_emissive_mask.png` reserva apenas os olhos, sem instalar um efeito no jogo.

## Avaliação e limites

A silhueta passa a concentrar altura e peso na frente, com cintura mais estreita e quadril baixo, preservando a leitura de quadrúpede ágil. A cauda tem maior participação no equilíbrio visual. As arcadas e a expressão permanecem as aprovadas, sem novos refinamentos faciais. Os recortes de membrana alteram a silhueta anterior em planagem e deixam as patas traseiras livres.

Ainda devem ser avaliados visualmente pelo usuário o grau de robustez anterior, a proporção da cauda e a leitura da pelagem. Os cubos continuam expondo algumas mudanças de plano entre as massas. As poses são **estudos estáticos separados**; a troca entre membrana recolhida e aberta não é uma animação de deformação pronta. Não foram validados marcha contínua, recolhimento animado, sela, equipamento, colisão ou escala no jogo.

[Validação offline](validation.json): hierarquia, UV, equivalência entre `.bbmodel` e `.geo.json`, atlas embutido, cabeça preservada por elemento, contato das palmas com o solo, dorso descendente e posteriores livres do patágio. Os oito hashes da engenharia permanecem iguais ao baseline. Não houve nova dependência, abertura de Blockbench/Minecraft, controle de tela ou integração à entidade.
