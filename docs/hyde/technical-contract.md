# Project Hyde — contrato de integração v0.1

> **Atualização de 13/12/2026** — A entidade de desenvolvimento usa a [revisão Basalt e seu rig](model/07_basalt/README.md#rig-e-entrega). Os registros abaixo descrevem os estudos anteriores. O assento e o controlador de locomoção foram preservados.

> **Escopo artístico vigente:** cabeça v05 e base corporal preservadas; [revisão corporal 03](model/06_full_body/README.md) em avaliação, sem integração ao Hyde normal. Capturas no Minecraft foram solicitadas expressamente pelo usuário e realizadas por uma bancada opt-in de namespace/save próprios, com jogador real. A engenharia e este contrato histórico de runtime não foram alterados; o rig artístico não foi aplicado à entidade normal.

> **Decisão atual da modelagem:** [v11 nativa](model/03b/v3_native/README.md) por cubos rotacionados e planos transparentes, sem meshes, adaptador ou novas dependências. Textura preliminar autorizada; focinho no bloco craniano e dentes em blocos separados de espessura zero com UV própria. Não integrada; este contrato histórico não foi aplicado à nova arte.

> **Direção artística v0 rejeitada integralmente pelo usuário.** Escala visual, hierarquia e anatomia abaixo são registro histórico do protótipo rejeitado; não são base nem restrição artística para as novas propostas. Permanecem aproveitáveis os estados de engenharia, as interfaces de sincronização e a separação física/renderização. O contrato visual deverá ser refeito após aprovação da nova anatomia. A hitbox é um parâmetro experimental da engenharia, não uma proporção artística aprovada.

> **Atualização artística da Etapa 3A:** preservar proporções, musculatura, cauda, orelhas alongadas e patágio da v9. A nova revisão remove completamente os chifres, pede arcadas superior e inferior monstruosas parcialmente expostas mesmo em repouso e olhos vermelhos intensamente emissivos. A pelagem diminui gradualmente nas extremidades até pele espessa escura/quase queratinosa, com garras mais retas, angulosas e afiadas, mantendo patas e dedos mamíferos, sem cascos ou aparência de luvas/armadura. Basalt e membranas vinho-violáceas permanecem estudos de cor na ilustração. O patágio amplo continua exclusivamente anterior/flancos, com posteriores livres. Sem nova juba, placas, espinhos ou fissuras de lava. Isso registra uma necessidade visual; não altera física, tuning, hitbox, montagem, rede ou rig e não autoriza textura UV final ou implementação de emissivo no jogo. Ver [direção vigente](concept/03a/README.md).

Data: 2026-12-12. Contrato de protótipo acordado entre Session A (engenharia) e Session B (arte). Valores experimentais, sem aprovação de balanceamento final.

## Plataforma e isolamento

O checkout real usa Minecraft 1.21.1, NeoForge 21.1.249, Java 21, GeckoLib 4.8.4 e namespace `merlins_inferno`. A indicação Forge 1.20.1 / `merlinsinferno` no pedido e no design está desatualizada em relação ao projeto. Não há migração de plataforma neste trabalho. Não há implementação de Wyverns no código atual; os sistemas delas são referência documental.

Engenharia mantém entidade, controlador, rede, comandos, registros e testes. Arte mantém geo, textura, animações, fonte editável, gerador, HydeModel e HydeRenderer. Trabalhamos no checkout compartilhado para preservar as muitas alterações preexistentes, em arquivos separados; nenhuma alteração alheia deve ser revertida.

## Escala e rig

- 16 unidades de modelo por bloco; frente em -Z no asset. Hitbox fixa inicial 1.35 × 1.55 blocos; colisão vanilla é um prisma quadrado, não acompanha comprimento nem membrana aberta.
- Ombros ~24 unidades, largura recolhida ~20, comprimento cabeça + corpo ~34, cauda curta adicional. Corredores de dois blocos são alvo de validação.
- `root > body`; `body > pelvis, neck, front_left, front_right, hind_left, hind_right, patagium_left, patagium_right, saddle_anchor, armor_anchor`; `neck > head > jaw, ear_left, ear_right`; membros com `_lower` e `_paw`; `pelvis > tail`. Ajustes menores de parentesco devem ser registrados pela arte.
- `saddle_anchor = (0,23.2,2)`, equivalente ao apoio do cavaleiro em y=1.45, z=+0.125 no asset. Engenharia converte frente -Z do asset para frente +Z local da entidade; a posição mundial do passageiro acompanha yaw. Sela/proteção não possuem itens nesta etapa.
- Sem crescimento nesta iteração: escala 1.0 e sem filhotes montáveis implícitos. Futuro crescimento deve alterar render, colisão e assento juntos.

## Dados e autoridade

`HydeEntity.movementState()` expõe `HydeMovementState`: IDLE, WALK, TROT, RUN, SPRINT, BRAKE, DRIFT_LEFT, DRIFT_RIGHT, JUMP, GLIDE, LANDING, CHARGE, IMPACT, EXHAUSTED. Estados físicos vêm do servidor. O código não aguarda a duração de uma animação para pousar ou colidir.

`getPatagiumOpen(partialTick)` expõe 0..1, com abertura/recolhimento interpolados em seis ticks. `getDriftAmount(partialTick)` expõe -1..1, positivo para esquerda, negativo para direita. Dados sincronizados incluem velocidade real, estado, abertura, drift e atributos físicos de depuração. A animação não decide física.

Movimento do protótipo será simulado no servidor a partir de intenções limitadas e validadas do passageiro autorizado; clientes interpolam posição e pose. Sem predição local nesta etapa: latência real precisa ser avaliada em multiplayer. Intenções expiram e nunca contêm posição, velocidade ou stamina fornecidas pelo cliente.

## Animações

Prefixo `animation.hyde.`: idle, walk, trot, run, sprint, jump, glide_open, glide, glide_close, landing, drift_left, drift_right, brake, charge, impact, submission, exhausted. O controller principal escolhe loops/poses pelo estado. Abertura/fechamento do patágio usa parâmetro interpolado físico para responder inclusive a transições interrompidas, sem exigir reprodução integral de clipes.

Biblioteca futura do pedido inclui accelerate, drift_recovery, jump_preparation, glide_banking, running_landing, attack, stagger, hurt, rest, sleep, eat, threat_display, curious, playful e death. Ausência de um clipe não significa sistema de gameplay implementado. Rendição e exaustão têm poses reservadas; obtenção por Resolve, genética e reprodução não são parte da primeira entrega.

## Segurança de gameplay e revisão

Não há voo ativo, salto adicional no ar, ganho de altitude ao abrir membrana ou turbo ao sair de drift. Cada planagem possui orçamento aéreo limitado, que só reinicia ao tocar o chão. Nenhum bloco é destruído. Spawn e vínculo de teste são exclusivos de comando de operador, separados da futura domesticação.

Compilar, testar matemática/persistência/assets fora do jogo. Não iniciar cliente, servidor ou GameTest sem permissão explícita. Registro de resultados e roteiro manual em README da feature.
