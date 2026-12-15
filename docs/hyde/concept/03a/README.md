# Hyde — Etapa 3A: conceito antes da modelagem

> **Escopo atual posterior:** cabeça v05 e proporções corporais preservadas. A [revisão corporal 03](../../model/06_full_body/README.md) segue a v11 e refina ombros, patas/garras, pelagem, cauda e patágio. Inclui capturas reais no Minecraft expressamente solicitadas, por bancada isolada e sem controle de tela. Aguarda avaliação artística, sem integração à entidade normal ou textura definitiva. A transposição completa antiga foi rejeitada e não foi reutilizada; registros de suspensão corporal abaixo são históricos.

**Status: direção anatômica v11 APROVADA pelo usuário em 12/12/2026. Etapa 3B autorizada, sem integração ou textura final.** Após a [investigação técnica](../../technology/mesh-feasibility.md), a abordagem híbrida foi descartada pelo usuário. A direção atual é a [reconstrução com cubos e planos nativos](../../model/03b/v3_native/README.md), com textura preliminar autorizada; focinho pintado na cabeça e dentição em blocos planos separados, inspirada no Scourge Beast. A engenharia e o proxy cinza permanecem preservados.

[Prancha atual — v11 Basalt orgânico](hyde-concept-v11-basalt-organic.png) · [Base anterior — v9](hyde-concept-v9-basalt.png) · [Revisão crítica](concept-review.md) · [Book of Dragons](book-of-dragons-study.md) · [Referências fornecidas](references-supplied.json)

## Direção vigente

A solicitação mais recente preserva proporções corporais, musculatura, cauda, orelhas alongadas e patágio da v9, mas pede identidade infernal mais orgânica, sem chifres:

- Pelagem cinza-carvão Basalt preservada no corpo, cabeça e cauda, diminuindo gradualmente nos segmentos distais dos quatro membros até revelar pele espessa escura, quase queratinosa. Sem borda de luva/bota ou peças de armadura.
- Crânio robusto ursino com focinho/planos mais lupinos, mandíbula forte e arcadas superior e inferior monstruosas: dentes alongados, afiados e parcialmente expostos mesmo em repouso. A boca não deve parecer selada pelos lábios.
- Duas orelhas longas, pontiagudas e recuadas, inspiradas nas imagens fornecidas de Nargacuga e Fenridon. São as únicas pontas da silhueta craniana: todos os chifres foram removidos, inclusive raízes.
- Olhos intensamente vermelhos e emissivos, mantendo órbitas profundas e expressão predatória.
- Garras mais retas, angulosas, alongadas e afiadas, em dedos mamíferos separados e patas com apoio amplo. Sem cascos, fusão de dedos ou lâminas metálicas.
- Duas membranas amplas e escuras com nuances avermelhadas/violáceas, vinculadas exclusivamente aos membros dianteiros e flancos do tronco, preservando o contorno curvo da v8. Os membros posteriores ficam livres, próximos ao corpo/recuados em planagem. Preservar o recolhimento quase inteiramente oculto sob a pelagem; sem asas independentes.

**A remoção dos chifres e os olhos vermelhos emissivos substituem as orientações anteriores da v9. A configuração do patágio permanece a da v8/v9**, sem vínculo com membros traseiros e sem retornar à pequena prega das v3–v5. As imagens e prompts anteriores permanecem históricos. O pedido integral anterior está em [art-direction-rework.md](art-direction-rework.md), sujeito às correções posteriores acima.

## Conteúdo e limites da v11

Prancha com vista terrestre em três quartos, perfil com referência humana, duas expressões da cabeça e vista dorsal de planagem. A vista aberta conserva quatro membros: os dois dianteiros sustentam as membranas, enquanto os dois posteriores ficam livres e recuados, separados da borda do tecido por espaço visível. As membranas retornam ao tórax e apresentam bordas curvas com recortes côncavos. Não há asas independentes, armadura, sela, placas corporais ou espinhos dorsais.

O estudo preserva corpo, musculatura, cauda e orelhas, modificando dentição, olhos e extremidades e removendo os chifres. A revisão crítica registra a inspeção e os limites do resultado. O patágio continua sem vínculo com as patas traseiras. A extensão aberta foi mantida visualmente ampla; não houve medição de área equivalente entre pinturas. O recolhimento aparece apenas como ausência da membrana exposta nas vistas terrestres: ainda falta resolver seu percurso físico em desenho específico e, após aprovação, em 3D. A prancha não comprova aerodinâmica, rig, ergonomia montada, colisão ou topologia. A escala humana é indicativa.

A aparência infernal busca vir da dentição, pele distal, garras e expressão, sem chifres, nova juba, armaduras, placas, espinhos dorsais, chamas ou fissuras de lava. O usuário autorizou Basalt e olhos emissivos nesta ilustração; isso não aprova o fenótipo final, textura UV ou camada emissiva do modelo.

## Uso concreto das referências

| Referência | Aplicação | Limite |
|---|---|---|
| Black Bear | Peito profundo, massa anterior e apoio amplo das patas | Sem incorporar armadura; as garras arredondadas foram substituídas |
| Warg branco | Eixo predatório, projeção facial e cauda mamífera | Sem transferir a pelagem volumosa |
| Nargacuga e Fenridon fornecidos | Orelhas recuadas preservadas; Nargacuga também orienta contraste escuro e planos orbitais na v9 | Sem anatomia de dragão ou felino |
| Behemoth/Triceratops descritos pelo usuário | Referência histórica dos chifres v6–v9 | Chifres agora integralmente removidos |
| Night Fury e Gronckle locais | Continuidade cervical, seções de massa, articulações e estudo de membrana | Sem copiar peças, rigs, asas ou adicionar Fauna Engine |
| Demon Boar | Futura tradução de pelagem por planos e clusters | Sem anatomia suína ou paleta copiada |
| Bloodborne e criaturas internas | Scourge Beast e Rabid Dog foram reinspecionados para planos de mandíbula/face, cavidades e contraste focal da v9; demais técnicas permanecem na futura modelagem | Sem reutilizar pixels/peças, copiar máscaras brancas, ferimentos ou anatomia magra |
| Duas novas referências de extremidades | Pele distal escura e garras retas/angulosas | Sem copiar cascos, armaduras, fogo ou proporções corporais |
| Nova referência de olhos | Vermelho intenso e emissivo | Sem acrescentar padrões vermelhos pelo corpo |
| Última referência de dentição | Arcadas superior/inferior afiadas e expostas | Sem transferir chifres, crânio reptiliano ou corpo sem pelo |

As doze imagens fornecidas estão preservadas em `references-supplied/`, com origem, função e hash. O estudo original de Bloodborne continua em [reference-study.md](../../reboot/reference-study.md). A influência geométrica das referências ainda terá de ser demonstrada na futura modelagem; uma pintura não certifica sua tradução para o formato do projeto.

## Histórico e prompts

Produção pelo **image_gen integrado**, em modo de edição; sem CLI/API externa. Prompts exatos:

1. [v1](imagegen-prompt-v1.md): rejeitada internamente por membros adicionais na vista aberta.
2. [v2](imagegen-prompt-v2.md): quatro membros; superada pela crítica à face felina, excesso de pelo e patágio daquela versão.
3. [v3](imagegen-prompt-v3.md): corpo ursino, pelagem curta e pequena prega axilar.
4. [v4](imagegen-prompt-v4.md): [prancha histórica](hyde-concept-v4.png), anterior à revisão de orelhas/chifres.
5. [v5](imagegen-prompt-v5-detail.md): [detalhe axilar histórico](hyde-axilla-detail-v5.png), agora superado.
6. [v6](imagegen-prompt-v6.md): orelhas recuadas e patágio amplo; arquivada por chifres curtos e volume cervical.
7. [v7](imagegen-prompt-v7.md): correção localizada de chifres, focinho e volume cervical; base considerada muito próxima do desejado pelo usuário.
8. [v8](imagegen-prompt-v8.md): preserva a v7 e ajusta chifres, mandíbula e ligação/contorno do patágio; base corporal da v9.
9. [v9](imagegen-prompt-v9.md): identidade infernal por crânio lupino, órbitas profundas, caninos e chifres angulosos; estudo de cor Basalt e membrana vinho-violácea, agora base histórica.
10. [v10](imagegen-prompt-v10.md): remove chifres, introduz olhos vermelhos, transição distal de pele e garras; arquivada por dentição ainda convencional e curvatura das garras na vista dorsal.
11. [v11](imagegen-prompt-v11.md): correção localizada para reforçar as duas arcadas expostas e tornar as garras mais retas. Arquivo atual: `hyde-concept-v11-basalt-organic.png`.

As demais imagens históricas estão em `iterations/`, incluindo as revisões [v4/v5](iterations/concept-review-v4-v5-superseded.md), [v7](iterations/concept-review-v7-superseded.md), [v8](iterations/concept-review-v8-superseded.md) e [v9](iterations/concept-review-v9-superseded.md). Não são propostas concorrentes atuais.

## Próxima aprovação

A v11 já foi aprovada. A tecnologia escolhida é cubos e planos transparentes, sem adaptador ou novas dependências. A decisão pendente é a revisão da [geometria editável nativa e suas prévias](../../model/03b/v3_native/README.md), antes da textura definitiva ou integração. O estudo pintado Basalt não substitui a aprovação geométrica. Outros fenótipos, rig/animação e equipamento mantêm seus próprios pontos de revisão.

Durante a produção das pranchas 3A não foram criados modelos, UVs, texturas de jogo, armaduras ou animações, nem iniciado Minecraft. Posteriormente houve bloqueio interno 3B e prova de conceito temporária no Minecraft, expressamente autorizada, conforme o relatório técnico. Nenhuma proposta foi integrada ao Hyde, nem alterada sua física, hitbox, rede, persistência ou montagem. Os sistemas existentes são os inventariados no [README técnico](../../README.md); os sistemas apenas previstos no design não são declarados implementados.

