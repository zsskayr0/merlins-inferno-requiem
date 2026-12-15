# Hyde v11 — reconstrução nativa para revisão

> **GEOMETRIA REJEITADA pelo usuário.** Este conjunto foi preservado como histórico. O corpo está suspenso; o trabalho vigente é exclusivamente o [estudo craniano](../../04_head/README.md). Nenhuma parte anatômica deste modelo é base da nova cabeça. O estado de candidato descrito abaixo pertence à entrega anterior rejeitada.

**Candidato artístico, ainda não aprovado nem integrado à entidade.** Esta versão substitui a abordagem híbrida rejeitada. Foi reconstruída com volumes escolhidos individualmente a partir da concept art v11; não é uma conversão da malha anterior.

[Modelo editável](hyde_v11_native.bbmodel) · [Pose aberta editável](hyde_v11_native_glide_study.bbmodel) · [Prancha preliminar](prancha_preliminary.png) · [Prancha neutra](prancha_neutral.png) · [Geometria nativa](hyde_v11_native.geo.json)

## Construção

São **47 cubos volumétricos e 46 planos recortados, em 27 bones**, sem meshes. Os 46 planos incluem 32 planos cruzados para as 16 garras, seis planos dentários, dois pavilhões auriculares, quatro contornos discretos de pelo e duas membranas. A quantidade resulta dessas funções; não foi usada como meta ou limite.

Peito, cernelha e quadril têm seções diferentes, ligadas por cintura e pescoço oblíquos. Coxa e jarrete mudam de eixo. Quatro segmentos progressivamente menores articulam a cauda. A transição distal entre pelo e pele está pintada no próprio antebraço/jarrete, sem peças de luva ou armadura.

O **focinho e o nariz são textura no bloco craniano**, sem cubo saliente adicional. Os **dentes têm blocos separados**, com exatamente zero de espessura e UV exclusiva: `upper_arcade_L/R`, `lower_arcade_L/R`, `front_upper_teeth` e `front_lower_teeth`. O pequeno afastamento da superfície evita sobreposição. A arcada inferior acompanha o bone `jaw`; a superior, `head`. As ilhas dentárias estão separadas no mesmo atlas preliminar; não exigem um segundo material ou renderizador.

O patágio recolhido fica nas laterais do tórax. O arquivo de estudo aberto troca essa reserva pela superfície lateral ampla, com borda recortada e dobras pintadas, entre dianteiros e flancos. Os dois bones `patagium_L/R` descendem de `thorax`; nenhum se vincula à pelve ou aos posteriores. As patas traseiras ficam livres. São **dois estudos estáticos**, sem mecanismo definitivo de abrir/recolher ou simulação de membrana.

## Referências e aplicação verificável

- **Scourge Beast:** `Bloodborne/mobs/scourge_beast/scourge_beast.bbmodel`, sua textura e a geometria original `assets/bloodborne/geo/scourge_beast.geo.json` no JAR. Arcadas como faixas texturizadas, gengiva escura, dentes pequenos irregulares e poucos caninos dominantes orientam os seis planos dentários. A hierarquia cabeça/mandíbula mantém a leitura em repouso e na abertura. Não foram copiados pixels ou partes.
- **Rabid Dog / Giant Rat:** conclusões do [estudo aprovado](../../../reboot/reference-study.md). Mudanças de seção aparecem em `thoracic_core`, `waist_section` e `pelvic_section`; os planos temporais/mandibulares têm inclinações próprias. Não há cubo por músculo.
- **Night Fury e Gronckle:** `book_of_dragons/mobs/dragons/nightfury.bbmodel` e `gronckle.bbmodel`, com as [prévias e análise já documentadas](../../../concept/03a/book-of-dragons-study.md). A leitura por massas principais, os apêndices articulados e a separação entre material pintado e silhueta orientam a reconstrução. Os projetos extraídos possuem elementos mesh; aqui são referências de linguagem visual, não geometria reutilizada nem evidência de export nativo de cubos.
- **Demon Boar:** referência visual fornecida em `concept/03a/references-supplied/demon-boar-hydra-team.png`. Foram retomados o contraste focal e a separação de grandes massas em linguagem Minecraft, sem copiar focinho suíno, presas ou espinhos.

## Prévia e avaliação crítica

As pastas `preliminary/` e `neutral/` contêm frente, perfil, traseira, três quartos, superior aberto, planagem, corrida, escala, cabeça e mandíbula aberta. As poses são estudos estáticos; a corrida não é um ciclo final. A escala indicativa usa 16 unidades por bloco e jogador de 28,8 unidades (1,80 m); não modifica hitbox, assento ou montagem.

O perfil estabelece peito dominante, cintura e cadeia traseira dobrada; em frontal, as patas têm apoio amplo e dedos separados. Os planos dentários preservam uma boca exposta sem esculpir cada dente. A membrana altera a largura na vista superior e deixa os posteriores independentes. O relevo muscular continua dependente das massas principais, com angulosidade deliberada de cubos.

Pontos que ainda precisam de avaliação artística: leitura lupina da cabeça em perfil com focinho exclusivamente pintado; continuidade aparente entre cernelha, braço e tórax; contraste da pelagem à distância; área projetada do patágio em três quartos; expressão em escala de jogo. As referências são parâmetro de comparação, não certificação de qualidade equivalente. A aprovação da concept art não aprova automaticamente esta transposição.

A textura de 256 × 256 é **preliminar**, com agrupamentos de pixels escolhidos, sem ruído aleatório. `hyde_v11_preliminary_glowmask.png` separa os pixels vermelhos dos olhos; o render offline os mostra sem atenuação de luz. Nenhuma camada emissiva foi instalada no jogo. Os materiais neutros preservam os recortes de transparência para a inspeção geométrica.

## Formato e validação

`.bbmodel` Bedrock editável, textura incorporada; `.geo.json` 1.12 com cubos e UV por face, sem `poly_mesh`. A conversão de eixos e a inversão dos UVs superior/inferior seguem o codec Bedrock do Blockbench 5.2.4 instalado, inspecionado sem abrir sua interface.

[Validação offline](validation.json): hierarquia, elementos referenciados, dimensões, transparência, UVs, correspondência entre os dois formatos e hashes dos arquivos de runtime registrados antes desta reconstrução. Reproduzir com `python scripts/hyde/author_native_v11.py` e `python scripts/hyde/validate_native_v11.py`, na raiz do repositório. Cada volume e sua função estão em [authored-cubes.json](authored-cubes.json).

As prévias foram rasterizadas a partir da geometria e do atlas reais, sem imagegen. **Não houve abertura desta versão na interface do Blockbench nem teste desta arte no Minecraft.** O conjunto não altera dependências, renderização, física, hitbox, rede, persistência ou modelo ativo da entidade. Próximo ponto de decisão: revisão desta geometria e da leitura preliminar; textura definitiva e integração continuam pendentes.
