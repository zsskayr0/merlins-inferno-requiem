# Hyde v11 — transposição anatômica para 3D

> **Plano corporal suspenso:** a geometria apresentada foi rejeitada. O escopo vigente é exclusivamente o [estudo da cabeça](../04_head/README.md), sem continuação do corpo até aprovação facial. As relações abaixo preservam o planejamento anterior e não aprovam sua execução.

Conceito v11 aprovado pelo usuário em 12/12/2026. Modelagem autorizada, sem integração à entidade e sem textura final. Após a [investigação e prova de conceito](../../technology/mesh-feasibility.md), o usuário rejeitou a aparência híbrida e determinou uma reconstrução por cubos rotacionados e planos transparentes, sem conversão da malha anterior. O [candidato nativo atual](v3_native/README.md) usa textura preliminar expressamente autorizada. Nem o bloqueio inicial nem a malha híbrida são entregas aprovadas.

## Relações que devem sobreviver ao formato

Escala de estudo: 16 unidades por bloco e referência de jogador de 28,8 unidades. O porte real e o assento ainda não alteram hitbox ou montagem.

| Região | Construção pretendida | Critério visual |
|---|---|---|
| Tórax | Cernelha mais alta que o quadril, peito profundo, seção anterior larga | Força ursina sem ombreiras |
| Abdômen | Seção menor em altura e largura que o tórax | Cintura perceptível e continuidade até a pelve |
| Quadril | Compacto, com coxas dobradas à frente do jarrete | Impulsão sem pernas retangulares |
| Pescoço | Seção oblíqua entre cernelha e crânio | Sem colar de pelo ou cabeça encaixada num tubo |
| Cabeça | Crânio largo, ponte nasal convergente e mandíbula forte | Warg/urso, sem focinho suíno, chifres ou máscara de armadura |
| Dentição | Arcadas superior e inferior com dentes de comprimentos selecionados | Boca nunca completamente selada em repouso |
| Orelhas | Pavilhão fino, comprido e recuado | Silhueta superior da v11 sem chifres |
| Patas | Palma ampla, dedos separados, garras retas/angulosas | Sem cascos, luvas ou pés simplesmente encaixados |
| Cauda | Seções progressivamente menores com descida e retorno da ponta | Longa, mamífera e contínua |
| Patágio | Superfícies amplas dianteiro–flanco, borda livre curva | Nenhum vínculo com quadril, coxa, tornozelo ou pata traseira |

## Referências aplicadas

Mudanças de seção do Rabid Dog; orientação dos planos faciais do Giant Rat; hierarquia entre massas centrais e extremidades articuladas do Scourge Beast; continuidade cervical e transição de membros do Book of Dragons. Os chifres do Flesh Golem/Behemoth não pertencem à direção atual. Nenhuma parte ou textura de terceiros será incorporada.

## Material e apresentação

Prévias neutras e com atlas preliminar para avaliar pelo, pele, dentes e olhos. O focinho pertence à textura do bloco craniano. As arcadas inspiradas no Scourge Beast usam blocos separados de espessura zero, ligeiramente afastados da boca, com UV própria. Sem textura final, ruído procedural ou emissivo de runtime. Prever frontal, lateral, traseira, três quartos, cabeça, escala, corrida e planagem aberta. Abertura estática de estudo não é rig final ou simulação aerodinâmica.

## Formato verificado

Blockbench instalado: 5.2.4. O código local de GeckoLib 4.8.4 lê o campo `poly_mesh` na estrutura de entrada, mas `BakedModelFactory.Builtin.constructBone` constrói a geometria percorrendo `bone.cubes()`; não há consumidor de `polyMesh()` nos fontes locais. Portanto, um `.bbmodel` de malhas não deve ser apresentado como export GeckoLib funcional no projeto atual.

Não foram abertos Blockbench ou Minecraft. A preferência local não autoriza automação de interface por uma simples solicitação de trabalho no aplicativo; os arquivos são produzidos e inspecionados por ferramentas de repositório.
