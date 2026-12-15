# Hyde · individualidade (personalidade e traits)

15/12/2026 · [Hyde](../README.md) · [Ecologia selvagem](../ecology/README.md)

Cada Hyde tem uma **pelagem**, **uma personalidade**, **um ou dois traits**, um estágio de amizade e atributos próprios. A constituição (Build: Patas Leves, Potente, Equilibrado) foi descontinuada e virou trait. A investida continua sendo a única habilidade ativa: traits mudam números, nunca acrescentam habilidades.

## Arquitetura

| Peça | Papel |
|---|---|
| `entity/creature/individuality/CreatureStat` | Os 17 números que um trait pode tocar, cada um com o limite que nenhuma combinação ultrapassa. |
| `Trait`, `CreatureTraits` | Trait = id estável, positivo ou negativo, especialidade, espécies, efeitos. Registro único com catálogo, incompatibilidades e saneamento. |
| `Personality` | Os cinco perfis de comportamento autônomo e seus números. |
| `StatSheet` | Soma os efeitos, aplica os limites e diz de onde vem cada parte (base, trait, final). |
| `Individuality` | Personalidade + traits; NBT versionado (`Individuality`, versão 1) e forma compacta para o cliente. |
| `IndividualityWeights` + `data/<ns>/creature_individuality/<espécie>.json` | Pesos e chances do sorteio, recarregáveis com `/reload`. |
| `entity/hyde/HydeTuning` | Os números do Hyde já com os traits: corrida, fôlego, custos, recuperação, controle, salto, aderência, cura. |

Os pacotes de individualidade não conhecem o Hyde: a espécie é uma string (`hyde`), e um trait pode ser restrito a espécies (Firme é só do Hyde). As Wyverns usarão o mesmo registro com os próprios traits e um `wyvern.json`, sem outra camada de abstração.

### Onde cada efeito entra

- **Atributos nativos**, com um único modificador transitório `merlins_inferno:individuality` por atributo: vida máxima (`ADD_MULTIPLIED_BASE`), dano de mordida, resistência a repulsão e resistência de armadura (`ADD_VALUE`). Transitório de propósito: nunca é salvo, então uma carga só pode recolocar uma cópia.
- **Física própria** (`HydeLocomotion`): velocidade de corrida, aceleração, frenagem, giro, retenção de momentum no drift e no deslize, altura do salto e da investida.
- **Fôlego** (`HydeEffort`): capacidade, custo de corrida, salto, nado e planagem, escalada, investida e recuperação. Custos fracionários (−10%, +12%) acumulam o resto entre ticks, sem arredondar para zero.
- **Aderência**: em chão ruim (gelo, lama, Quicksilt), Firme perde 25% menos tração. Chão bom não melhora.
- **Cura**: Resiliente cura 10% a mais de comida e poções. Não existe regeneração natural, e nenhuma foi criada.
- **Movement Speed** não é usado por traits.

## Personalidades

Afetam só decisões autônomas. Nenhuma desobedece ao dono, ignora Ficar ou Seguir, ataca aliados, tira o controle da montaria ou torna o Hyde inutilizável. A amizade não apaga a personalidade.

| | Alerta (blocos) | Aviso (ticks) | Esquivas na doma | Janela da doma | Recua abaixo de | Perseguição | Volta à calma |
|---|---|---|---|---|---|---|---|
| Ousado | 13 | 12 | 4 | 400 | 15% | ×1,25 | 100 |
| Calmo | 8 | 26 | 3 | 600 | 25% | ×0,8 | 40 |
| Agressivo | 12 | 6 | 5 | 400 | 20% | ×1,5 | 100 |
| Cauteloso | 11 | 22 | 3 | 400 | 40% | ×0,7 | 160 |
| Curioso | 10 | 16 | 3 | 400 | 25% | ×1,0 | 80 |

- **Ousado**: territorial, caça Templários, entra nas brigas da matilha.
- **Calmo**: percebe tarde, avisa muito antes de atacar, desiste cedo, fica mais tempo parado; não se oferece para brigas da matilha. A doma tem janela maior.
- **Agressivo**: territorial, aviso curto, recupera a mordida em 16 ticks (base 20); selvagem, caça monstros hostis dentro do território.
- **Cauteloso**: se assusta e cancela o desafio quando um jogador corre a menos de 8 blocos; recua quando alguém chega a menos de 7; só entra na briga da matilha com metade da vida ou mais; não caça Templários.
- **Curioso**: vaga mais longe e descansa menos (×1,5), vai olhar itens no chão e criaturas inofensivas dentro da área de vagar, explora marcos a 96 blocos (base 128) e se aproxima de jogadores parados ao longe.

Como companheiro, a personalidade só muda o alcance de perseguição fora de Ficar (12 blocos × 0,85 a 1,25), a recuperação da mordida e a disposição de ajudar a matilha. Em Ficar, só reage ao que chega a menos de 2,5 blocos, qualquer que seja a personalidade.

## Traits

| Trait | Efeito | Especialidade |
|---|---|---|
| Atlético | +5% velocidade de corrida, −10% fôlego de locomoção | mobilidade |
| Robusto | +15% vida máxima, +10% resistência a repulsão | sobrevivência |
| Incansável | +15% fôlego máximo | resistência |
| Poderoso | +12% dano | combate |
| Explosivo | +12% aceleração, +10% altura do salto | explosão |
| Ágil | +15% giro, +15% retenção de momentum | agilidade |
| Implacável | −15% fôlego da investida | investida |
| Resiliente | +2 resistência de armadura, +10% cura | resistência física |
| Firme | −15% fôlego de escalada, +25% aderência em chão ruim | verticalidade |
| Segundo Fôlego | +20% recuperação | recuperação |
| Frágil | −10% vida máxima | negativo |
| Lerdo | −12% aceleração | negativo |
| Esbaforido | +12% fôlego de locomoção | negativo |
| Fraco | −10% dano | negativo |
| Desajeitado | −15% retenção de momentum | negativo |
| Inquieto | −15% recuperação | negativo |

"Fôlego de locomoção" cobre corrida, salto, nado e planagem. O dano vale para a mordida e para o impacto da investida. O custo de fôlego da investida (inicial e por segundo) só muda com Implacável.

### Limites (StatSheet)

Nenhuma combinação passa destes valores: velocidade de corrida 0,95 a 1,06; dano 0,85 a 1,15; custo da investida 0,8 a 1,2; vida, cura, repulsão e fôlego máximo 0,8 a 1,25; recuperação 0,75 a 1,3; salto 0,9 a 1,12; retenção 0,8 a 1,2; aderência 0,8 a 1,3; resistência de armadura −4 a +4. A diferença de velocidade máxima entre Hydes fica em 5%, por causa do multiplayer. Investida e esforço com fôlego zerado continuam cobrando vida.

### Incompatibilidades

Robusto/Frágil, Atlético/Esbaforido, Poderoso/Fraco, Explosivo/Lerdo, Ágil/Desajeitado, Segundo Fôlego/Inquieto. Ficam no registro (`CreatureTraits`). Sorteio, carga, comando e migração passam pelo mesmo saneamento: sem duplicatas, sem pares proibidos, no máximo dois, só traits da espécie.

## Distribuição

`data/merlins_inferno/creature_individuality/hyde.json`:

- uma personalidade, pesos iguais (10 cada);
- o primeiro trait é sempre positivo, pesos iguais;
- segundo trait com chance de 40%; esse segundo é negativo com chance de 35%.

Resultado esperado: 60% com um trait, 26% com dois positivos, 14% com um positivo e um negativo. Nenhum Hyde é só negativo. A pelagem não influencia nada. Peso 0 tira um trait ou personalidade do sorteio.

O sorteio acontece uma vez, na criação da entidade (spawn natural, toca, nascimento, ovo, `/summon`). Carregar nunca sorteia de novo.

## Persistência e migração

- Salvo em `Individuality { Version, Personality, Traits[] }`. Doma, crescimento, descarga de chunk, reinício, troca de dimensão, Soul Vessel e troca de dono preservam tudo, porque todos passam pelo NBT da entidade.
- Ao trocar os traits (comando), ao carregar e ao migrar, vida e fôlego mantêm a **proporção** que tinham. O fôlego salvo grava a capacidade junto (`Capacity`) para isso.
- Saves antigos, sem `Individuality`, migram uma vez, sem sorteio:
  - Patas Leves → **Atlético**; Potente (o que gastava menos na investida) → **Implacável**; Equilibrado ou sem constituição → **Incansável**;
  - temperamento: Calm → Calmo, Bold → Ousado, Wary → **Cauteloso**; sem temperamento salvo, o mesmo cálculo antigo pelo UUID;
  - a constituição de origem fica em `Individuality.MigratedFrom`.
- Uma tag parcial de comando (sem `HydeEffort`) mantém os traits sorteados e aplica só o temperamento que nomear, então `{HydeTemper:"CALM"}` ainda funciona.
- Por segurança de downgrade, `HydeTemper` continua sendo gravado com o nome antigo.

## Creature Profile e Soul Vessel

- A seção de constituição virou **Traits**: ícone, nome (dourado para positivo, ferrugem para negativo), especialidade; ao passar o mouse, descrição e os números exatos.
- A página de atributos mostra condição (vida, cura, armadura, resistência, repulsão, mordida, investida, fôlego, recuperação) e movimento (corrida, aceleração, giro, momentum, aderência, salto, fôlego de corrida, escalada e investida). Valores alterados por trait aparecem em dourado ou ferrugem; o rodapé mostra **Base · Trait ±% · Outros · Final**, lido da implementação real (`StatSheet`, `HydeTuning` e atributos).
- A personalidade mostra nome traduzido e descrição curta.
- O tooltip do Soul Vessel lista personalidade e traits.
- Ícones dos traits: `textures/gui/creature_profile/traits/<id>.png`, 16×16, glifo claro com contorno escuro (primeira versão).

## Ferramentas de desenvolvimento

- `/hyde individuality` mostra o Hyde montado (ou o mais próximo em 8 blocos): personalidade, traits, números alterados, corrida, vida, fôlego, salto e investida.
- `/hyde individuality set <personalidade> [trait] [trait]` define uma combinação; sem traits, serve de referência para comparação.
- `/hyde individuality reroll` sorteia de novo com os pesos atuais.

## Genética (preparação)

Ids estáveis em minúsculas, uma lista ordenada e versionada, traits por espécie e incompatibilidade centralizada: herdar será escolher ids dos pais e passar por `CreatureTraits.sanitize`. Reprodução não foi implementada.

## Limitações conhecidas

- **Frenagem** existe como número mas nenhum trait a usa.
- **Resiliente** só melhora cura de comida e poções, porque não existe regeneração natural.
- O Cauteloso deixou de caçar Templários; Ousado, Agressivo e Curioso caçam.
- Os ícones são a primeira versão e podem ser refeitos.
- A personalidade das Wyverns, quando existirem, precisa dos próprios números; `Personality` hoje tem os números do Hyde.

## Testes

- **Unitários** (`HydeIndividualityTest`, 15 testes): catálogo e espécies; incompatibilidades e saneamento; distribuição em 40 mil sorteios (segundo trait ≈ 40%, negativo ≈ 14%, personalidades ≈ 20%, primeiro trait nunca negativo); peso zero; ida e volta de NBT e da forma compacta; temperamentos antigos; proporção do fôlego migrado; limites em todas as combinações de dois traits; dreno de corrida (Atlético 900 ticks, base 1000, Esbaforido 1120); recuperação; escalada; investida; dívida de vida mantida; aceleração sem mudar a velocidade final; momentum no drift; giro; altura do salto; aderência; aceleração da investida.
- Os testes existentes de jogabilidade, locomoção e estrada foram migrados da constituição para traits. Todos os 118 testes de `entity.hyde` passam.
- **GameTests** (`HydeIndividualityGameTests`, 8 testes, mais uma verificação no teste do Soul Vessel): modificadores nativos aplicados uma vez e sem duplicar após duas recargas; troca de traits sem deixar resto; vida e fôlego mantêm a proporção; Incansável e Resiliente no Hyde vivo; migração das três constituições e temperamentos, sem novo sorteio; troca de dono; arrancada montada Explosivo/base/Lerdo; custo real da investida com Implacável; Curioso em Ficar não sai do lugar perto de um item. `HydeArmorGameTests` agora fixa um Hyde sem traits, porque compara números exatos de vida e armadura.

```powershell
.\gradlew.bat test --tests '*entity.hyde.*' --offline
```
