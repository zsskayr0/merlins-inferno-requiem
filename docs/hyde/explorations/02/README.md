# Hyde — Etapa 2: três hipóteses anatômicas

> **REJEITADA integralmente pelo usuário em 12/12/2026.** A, B e C permanecem exclusivamente como registro de desenvolvimento. Nenhuma é base da geometria definitiva. A direção vigente está na [Etapa 3A](../../concept/03a/README.md), que suspende modelagem até aprovação conceitual.

**Etapa 1 aprovada pelo usuário. Esta entrega é a exploração da Etapa 2 e aguarda escolha da direção anatômica.** Nenhuma proposta substitui o proxy da entidade; engenharia e recursos de runtime foram preservados.

[Visão geral](visao_geral.png) · [Comparação de perfil, três quartos e patágio](comparacao.png) · [Silhuetas pretas](silhuetas.png) · [Avaliação crítica independente](review.md)

## Arquivos de cada proposta

| Proposta | Projeto principal editável | Geometria GeckoLib | Prancha com oito vistas | Cubos / bones |
|---|---|---|---|---:|
| A — Ursina | [hyde_a_ursina.bbmodel](a_ursina/hyde_a_ursina.bbmodel) | [hyde_a_ursina.geo.json](a_ursina/hyde_a_ursina.geo.json) | [Prancha A](a_ursina/prancha.png) | 35 / 30 |
| B — Primordial | [hyde_b_primordial.bbmodel](b_primordial/hyde_b_primordial.bbmodel) | [hyde_b_primordial.geo.json](b_primordial/hyde_b_primordial.geo.json) | [Prancha B](b_primordial/prancha.png) | 31 / 26 |
| C — Abissal | [hyde_c_abissal.bbmodel](c_abissal/hyde_c_abissal.bbmodel) | [hyde_c_abissal.geo.json](c_abissal/hyde_c_abissal.geo.json) | [Prancha C](c_abissal/prancha.png) | 33 / 28 |

Cada pasta contém também duas cópias **estáticas** `.bbmodel` e `.geo.json`: `_pose_run` e `_pose_glide`. Permitem inspecionar corrida e planagem diretamente como geometria, sem depender de uma timeline, plugin ou ciclo animado. O projeto principal mantém hierarquia e pivôs de estudo; as cópias posadas têm a orientação das peças consolidada para mostrar exatamente a pose. Nenhuma contém animações definitivas.

As oito imagens individuais são `lateral.png`, `frontal.png`, `traseira.png`, `tres_quartos.png`, `superior_aberto.png`, `corrida.png`, `planagem.png` e `escala.png`. O PNG de materiais sólidos está incorporado em cada `.bbmodel` e também existe ao lado, para abrir os projetos separadamente. Não é uma proposta de textura final.

## A — Ursina

A massa anterior é profunda, a cintura recua e a pelve fica compacta. O apoio dianteiro é mais plantígrado, com punhos e palmas largos; o membro traseiro usa contraângulo de coxa e jarrete para indicar impulso. A cabeça curta tem maxilas convergentes e mandíbula independente; as têmporas prolongam-se em cornos anteriores. O patágio de extensão intermediária guarda-se em três dobras por lado.

A mudança de seção de Rabid Dog é aplicada entre tórax de 14 unidades, cintura de 9 e pelve de 11. A hierarquia de Scourge Beast informa o domínio do tórax, sem transferir membros lupinos ou pelo. Giant Rat informa os planos faciais opostos; a continuidade de seção dos cornos é estudada a partir de Flesh Golem, sem copiar suas peças.

**Força da direção:** leitura imediata de montaria mamífera compacta. **Risco:** o rosto largo ainda pode parecer familiar ou bovídeo; órbita e maxilar precisam de uma escolha mais específica na fase de refinamento. Não se deve tentar resolver isso acrescentando placas ou uma textura elaborada.

## B — Primordial

O corpo tem eixo baixo e mais longo, pescoço quase horizontal e quadril mais alto. Cotovelos recolhidos, antebraços em contraângulo e apoio palmar amplo sustentam a postura anterior de impacto. O crânio em delta resulta de vigas faciais inclinadas, com cornos temporais que primeiro se abrem e depois apontam para a frente. Não há gola de Triceratops. O patágio tem dobra dupla e maior extensão longitudinal que lateral.

Os estudos de Rabid Dog e Maneater Boar orientam as transições entre seções, sem copiar o ventre do javali. A face usa a lógica de planos opostos de Giant Rat. A mudança de eixo e redução de seção dos cornos deriva da técnica observada em Flesh Golem. O perfil baixo e a cadeia de apoio são decisões próprias desta hipótese, não um rebaixamento da geometria de A.

**Força da direção:** maior contraste de postura e arquitetura craniana ancestral. **Risco:** a combinação de corpo longo, cabeça baixa e membros curtos pode comunicar réptil ou peso excessivo. A cadeia mamífera de cotovelo, esterno e punho precisará continuar clara se esta direção for escolhida.

## C — Abissal

A caixa torácica é curta e arqueada, com cintura curta e cabeça profunda em eixo cervical alto. O braço se dobra para trás e o antebraço longo volta a trazer o apoio para a frente; esse mecanismo também tensiona a superfície de planagem. Os planos faciais convergem numa face alta, enquanto os cornos acompanham as têmporas e descem junto ao rosto. O patágio largo, com reserva recolhida abaixo do flanco, transforma mais intensamente a silhueta.

A dominância escapular e a relação entre suporte e extremidades são avaliadas contra Scourge Beast; não foram copiados sua face ou seus dedos. Os planos oblíquos de Giant Rat são reinterpretados para um crânio vertical. As transições de seção de Rabid Dog e o afilamento dos cornos de Flesh Golem permanecem critérios de construção, não fontes de partes.

**Força da direção:** associação mais específica de cabeça, eixo cervical, corpo curto e patágio. **Risco:** a cabeça profunda e a membrana ampla exigem melhor demonstração de carga cervical e tecido recolhido. A novidade não comprova o funcionamento dessas regiões.

## Comparação e limites

| Critério pedido | A — Ursina | B — Primordial | C — Abissal |
|---|---|---|---|
| Silhueta | Peito alto, cintura recuada, rosto curto | Eixo baixo comprido, pelve mais alta | Corpo curto arqueado, rosto profundo, braços longos |
| Economia | Massas principais contínuas; detalhes faciais limitados | Menor quantidade; transições dependem de eixos largos | Poucas massas com maior contraste de proporção |
| Coerência anatômica | Apoio mamífero mais imediato | Carga anterior clara; risco de leitura reptiliana | Cadeia de braço própria; carga cervical ainda exige estudo |
| Expressividade facial | Cabeça, mandíbula e orelhas independentes | Crânio baixo e mandíbula separada; face menos expressiva | Face alta e mandíbula profunda; órbita precisa refinamento |
| Patágio | Leque intermediário, três dobras | Superfície longitudinal, duas dobras | Superfície larga de pipa, três dobras inferiores |
| Originalidade | Hipótese mais familiar | Combinação craniana e postura mais ancestrais | Identidade mais específica nesta revisão |
| Potencial de animação | Cadeias de apoio distintas | Bom potencial de compressão e investida | Maior amplitude de braços e membrana a resolver |
| Estilo do mod | Linguagem angular e massas orgânicas; sem copiar Ravager | Geometria craniana funcional; sem gola ornamental | Anatomia monstruosa, sem adereços demoníacos genéricos |
| Montaria ágil | Porte moderado, apoio largo | Comprimento é o maior risco de manobra | Corpo curto favorece a hipótese; abertura exige espaço |

As três ainda são bloqueios anatômicos angulares. As pranchas não provam qualidade final, movimento contínuo, flexão sem clipping, montabilidade ou integração ao renderer. A dobra de tecido ainda lê rígida e as extremidades são volumes de contato, não pés finalizados. A adequação completa ao estilo do mod também dependerá do refinamento aprovado e da futura textura, que não foi iniciada.

O jogador é um manequim neutro de 28.8 unidades (1.8 blocos) ao lado do animal. Não foi simulado um assento definitivo nem alterada a hitbox da engenharia. As larguras e alturas geométricas medidas, incluindo cornos e cauda, estão em [summary.json](summary.json); são limites visuais, não colisões implementadas.

## Autoria dos volumes e apresentação

Cada `anatomy.json` registra individualmente origem, dimensão, rotação, pivô, região material e justificativa de cada cubo. As três anatomias foram definidas separadamente. Não há geração aleatória, multiplicação de placas, interpolação entre espécies ou importação de partes das referências. Alinhamento matemático entre dobradiças foi usado para fechar contatos das articulações já escolhidas.

O [exportador](../../../../scripts/hyde/export_anatomy_studies.py) apenas serializa esses volumes em Blockbench/GeckoLib, consolida as duas poses estáticas e fotografa as vistas. Materiais são amostras de cores sólidas comuns às três propostas. Não existem sombras, músculos ou detalhes desenhados na textura para esconder a geometria.

As pranchas usam 16 unidades por bloco, **10.2 pixels por unidade**, painéis de 800 × 700, as mesmas câmeras por vista, o mesmo centro por vista e a mesma iluminação. Não há ajuste automático de tamanho para favorecer uma proposta. A visão geral aplica o mesmo recorte às três vistas em três quartos; as oito vistas completas preservam o enquadramento integral.

## Verificação

```powershell
python scripts/hyde/export_anatomy_studies.py
python scripts/hyde/validate_anatomy_studies.py
```

Passaram: leitura e estrutura dos nove `.bbmodel` e nove `.geo.json`; paridade geométrica entre fonte, Blockbench e GeckoLib em repouso/corrida/planagem; UV dentro do atlas; material incorporado idêntico ao PNG externo; cobertura das dobradiças por volumes de suporte; oito enquadramentos sem cortes em cada proposta. Erro máximo de serialização medido: aproximadamente 0.000000012 unidade de modelo.

Não foram abertos Blockbench, cliente, servidor ou GameTest. Esta validação não substitui uma conferência dentro do editor ou do jogo. Não foi necessário compilar a engenharia: esta etapa não alterou código nem assets de runtime.

**Próximo ponto de decisão:** aprovação de uma direção ou pedido de revisão anatômica. Nenhuma escolha, fusão das propostas, textura final, armadura, animação definitiva ou integração está autorizada implicitamente.
