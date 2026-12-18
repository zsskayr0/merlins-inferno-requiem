---
id: 01M8AJSVCRR9KSY1WE6VJ4HSMY
titulo: Monazite & Rare Earth Element
tipo: tarefa
status: pendente
scheduled_at: null
duration_min: 5
due_date: 2026-11-25
tags: []
prioridade: baixa
subtarefas: []
espaco: pessoal
evento_externo:
  provider: null
  event_id: null
  synced_at: null
criado_em: 2026-11-26T00:06:35.672597173Z
atualizado_em: 2026-11-26T06:32:43.219234Z
criado_por: 01M2M8DPSVSFM1P02RPS3SY247
aliases:
- Monazite & Rare Earth Element
---
# HANDOFF — Monazite & Rare Earth Element

**Projeto:** Merlin's Inferno
**Dimensão:** Evergarden
**Bioma:** Vestra
**Círculo:** C2
**Status:** Implementado no código; validação em jogo pendente

---

## 1. Objetivo

Implementar uma cadeia de obtenção de Monazite e Rare Earth Element por meio de depósitos minerais encontrados nas praias de Vestra.

A mecânica deve incentivar exploração, mineração, comércio e progressão, permitindo também o processamento de blocos por explosões de TNT.

Não adicionar máquinas, sistemas químicos ou novos mecanismos tecnológicos para essa feature.

## 2. Monazite Sand

**Registry ID:** `merlins_inferno:monazite_sand`

Bloco de areia mineral encontrado naturalmente em veios irregulares entre os blocos de areia comum das praias de Vestra.

### Worldgen

- Gerar exclusivamente nas praias de Vestra.
- Distribuir em veios e pequenos depósitos entre a areia vanilla.
- Não substituir toda a superfície do bioma.
- Utilizar frequência e tamanho de depósitos configuráveis.
- Manter propriedades físicas de areia, incluindo gravidade.

### Processamento

Receita de aquecimento convencional:

`1 Monazite Sand → 1 Monazite`

O resultado é um item mineral bruto (*raw ore*).

## 3. Monazite

**Registry ID:** `merlins_inferno:monazite`

Item mineral bruto obtido pelo aquecimento de Monazite Sand.

### Crafting

Nove unidades de Monazite, distribuídas em uma grade 3×3 completa, produzem um Monazite Block.

`9 Monazite → 1 Monazite Block`

## 4. Monazite Block

**Registry ID:** `merlins_inferno:monazite_block`

Bloco mineral compactado, produzido exclusivamente por crafting.

Sua principal função é permitir a obtenção probabilística de Rare Earth Element.

### Loot table

Ao destruir o bloco por mineração convencional ou explosão de TNT, executar um sorteio com resultados mutuamente exclusivos:

| Probabilidade | Resultado |
| --- | --- |
| 85% | 3× Monazite |
| 15% | 1× Rare Earth Element |

Cada destruição executa apenas um sorteio.

Não é permitido obter os dois resultados simultaneamente.

### Mineração convencional

- A ferramenta adequada executa a loot table normalmente.
- Silk Touch recupera o Monazite Block intacto, sem sorteio.
- Fortune não altera as quantidades ou probabilidades.
- Ferramentas inadequadas não devem conceder os resultados especiais.

### Destruição por TNT

O Monazite Block também poderá ser processado por explosões de TNT.

**Comportamento obrigatório:**

1. Uma explosão de TNT destrói o Monazite Block quando ele estiver dentro da área efetivamente afetada.
2. O bloco executa a mesma tabela probabilística da mineração convencional.
3. Existe 85% de chance de gerar 3 Monazite ou 15% de chance de gerar 1 Rare Earth Element.
4. Os itens resultantes não podem ser eliminados pelo mecanismo de redução de drops da própria explosão.
5. A TNT não altera as probabilidades nem aumenta o rendimento.

### Compatibilidade com redstone

A interação com TNT deve funcionar com mecanismos vanilla de redstone.

Isso permite que jogadores construam sistemas próprios de britagem por explosão, sem exigir máquinas adicionais do Merlin's Inferno.

A feature não deve implementar dispensers modificados, colocadores automáticos de blocos ou estruturas de automação próprias.

A colocação dos Monazite Blocks permanece sujeita às mecânicas normais do Minecraft e às integrações de outros mods, quando presentes.

**Nota técnica:** o processamento por explosão deve ser testado separadamente da mineração, pois o Minecraft pode aplicar regras específicas de sobrevivência dos drops após explosões.

## 5. Rare Earth Element

**Registry ID:** `merlins_inferno:rare_earth_element`

Item mineral bruto que representa uma mistura de diferentes terras raras.

### Identidade visual

- Fragmento mineral de formato irregular.
- Múltiplas cores distribuídas pela superfície.
- Inclusões e pequenos cristais de diferentes tonalidades.
- Aparência bruta, sem aspecto de metal refinado.
- Identidade visual distinta de Monazite e dos demais minérios.

O item representa uma mistura mineral, não um elemento químico individual.

### Utilização no C2

O Rare Earth Element não terá aplicações diretas na fabricação de ferramentas, armaduras ou equipamentos durante o C2.

Suas funções previstas são:

**Comércio:** poderá ser utilizado como mercadoria valiosa em trocas com os povos do Evergarden.

**Progressão:** será utilizado futuramente na fabricação do **Trophy of Fae**, componente da Caixa de Pandora correspondente à rota mundana, necessário para a transição de círculo.

A receita completa do Trophy of Fae permanece indefinida.

## 6. Fluxo de obtenção

```
EVERGARDEN — VESTRA
        |
        v
  Monazite Sand
        |
        | Aquecimento
        v
     Monazite
        |
        | Crafting 3x3 (9 unidades)
        v
  Monazite Block
        |
        | Mineração ou TNT
        v
  Sorteio de loot
        |
        +--- 85% ---> 3x Monazite
        |
        +--- 15% ---> 1x Rare Earth Element
                              |
                              +--> Comércio
                              |
                              +--> Trophy of Fae
                                      |
                                      v
                                Caixa de Pandora
                                      |
                                      v
                              Transição C2 → C3
```

## 7. Escopo da implementação

### Implementar

- Monazite Sand e sua geração natural em Vestra.
- Monazite como item bruto.
- Receita de aquecimento de Monazite Sand.
- Monazite Block e sua receita 3×3.
- Loot table com 85% para 3 Monazite e 15% para Rare Earth Element.
- Compatibilidade da loot table com mineração manual.
- Processamento do Monazite Block por explosões de TNT.
- Preservação dos drops gerados pela explosão.
- Comportamento de Silk Touch e Fortune.
- Item Rare Earth Element com identidade visual multicolorida.

### Implementação futura

- Comércio com povos do Evergarden.
- Trophy of Fae e sua receita.
- Integração com a Caixa de Pandora.
- Eventuais aplicações adicionais no C3.

### Fora do escopo

- Pressure Forge.
- Cold Forge.
- Separação em elementos químicos individuais.
- Máquinas de britagem.
- Dispensers modificados.
- Novos sistemas de automação.
- Combustíveis ou fluidos exclusivos para processamento de Monazite.

## 8. Critérios de aceitação

A feature estará funcional quando:

1. Monazite Sand gerar naturalmente entre a areia comum das praias de Vestra.
2. Seu aquecimento produzir Monazite.
3. Nove Monazite produzirem um Monazite Block.
4. A quebra convencional executar corretamente a loot table.
5. Uma explosão de TNT puder destruir o bloco e gerar o resultado do sorteio.
6. Os resultados da TNT não sofrerem perda por *explosion decay*.
7. Silk Touch recuperar o bloco intacto.
8. Fortune não afetar a probabilidade ou quantidade dos drops.
9. Os resultados forem mutuamente exclusivos.
10. O comportamento funcionar em mundos singleplayer e servidores dedicados.

## 9. Diretriz de design

A Monazite é um recurso de exploração e progressão, não o início de uma cadeia industrial.

A possibilidade de usar TNT oferece uma interação adicional com mecânicas existentes do Minecraft, permitindo que jogadores desenvolvam suas próprias soluções de processamento.

A feature deve permanecer simples, intuitiva e compatível com a identidade de aventura e fantasia do Merlin's Inferno.

![areia-monozitica.webp](src/Media/2026-11/areia-monozitica-01M8AK0G0AHQ9CTR8EXM7N804K.webp)

![CAM01188.webp](src/Media/2026-11/CAM01188-01M8AK131MYS203NDXB3E0N6QN.webp)
![CAM01186.webp](src/Media/2026-11/CAM01186-01M8AK10XRWREWVKD1K3948XNG.webp)

## 10. Implementação — 26/11/2026

Implementação feita no workspace `D:/WorkspaceLocal/Minecraft Mods/merlins_inferno`.
O namespace real é `merlins_inferno`; a grafia foi padronizada para `monazite`, conforme esta tarefa.

- [x] Monazite Sand com gravidade, mineração por pá e textura Balanced aprovada (16×16 estática).
- [x] IDs e recursos provisórios de Blacksand/Vestra Sand removidos do mod.
- [x] Praias de Vestra com areia vanilla entre áreas rochosas; depósitos conectados só substituem areia vanilla em Vestra.
- [x] Config comum: `monaziteDepositAttempts` (padrão 4; 0 desativa) e `monaziteDepositSize` (máximo padrão 18).
- [x] Fornalha: 1 Monazite Sand → 1 Monazite, 200 ticks, 0,2 XP.
- [x] Crafting 3×3: 9 Monazite → 1 Monazite Block, sem receita inversa.
- [x] Sorteio único: 85% para 3 Monazite; 15% para 1 Rare Earth Element.
- [x] Silk Touch com picareta recupera o bloco; Fortune não altera o sorteio; ferramentas inadequadas não recebem loot.
- [x] TNT usa a mesma tabela, sem `explosion_decay` nem `survives_explosion` nos resultados do bloco mineral.
- [x] Monazite, bloco compactado e Rare Earth Element com recursos visuais próprios; itens e blocos na aba criativa, nomes PT/EN e desbloqueio das receitas.
- [x] Compilação Java e processamento de recursos aprovados.
- [x] Ordem das features validada nos 23 biomas usados pelo gerador do Evergarden, sem ciclos; gerador Python consistente com o JSON de Vestra.
- [x] GameTests preparados e compilados: exclusividade, distribuição, Fortune, Silk Touch, ferramentas erradas e explosão de TNT com decay habilitado.
- [ ] Executar GameTests com autorização explícita para iniciar servidor Minecraft.
- [ ] Validar depósitos em chunks novos de Vestra e aparência no jogo.
- [ ] Validar TNT/redstone, mineração e gravidade em singleplayer e servidor dedicado.

Os testes de jogo NÃO foram executados: o workspace exige autorização explícita antes de iniciar cliente, servidor ou GameTest server. A tarefa permanece pendente até essa validação.
Comércio, Trophy of Fae e Caixa de Pandora continuam fora desta implementação, conforme o escopo futuro.

Arquivos principais: `Config.java`, `worldgen/feature/MonaziteDepositFeature.java`, `gametest/MonaziteGameTests.java`, registros em `registry/`, recursos `monazite*` e `rare_earth_element*`.
Preview local: `output/monazite/chain_preview.png`.
