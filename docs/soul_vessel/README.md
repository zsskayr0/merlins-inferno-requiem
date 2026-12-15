# Soul Vessel

Relicário reutilizável que guarda **uma** criatura domesticada e a traz de volta. Plataforma do projeto: NeoForge 1.21.1.

## Uso

| Ação | Resultado |
| --- | --- |
| Clique direito (vazio) numa criatura sua | Recolhe |
| Clique direito (ocupado) numa superfície, ou em lava | Materializa |
| Shift + clique direito no ar (ocupado) | Ficha somente leitura no chat |

- Sem durabilidade, custo ou cooldown relevante (10 ticks só para um clique não valer por dois).
- Só o dono recolhe e só o dono solta. O item não transfere propriedade.
- Recusa: criatura selvagem, de outro jogador, morrendo, com passageiro, ou ferida por uma criatura nos últimos 3 s (`AGITATED`).
- Quem estava de coleira devolve a coleira antes de entrar.
- Tooltip: nome, raça e espécie ("Carmite Hyde"), vida e stamina (com os ícones de coração e raio do HUD), na fonte padrão.
- O item ocupado não queima, não explode, não some no chão e não cai no void.
- Aparência: um olho em moldura preta e prata. Apagado quando vazio, animado quando ocupado. A cor é da espécie (Hyde vermelho; Wyvern verde quando existir), nunca do fenótipo.
- Materialização: procura no bloco mirado e nos vizinhos um ponto onde o corpo inteiro caiba, com apoio embaixo, sem líquido e sem parede entre a mira e o corpo.

### Receita (proposta)

```
 . L .      L = Monster Leather
 G C G      G = lingote de ouro
 . G .      C = Soul Lava Crystal
```

O Soul Lava Crystal coloca o item no Círculo 2 (Oblivion), a mesma etapa em que o primeiro Hyde é obtido, sem travar em nenhuma rota.

## Arquitetura

Pacote `vessel`:

| Classe | Papel |
| --- | --- |
| `VesselLedger` | Autoridade persistente. Só NBT e arquivos; testável sem jogo. |
| `CreatureVessels` | Recolher e materializar, no servidor. |
| `VesselEvents` | Clique na criatura, entrada de entidades no mundo, morte, saves. |
| `VesselCreature` | Contrato de espécie (Hyde hoje, Wyverns depois). |
| `SoulContents` | Componente do item: referência ao registro e dados de tooltip. |
| `VesselEffects`, `VesselCommands` | Efeitos visuais/sonoros e ferramentas de operador. |

O item **não** carrega a criatura. Os dados ficam em `<mundo>/data/merlins_inferno_soul_vessels/<uuid>.dat`, um arquivo por criatura. Copiar o item copia só a referência.

O que entra no registro é o `saveAsPassenger` completo da entidade, sem lista de campos: UUID, nome, atributos, efeitos, equipamento, inventário, dados persistentes, anexos do NeoForge e tudo que o mod vier a salvar. Atualização de versão do Minecraft passa pelo DataFixer. A materialização reconstrói a mesma criatura, com o mesmo UUID.

Descartados (transitórios): alvo, caminho, inputs, ataque em andamento, planagem, escalada, velocidade, queda, fogo, congelamento, falta de ar. No Hyde também o centro de Wander e o marco de exploração, para que um transporte não conte como viagem.

Vida, stamina, fadiga, idade, amizade e recargas ficam como estavam: os contadores do Hyde só andam com a entidade no mundo.

## Contra duplicação e perda

Dois tokens:

- **Ticket** (no item): abre o registro uma única vez. Cópias do item viram "eco" e esvaziam.
- **Selo** (na criatura, `merlins_inferno:soul_seal`): sobe a cada materialização. Uma cópia antiga que reapareça de um chunk é reconhecida e não entra.

Ordem das operações:

1. **Recolher:** grava e relê o registro em disco; só então preenche o item e remove a entidade. Se a gravação falha, nada muda.
2. **Soltar:** reconstrói e valida a entidade, acha espaço, adiciona ao mundo, grava o registro; só então esvazia o item. Se a gravação falha, a entidade é retirada no mesmo tick.

A gravação é: arquivo temporário, `fsync`, releitura, cópia do anterior para `.bak`, troca atômica.

Cada mudança fica **não confirmada** até o nível ser salvo duas vezes ou o servidor fechar normalmente. Se o servidor cair antes, o mundo pode voltar a como era antes da mudança, e a regra é: **o que os chunks mostrarem vale**, recebendo um selo acima de todos. Se nenhum chunk tiver a criatura e o jogador ainda tiver o item ocupado, ele abre de novo.

### Garantias

- Uma criatura não sai de dois itens, nem fica no item e no mundo ao mesmo tempo.
- Toda falha conhecida deixa os dados em algum lugar recuperável; nenhum registro é apagado.
- Todas as operações são do servidor e terminam no mesmo tick, então desconexão não as interrompe no meio.

### Limitações

O Minecraft não grava entidade, inventário e registro de forma atômica. Sobram estes casos:

| Situação | O que acontece | Recuperação |
| --- | --- | --- |
| Queda depois de o chunk salvar a remoção, mas antes de o jogador salvar | Item vazio, criatura só no registro | `recover <uuid>` |
| Queda depois de o jogador salvar o item vazio, mas antes de o chunk salvar a criatura solta | Criatura só no registro | `recover <uuid> true` |
| Item apagado (`/clear`, outro mod) | Criatura só no registro | `recover <uuid>` |
| Registro e `.bak` ilegíveis | O item não abre; arquivos intocados | Restaurar a pasta de um backup |
| Queda qualquer | Vida, stamina etc. podem voltar ao último autosave | Igual ao Minecraft normal |

Outros pontos:

- A criatura soltada por um backup do registro é o estado do último recolhimento.
- A entidade só mantém o que ela mesma salva: voltar a uma versão antiga do mod e soltar descarta campos que só a versão nova entende, como aconteceria ao carregar um chunk.
- A "dívida de vida" do esforço além do zero é transitória e se perde ao recolher (no máximo um segundo de dano).
- Proteções de terreno são respeitadas pelo que o jogo expõe (`mayInteract`, `mayUseItemAt`, evento de uso do item e entrada da entidade).

## Recuperação (operador)

| Comando | Faz |
| --- | --- |
| `/soulvessel list` | Todos os registros: estado, selo, espécie, dono, último local |
| `/soulvessel check` | Só os problemáticos: ilegíveis, perdidos numa queda, guardados e presentes no mundo |
| `/soulvessel recover <uuid>` | Entrega ao dono (online) um item novo para uma criatura guardada |
| `/soulvessel recover <uuid> true` | Também para criatura solta ou morta: volta ao último estado guardado e a outra cópia é descartada quando carregar |

Os arquivos `.bak` e `.corrupt` da pasta ficam para inspeção manual.

## Nova espécie (Wyverns)

1. A entidade implementa `VesselCreature` e é domesticável (`OwnableEntity`). Implementar `MountVitals` preenche a stamina no tooltip.
2. Sobrescreva o que for da espécie: `vesselRefusal`, `beforeVesselStore`, `afterVesselRelease`, `vesselVariant`, `vesselSurface`, `vesselProfile`.
3. Qualquer dado em **tempo absoluto** (timestamps) precisa ser deslocado em `afterVesselRelease(storedTicks)`, senão crescimento ou reprodução "andam" dentro do item.

Entidades vanilla e de outros mods não são aceitas.

A tela Creature Profile substituirá a ficha no chat (`SoulVesselItem.showProfile`); ela lê só o componente do item e não comanda nem abre inventário.

## Testes

Registro persistente (sem jogo):

```powershell
./gradlew test --tests "dev.zsskayr.merlins_inferno.vessel.*"
```

No mundo: `gametest/SoulVesselGameTests` cobre ciclos com os três fenótipos, recusas, cópia do item, falta de espaço e o clique que não monta.

Roteiro manual:

1. Recolher e soltar um Hyde ferido e cansado; conferir vida, stamina, vínculo, nome e proteção.
2. Levar Overworld → Oblivion → Elysium.
3. Salvar, fechar e reabrir com o item ocupado; soltar.
4. Soltar em corredor baixo, sobre lava e sobre água.
5. Dois jogadores: o segundo tenta recolher e soltar.
6. Encerrar o processo do servidor logo após recolher e logo após soltar; reabrir e rodar `/soulvessel check`.
7. Jogar o item ocupado em lava e no void.
