# Hyde — suporte a malhas: investigação e prova de conceito

> **Histórico técnico superado pela decisão artística posterior.** O usuário descartou malhas e geometria híbrida e escolheu cubos rotacionados e planos transparentes nativos. O adaptador e GeckoMesh não devem ser adotados. A [reconstrução atual](../model/03b/v3_native/README.md) não utiliza esta abordagem; o relatório abaixo preserva os resultados da prova autorizada.

Data: 12/12/2026. **Investigação e prova de conceito concluídas no runtime atual. GeckoMesh 1.1 original falhou; o protótipo híbrido por namespace funcionou. Nenhuma tecnologia permanente adotada.**

O usuário aprovou a anatomia conceitual v11, autorizou modelagem sem integração e, em seguida, pediu investigação de GeckoMesh, alternativas e geometria híbrida, com uma prova pequena dentro do Minecraft antes da decisão técnica.

## Versão real e alcance dos testes

`gradle.properties`, `build.gradle` e `neoforge.mods.toml` confirmam **Minecraft 1.21.1 / NeoForge 21.1.249 / Java 21 / GeckoLib 4.8.4**. Forge 1.20.1 foi solicitado como alvo de compatibilidade adicional, mas não é a plataforma deste checkout. Não houve downgrade, port do projeto ou teste de execução em Forge 1.20.1.

O pedido explícito de prova dentro do Minecraft autoriza esta execução limitada. O mod de teste e o init script estão em `tmp/hyde-mesh-poc`; os diretórios de jogo estão em `build/hyde-mesh-poc`. O `build.gradle` e os metadados de dependências permanentes não foram editados por esta investigação. As cinco linhas preexistentes de classpath de testes no diff do build foram preservadas.

## Opções examinadas

| Opção | Anatomia e formas | Animação | Dependências e manutenção | Isolamento |
|---|---|---|---|---|
| GeckoLib 4.8.4 nativo | Cubos rotacionados e planos; não constrói o `poly_mesh` lido pelo parser | Bones e controladores atuais | Nenhuma dependência nova, mas o primeiro bloqueio não preservou a anatomia desejada | Arquitetura atual |
| GeckoMesh 1.1 original | Acrescenta PolyMesh aos cubos do bone; permite híbrido | Transformação rígida pelo bone proprietário | Biblioteca MIT e plugin GeckoMeshy; usa mixins nas classes internas do GeckoLib | Hooks globais no parser e bake; falhou no cliente atual |
| Fábrica por namespace + camada local de membrana | Cubos, planos e malhas no mesmo modelo; superfície de membrana pode seguir duas âncoras | Mantém bones/controladores GeckoLib; deformação pequena calculada no renderer do teste | Sem biblioteca adicional; o projeto passa a manter conversão, validação, exportador e deformação localizada | API pública limitada a namespace novo, sem substituir a fábrica do Merlin’s Inferno |
| AzureLib atual | Malhas rígidas e malhas com pesos por vértice, além de cubos | Pipeline próprio; skinning linear até quatro influências por vértice | Nova biblioteca e APIs de animação/render; port do Hyde e adaptação de equipamentos, sem exigir migrar todas as entidades | Pode coexistir, mas a biblioteca traz mixins mais amplos; não testada em execução aqui |
| Renderer próprio/sidecar ou Fauna | Liberdade geométrica possível | Necessita integração própria de bones/material/deformação | Maior custo de exportação, renderer e manutenção; Fauna dos dragões não é drop-in GeckoLib | Pode ser restrito ao Hyde, mas exige mais arquitetura que a fábrica por namespace |

## GeckoMesh: código e falha observada

Fontes oficiais: [projeto](https://github.com/Bay4lly/geckomesh), [arquivo de mixin](https://github.com/Bay4lly/geckomesh/blob/main/common/src/main/java/io/bay4lly/geckomesh/mixin/MixinBakedModelFactoryBuiltin.java), [conversor](https://github.com/Bay4lly/geckomesh/blob/main/common/src/main/java/io/bay4lly/geckomesh/util/PolyMeshConverter.java), [arquivos publicados](https://www.curseforge.com/minecraft/mc-mods/geckomesh/files/all).

Inspecionado o commit `a4e7bb85fed67603358b5918c52521ee58ce010c`. O repositório inclui um JAR NeoForge 1.1 em `release-jars`, mesmo que ele não apareça na listagem de arquivos consultada no CurseForge. Foi esse binário que entrou temporariamente no teste, com SHA-256 `3b85e505b47861ac1682161e98c939339f83782e8b8ecf42c4ea849c25a110ca`.

O cliente atual falhou durante o carregamento com `InvalidInjectionException`: `MixinJsonUtil` tenta redirecionar uma chamada em `<clinit>` de `JsonUtil`, que não existe nessa forma no GeckoLib 4.8.4. O log real está em [poc/external/client-launch.log](poc/external/client-launch.log). Não se trata de falha anatômica ou de JSON do Hyde. Não foi substituído por um JAR alterado apresentado como versão oficial.

O bake acrescenta um `GeoCube` com os polígonos ao bone, mantendo seus cubos existentes. Triângulos viram quads degenerados e as normais são planas; a implementação inspecionada não usa pesos multibone por vértice e itera apenas quatro cantos de cada polígono, portanto n-gons devem ser triangulados antes. O conversor também escreve logs por face durante o bake.

A expressão comercial de custo zero não significa render gratuito: vértices/faces continuam sendo enviados a cada frame. O que ocorre no carregamento é a conversão da malha. Transparência, iluminação, quantidade de faces, animação e número de criaturas continuam relevantes.

Para Forge 1.20.1, o branch declara Forge 47.1.0 e usa GeckoLib Forge 4.8.3 no build da plataforma. Isso é evidência de intenção/alvo, não certificação de todas as versões GeckoLib 4. O problema observado no NeoForge 1.21.1 não deve ser automaticamente atribuído a Forge 1.20.1, nem a compatibilidade deste último presumida apenas pela faixa ampla anunciada.

## Alternativa por namespace

Os fontes locais de GeckoLib 4.8.4 expõem `GeckoLibUtil.addCustomBakedModelFactory(namespace, factory)`, que delega a seleção da fábrica por namespace de recurso. A prova registra somente `mesh_poc`; a fábrica de `merlins_inferno` continua sendo a padrão. Em eventual adoção, os recursos do Hyde poderiam usar namespace próprio, mantendo a entidade registrada como `merlins_inferno:hyde`.

O teste preserva o bake padrão e acrescenta somente a geometria de malha. Os arrays são achatados no arquivo de teste para passar pelo parser nativo dessa versão sem um redirect global. Uma exportação futura precisa automatizar essa normalização e validar índices, UV, winding, triângulos/quads e escala; não cabe ao artista corrigir JSON manualmente a cada edição.

Malha rígida por bone não resolve sozinha um tecido preso ao tronco e ao braço. A bancada executou uma membrana mínima de cinco vértices: borda interna fixa no flanco, ponta seguindo o bone animado e vértices intermediários com interpolação. As duas amostras registraram a mesma raiz, pontas em posições diferentes e erro zero nas âncoras calculadas. Essa é uma deformação localizada, não um simulador de tecido nem a membrana final do Hyde.

## Resultados executados dentro do Minecraft

Cliente real com servidor integrado, mundo plano novo, seed 42, diretório separado, duas entidades diagnósticas e um armor stand com Ebony. Capturas feitas pelo framebuffer do próprio Minecraft, sem render externo, composição ou retoque. Os clientes bem-sucedidos encerraram automaticamente após as capturas; o cliente com GeckoMesh original foi encerrado após a falha de carregamento.

| Execução | Resultado | Evidência |
|---|---|---|
| GeckoMesh NeoForge 1.1 original + GeckoLib 4.8.4 | Falha global de aplicação do mixin no carregamento | [Log](poc/external/client-launch.log) |
| Controle sem biblioteca/adaptador | As partes nativas aparecem; PolyMesh é ignorado. Quatro contêineres em ambos os objetos | [Captura](poc/baseline/frame-a.png), [JSON](poc/baseline/result.json), [log](poc/baseline/client-launch.log) |
| Fábrica restrita a `mesh_poc` + membrana local | Controle continua com quatro contêineres; híbrido tem seis. Bone de teste passa de seis para dezoito quads, sem perder seu cubo nativo | [Pose A](poc/scoped/frame-a.png), [pose B](poc/scoped/frame-b.png), [JSON](poc/scoped/result.json), [log](poc/scoped/client-launch.log) |

O bone articulado mudou de aproximadamente `+0,1598` para `−0,3196` rad em X entre as duas capturas do híbrido. O marcador filho acompanhou a hierarquia e a membrana de duas âncoras mudou de forma. A seleção de fábrica para `merlins_inferno` permaneceu igual à padrão nas duas execuções concluídas. A armadura Ebony existente apareceu nas cenas sem crash; sua imagem escura não é certificação de materiais, de todos os slots/modelos ou de equipamento futuro para o Hyde.

Foram verificadas automaticamente as contagens esperadas, animação com posições distintas, raízes fixas e pontas móveis. Resultado resumido: [comparison.json](poc/comparison.json). A primeira tentativa de câmera fixa apontava para fora da bancada; essas capturas foram substituídas por execuções corrigidas, com confirmação de submissão das entidades pelo renderer. Não foram usadas como evidência de sucesso visual.

### Medição pequena de CPU

Tempos em microssegundos, medidos dentro de `actuallyRender`, incluindo a submissão da membrana no modo restrito. Mediana / p95:

| Execução | Controle nativo | Objeto rotulado híbrido | Amostras por objeto |
|---|---:|---:|---:|
| Sem suporte a malhas | 33,4 / 60,4 | 15,0 / 32,5 (somente partes nativas visíveis) | 742 |
| Fábrica restrita + membrana de cinco vértices | 20,7 / 42,4 | 21,7 / 39,5 | 739 |

As diferenças entre controles mostram variação de cache, ordem de desenho e aquecimento. Esses números demonstram funcionamento da instrumentação, não uma comparação robusta de custo entre tecnologias. Não autorizam alegar custo zero, ganho de FPS ou orçamento do modelo final.

## AzureLib: alternativa real, mas outro pipeline

Inspecionados os branches oficiais [1.21.1](https://github.com/AzureDoom/AzureLib/tree/1.21.1), commit `cf405d9e0cb2d0c119be7e44d94dcd8687fafc05`, e [1.20](https://github.com/AzureDoom/AzureLib/tree/1.20), commit `0e9592c43e728bc5cfe79610ce1271282e72f037`. O segundo declara Minecraft 1.20.1/Forge 47.4.0/Java 17, versão de projeto 3.2.13; o primeiro declara Minecraft 1.21.1/NeoForge/Java 21, versão 3.2.11.

`AzBuiltinBakedModelFactory` constrói cubos, `GeoMesh` e `GeoSkinnedMesh`; `AzModelRenderer` calcula matrizes de juntas e posições deformadas a cada frame para o skinning. Há até quatro influências por vértice. Isso pode resolver melhor uma membrana com várias âncoras, mas tem custo proporcional à geometria e às influências e precisa de validação de pesos/pose de repouso.

Os tipos `AzBone`, `AzBakedModel`, renderer e controladores são diferentes dos atuais. A dependência não deve ser tratada como substituição direta dos imports GeckoLib do Hyde. O código NeoForge consultado também inclui hooks de entidades, itens, hitboxes, interação e render de armadura. Não se conclui que isso cause conflito, mas o alcance é maior que uma fábrica limitada a um namespace. Não foi instalado ou executado AzureLib nesta prova.

## Armaduras e equipamentos

Separar três questões: renderizar a armadura Ebony existente sem regressão; fazer um acessório filho acompanhar um bone animado; ajustar equipamento específico à futura anatomia do Hyde. A bancada cobre as duas primeiras como verificação pequena. Não prova encaixe, clipping ou deformação de uma armadura de Hyde ainda inexistente.

O projeto possui `GeoArmorRenderer` e camadas `ItemArmorGeoLayer`; algumas dependem dos cubos/dimensões dos bones, outras usam pivôs. Um contêiner artificial de malha de tamanho `1,1,1` não deve ser usado como dimensão anatômica de equipamento. Equipamentos próprios do Hyde deverão usar âncoras e medidas explícitas e manter revisão artística separada.

## Desempenho e manutenção

Conversão rígida é paga no carregamento/reload; render e animação continuam por frame. Manter malhas sem polígonos invisíveis internos, UV coerente, poucos bones funcionais e planos apenas onde ajudam a silhueta. Cubos úteis continuam cubos; não há motivo para converter o modelo todo em malha ou adotar um teto arbitrário.

A bancada mede apenas tempo de CPU dentro da submissão do renderer de duas entidades diagnósticas. Isso não é benchmark de GPU, FPS garantido, comparação entre máquinas, grande população de Hydes, shaders ou modpack completo. A implementação experimental da membrana ainda aloca objetos por quadro; uma versão de produção deve reutilizar buffers e ser medida com o modelo real.

Antes de adoção permanente: contrato de exportação, faixa exata de GeckoLib, testes de reload/UV/espelhamento/alpha/normais, render de olhos emissivos, clipping de equipamentos e perfil com múltiplas criaturas. Esses trabalhos não devem ser escondidos como se a primeira imagem no Minecraft resolvesse toda a produção.

## Proposta de decisão

**Recomendo geometria híbrida para o Hyde, com fábrica restrita a um namespace exclusivo e deformação localizada do patágio.** Preservar cubos onde resolvem a forma, usar malhas de poucos polígonos nas transições/crânio/patas e membranas com âncoras explícitas nos membros dianteiros e flancos. Essa rota demonstrou compatibilidade de runtime no checkout atual sem biblioteca adicional, sem mixins globais e sem mudar os outros renderers. Ainda exige manter um pequeno adaptador e exportador próprios; não é custo de manutenção zero.

Não recomendo instalar o GeckoMesh 1.1 original neste checkout. Corrigir/portar sua injeção seria outra opção, mas precisaria de nova rodada de compatibilidade e continuaria ampliando o alcance dos hooks. AzureLib é a alternativa mais completa para skinning genérico; recomendaria avaliá-la em outra prova específica se a membrana precisar de pesos mais complexos do que a deformação localizada consegue representar. Sua capacidade foi verificada em código, não em execução neste projeto.

A adoção permanece pendente de decisão do usuário. O modelo artístico final está suspenso até fechar esta etapa; a anatomia v11 continua aprovada e não será sacrificada pelo bloqueio cuboide inicial.

O [código reproduzível da prova](poc/source/README.md) está preservado junto dos recursos. A resolução do classpath normal, **sem o init script**, confirmou GeckoLib 4.8.4 e ausência de GeckoMesh/AzureLib: [log](poc/permanent-runtime-dependencies.log). O proxy da entidade, gameplay e dependências permanentes continuam preservados.
