# Hyde — integração corporal, patas e pelagem, estudo 03

**Corpo para revisão; cabeça, proporções gerais e distribuição principal de massa preservadas.** Esta versão responde ao refinamento dos ombros, patas/garras, cauda, patágio e pelagem. A [v11](../../../concept/03a/hyde-concept-v11-basalt-organic.png) continua sendo a autoridade anatômica. Nenhuma integração ao Hyde normal.

[Modelo editável em repouso](hyde_full_rest.bbmodel) · [Planagem editável](hyde_full_glide.bbmodel) · [Corrida estática](hyde_full_run.bbmodel) · [Pacote completo](hyde_corpo_estudo_03.zip)

[Prévia](preview.png) · [Prancha texturizada](prancha_preliminary.png) · [Prancha neutra](prancha_neutral.png) · [Comparação com a base anterior](comparacao_corporal.png)

## Decisões artísticas

| Região | Alteração |
|---|---|
| Ombros | O braço superior foi deslocado para dentro e para frente, com menor rotação lateral. A raiz fica inserida no tórax; desaparece parte da projeção que parecia uma placa aplicada. Cores próximas e mechas atravessam visualmente a região, em vez de contornar o volume com um destaque claro. |
| Patas | Palmas mais baixas, alongadas e inclinadas recebem o punho sem uma borda alta de bota. Sulcos agrupam quatro dedos mamíferos; a pelagem dorsal afunila em direção à pele dos dedos. Não há cubo para cada falange. |
| Garras | Quatro silhuetas angulosas por pata, com comprimentos diferentes e tom de queratina mais legível. O plano principal foi inclinado, criando queda da raiz à ponta; o perfil complementar dá leitura lateral. Não são cascos nem lâminas metálicas. |
| Cauda | Os quatro volumes e suas posições foram preservados. Quatro planos adicionais, distribuídos entre dois segmentos, complementam o recorte da ponta já existente. Envelopes afunilados e complementares suavizam as junções nas vistas lateral e superior, sem adicionar volumes sólidos. |
| Patágio | Superfície opaca estimada da textura aplicada passou de 748,88 para 1103,54 unidades², **+47,4%**, somando os dois lados. Aumentou sobretudo a corda posterior e, moderadamente, a largura. As âncoras continuam exclusivamente anteriores/flancos; os posteriores permanecem livres. Os planos recolhidos ficam inteiramente dentro do envelope torácico/abdominal. |
| Pelagem e transições | Blocos grandes de contraste foram substituídos por mechas alongadas com terminação afunilada. O contraste entre fios é menor que o contraste entre superfícies dorsais e inferiores; isso reduz a leitura de camuflagem. Antebraços, palmas e cauda têm campos próprios de UV para orientar as mechas. Dois recortes existentes do ombro foram reposicionados e redesenhados; a textura suaviza as juntas, sem novos blocos musculares. |

**73 elementos: 36 volumes + 37 planos; 27 bones, zero meshes.** A base anterior tinha os mesmos 36 volumes e 27 bones. O acréscimo desta revisão é exclusivamente de quatro planos na cauda, com funções explícitas nos comentários dos elementos. A cabeça mantém seus 35 elementos, UVs, rotações e pixels aprovados. Tórax, cintura, quadril, pescoço, coxas e volumes caudais mantêm as dimensões/posições da base anterior.

O atlas continua **128 × 64**, com os pixels originais 64² da cabeça preservados na metade esquerda. Textura preliminar; não é a identidade cromática final. Cubos rotacionados e planos transparentes nativos, com `.geo.json` separados para inspeção técnica.

Nos planos novos do corpo, somente uma face geométrica possui UV ativo. O material nativo `entityCutoutNoCull` do GeckoLib já permite vê-la dos dois lados; duplicar faces coincidentes de espessura zero causava cintilação sob a iluminação do jogo. A correção é nos próprios dados da geometria, sem adaptador ou alteração do renderer normal. As faces/UVs da cabeça aprovada continuam intactas.

## Referências e simplificação

O [registro de referências](reference-application.json) identifica os arquivos locais efetivamente examinados. Night Fury orienta seções corporais, contraângulos das cadeias de membros e afunilamento axial da cauda; Gronckle orienta continuidade cervical e inserção das grandes massas. A revisão não importa malhas reconstruídas desses modelos.

O **Demon Boar da Hydra Team** foi consultado pela imagem fornecida em `concept/03a/references-supplied/demon-boar-hydra-team.png`: massas grandes, recortes de pelagem e concentração de contraste no rosto. Não existe um `.bbmodel` desse Demon Boar identificado na biblioteca local; não se confunde essa referência visual com o `maneater_boar` de Bloodborne. Não foram copiados pixels, presas ou anatomia suína.

## Capturas reais no Minecraft

[Jogador ao lado](minecraft/jogador_ao_lado.png) · [Jogador montado](minecraft/jogador_montado.png) · [Patágio aberto](minecraft/patagio_aberto.png) · [Patágio por cima](minecraft/patagio_superior.png) · [Resultado da execução](minecraft/result.json) · [Hashes dos recursos e capturas](minecraft/resource-verification.json)

Capturas diretas do framebuffer de Minecraft 1.21.1 / NeoForge 21.1.249 / GeckoLib 4.8.4, com jogador real e escala 1,0. Mundo plano diurno de teste, materiais do jogo, sem shaders ou manipulação posterior da iluminação. A [bancada opt-in](../preview_source/README.md) cria somente `hyde_art_preview:study`, sem substituir o renderer, modelo, textura ou engenharia do Hyde normal. O assento é diagnóstico, e não uma implementação definitiva de montaria.

A janela foi criada oculta, sem foco, e o código de captura/reposicionamento do mouse foi desativado nesse cliente. Os estados de cada foto constam no JSON. Nenhum aplicativo do usuário foi controlado. O cliente de teste encerra automaticamente após as fotos.

## Conferência e limites

[Validação dos arquivos](validation.json): cabeça preservada por elemento/pixel, seções principais mantidas, equivalência nativa entre `.bbmodel`/`.geo.json`, UVs, hierarquia, contato das palmas, reserva recolhida oculta e aumento da superfície da membrana. Os oito arquivos monitorados da engenharia mantêm os hashes do baseline.

A leitura de pelagem, o grau de integração dos ombros e o desenho das patas continuam sujeitos à avaliação artística do usuário. Os planos de garras têm espessura zero e não equivalem a dedos esculpidos em todas as direções. A montagem e a planagem nas fotos são avaliações visuais estáticas: não certificam corrida animada, deformação/recolhimento do patágio, sela, armadura ou colisões finais. Não foram criadas dependências de renderização ou animações definitivas.
