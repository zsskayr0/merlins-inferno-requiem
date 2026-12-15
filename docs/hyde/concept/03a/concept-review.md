# Etapa 3A — revisão visual da proposta orgânica v11

**Status:** estudo solicitado, para avaliação do usuário. Não constitui aprovação da anatomia, geometria ou textura final.

[Prancha inspecionada](hyde-concept-v11-basalt-organic.png) · Prompts [v10](imagegen-prompt-v10.md) e [v11](imagegen-prompt-v11.md) · [Revisão v9 arquivada](iterations/concept-review-v9-superseded.md)

## Conferência visual

- Corpo ursino, proporções, musculatura, cauda longa, orelhas recuadas e quantidade de pelo no tronco preservados. A redução de pelagem é localizada nas extremidades, conforme solicitado.
- Chifres removidos da vista principal, perfil, cabeças aproximadas e estudo dorsal. Não restam bases ou substitutos ósseos.
- Dentição superior e inferior alongada, afiada e exposta com a mandíbula próxima do repouso. A v10 ainda tinha dentes pequenos convencionais; a edição v11 reforçou as arcadas, inclusive na cabeça aberta. Os lábios não selam a boca. O encaixe entre dentes ainda precisa de conferência tridimensional, sem assumir que a pintura certifica oclusão.
- Olhos vermelhos intensos nas órbitas profundas, com brilho localizado. A pintura não implementa render layer emissiva no jogo.
- Pelagem progressivamente menor nos antebraços distais e pernas inferiores, passando para pele escura espessa com dobras e tendões visíveis nas patas. Não há peças separadas, borda reta de luva/bota ou placas de armadura.
- Garras alongadas, afiadas e de seção angular, mais retas, mantendo leve curvatura anatômica. A v11 reduziu a curvatura de gancho principalmente no estudo dorsal. As patas continuam amplas, com dedos separados, sem cascos.
- Patágio vinho-violáceo conserva área/contorno e vínculo exclusivamente com membros dianteiros e flancos do tronco. Posteriores livres e recuados; quatro membros no total e nenhum par de asas independente.
- Sem nova juba, placas ósseas, espinhos dorsais, chamas ou fissuras de lava.

## Referências efetivamente utilizadas

As quatro novas imagens fornecidas estão preservadas com origem e SHA-256 no [manifesto](references-supplied.json). As duas primeiras orientaram pele distal e direção das garras; a terceira, olhos vermelhos; a última, arcadas dentárias expostas. Os chifres, a cabeça reptiliana e o corpo sem pelo da referência dentária não foram transferidos.

A v10 foi editada a partir da v9 usando essas quatro referências. A v11 editou apenas dentição e curvatura das garras da v10, com a referência dentária como apoio. A v10 está em `iterations/hyde-concept-v10-dentition-pending.png`. Produção pelo image_gen integrado, sem geração procedural de geometria.

## Limites e próxima avaliação

A quantidade de superfície do patágio e as proporções foram preservadas visualmente, sem medidas equivalentes entre pinturas. A prancha não certifica sustentação, recolhimento contínuo, rig, amplitude articular, UV ou ergonomia montada. O estudo da dentição precisa de revisão espacial de oclusão; as pregas da pele não são autorização para peças individuais.

Nenhuma engenharia, entidade, rede, física ou asset de runtime foi alterado. Não foram criados modelo, textura UV final, rig, variante ou equipamento. A próxima etapa aguarda avaliação desta direção.

