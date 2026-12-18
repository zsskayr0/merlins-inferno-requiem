# Armaduras do Hyde

Duas armaduras de conjunto completo: `demonblood_hyde_armor` e `ebony_hyde_armor`. Vão no slot `BODY` do Hyde, não têm
durabilidade nem encantamento, só o Hyde aceita, e a sela é independente.

## Onde mexer

| O quê | Arquivo |
|---|---|
| Valores defensivos | `item/CreatureArmor.java` (única fonte; o tooltip lê do ItemStack) |
| Item e tooltip | `item/CreatureArmorItem.java` |
| Equipar, desequipar, drop | `entity/HydeEntity.java` (`isBodyArmorItem`, `mobInteract`, `dropEquipment`) |
| Camada visual | `client/CreatureArmorLayer.java` |

Os modificadores são os nativos do vanilla (componente `attribute_modifiers` no slot `BODY`): entram no tick seguinte ao
equipar, saem ao desequipar, não são salvos na entidade e voltam a partir do ItemStack ao carregar.

Para a Creature Profile: o slot é o `BODY` (`getBodyArmorItem` / `setBodyArmorItem`), a regra de aceitação é
`isBodyArmorItem`, e Hyde jovem não equipa. Uma Wyvern reaproveita tudo com uma nova linha em `CreatureArmor`, o
`isBodyArmorItem` dela e a camada no renderer.

## Balanceamento

Somados ao couro do Hyde (130 de vida, Armor 12, Toughness 6, Knockback Resistance 60%):

| | Sem armadura | Demonblood | Ebony |
|---|---|---|---|
| Armor / Toughness / KB | 12 / 6 / 60% | 20 / 8 / 60% | 24 / 10 / 70% |
| Redução num golpe de 15 (Andras, Dullahan) | 31% | 56% | 80% |
| Redução num golpe de 30 (Cain) | 14% | 32% | 69% |

Foram mantidos os valores sugeridos. Ficam abaixo do conjunto equivalente no jogador (Demonblood 22/12, Ebony no teto de
30/20). O ponto a observar em jogo é o Ebony contra golpes médios: ele bate no teto de 80% do vanilla.

## Contrato artístico

Caminhos relativos a `assets/merlins_inferno/`. `<m>` é `demonblood` ou `ebony`. Substituir os arquivos basta; `F3+T`
recarrega.

| Arquivo | Obrigatório | Especificação |
|---|---|---|
| `textures/item/<m>_hyde_armor.png` | sim | ícone 16×16 |
| `textures/entity/hyde/equipment/armor/<m>.png` | sim | 256×128, mesmo UV de `geo/hyde.geo.json` |
| `textures/entity/hyde/equipment/armor/<m>_glowmask.png` | não | 256×128, só os pixels acesos |
| `geo/hyde_armor/<m>.geo.json` | não | geometria extra, formato GeckoLib |
| `geometry/hyde_armor/<m>.json` | não | placas facetadas, em coordenadas de repouso e agrupadas pelo nome do osso |
| `textures/entity/hyde/equipment/armor/<m>_geometry.png` | com geometria extra | atlas próprio, do tamanho declarado no modelo |

- **Transparência:** alpha 0 ou 255. O render é cutout, meio-tom não funciona.
- **Renderização:** a sela e as placas facetadas usam o passe dos ossos já animados. Os overlays, o emissivo e os cubos
  complementares usam os passes de camada. O teste de profundidade compõe as peças independentes.
- **Fenótipos:** uma única arte para Basalt, Quartz e Carmite. Não assar a armadura na pelagem.
- **Olhos:** deixar transparente a região dos olhos no overlay.

### Limite do overlay

O atlas do Hyde reaproveita UV: 417 faces usam 40 retângulos, e várias regiões do tronco também aparecem em pernas,
pescoço, cabeça ou cauda. Pintar uma delas no overlay pinta todas as cópias. O overlay serve para detalhes que aceitam
repetição. Os overlays finais usam somente ilhas exclusivas do tronco para a fixação. As placas usam atlas próprio.

### Geometria extra

Copie para o novo geo os ossos do rig que forem usados, com os mesmos nomes, pivôs, rotações iniciais e hierarquia, sem os
cubos da pelagem, e acrescente os cubos da armadura dentro deles. A camada copia a pose de cada osso pelo nome. O rig já
tem `armor_anchor` sob `body`. As placas facetadas usam o mesmo atlas dos cubos e seguem os ossos pelo campo `bone`.
Os projetos editáveis e os renders ficam em `docs/hyde/model/13_armor`.

## Obtenção

- **Demonblood (Círculo 1):** mesa de trabalho, 5 barras de Demonblood e 1 Monster Leather (`recipe/demonblood_hyde_armor.json`).

  ```text
  B . .
  B C B
  B . B
  ```

- **Ebony (Círculo 2):** mesa de ferraria com Withered Bone de molde, a Demonblood Hyde Armor de base e um Bloco de Ebony
  (`recipe/ebony_hyde_armor.json`). Nome e componentes passam para a nova peça.
- **Só demoníacas:** as rotas Divina e Mundana não ganham equivalentes. A próxima peça é a de Zeremythium (Círculo 3), quando o material entrar no mod.

## Decisões que mudam o comportamento anterior

- O Hyde deixou de aceitar armadura de cavalo de ferro e couro, e a penalidade de 6% do ferro saiu. Uma que já esteja
  equipada continua lá e sai pelo slot do perfil.
- A armadura entra e sai livremente pelo slot Armor do perfil, sem tesoura. A tesoura na mão continua tirando-a pelo clique no Hyde.
- `client/CreatureProfileScreen.java` ainda mostra o aviso da penalidade do ferro (só aparece num Hyde antigo com ferro).
- Na morte a armadura volta sempre, mesmo com `doMobLoot` desligado, salvo item com Maldição do Desaparecimento.

## Testes

- Unitários: `HydeArmorAssetsTest` (contrato dos assets).
- GameTests: `HydeArmorGameTests` (troca sem acúmulo, compatibilidade, dano real, recarga, morte), e os de `HydeGameTests`
  e `SoulVesselGameTests` passaram a usar as novas armaduras.
