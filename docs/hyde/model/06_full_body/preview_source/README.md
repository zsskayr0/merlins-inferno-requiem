# Bancada isolada de revisão artística do Hyde

Cliente de teste **opt-in**, fora de `src/main` e das execuções normais. Seu namespace é `hyde_art_preview`; não registra substituição de renderer para `merlins_inferno:hyde`. Usa somente as dependências já presentes (NeoForge e GeckoLib 4), cubos e planos nativos. Não aplica adaptador de malhas.

O usuário solicitou explicitamente as capturas desta revisão no Minecraft, com jogador ao lado e montado. Isso autoriza esta execução específica; não concede permissão genérica para iniciar Minecraft em outras tarefas.

O cliente cria um save plano novo em `build/hyde-art-preview/run`, posiciona o jogador real, monta o jogador na entidade de estudo e captura o framebuffer. Há também uma pose estática de planagem com os posteriores livres. Ao terminar, encerra cliente e servidor integrado. Não abre saves ou instâncias do usuário.

`earlyWindowControl=false` desativa a janela de carregamento nesta pasta de teste. `HiddenWindowMixin` configura a janela GLFW como invisível e sem foco **antes de sua criação**. `NoMouseGrabMixin` cancela captura e liberação/reposicionamento do cursor. Esses dois mixins são exclusivos deste source set. O resultado registra os estados reais de visibilidade, foco e captura do mouse em cada foto. Não há automação de desktop, teclado ou mouse.

Após autorização aplicável, na raiz:

```powershell
python scripts/hyde/prepare_minecraft_art_preview.py
./gradlew.bat --offline --no-configuration-cache -I docs/hyde/model/06_full_body/preview_source/preview.init.gradle runHydeArtPreviewClient
```

Os arquivos artísticos são copiados para recursos gerados em `build/hyde-art-preview/resources`. O nome `_glowmask` usa a camada emissiva nativa existente do GeckoLib somente no renderer de estudo. Escala de render 1,0, luz do mundo diurno e FOV 48; não são aplicados shaders ou luz artificial máxima à criatura.

O assento da bancada é diagnóstico. A montagem visual não valida o assento/hitbox/controle definitivos do Hyde. As poses de planagem e repouso são exports independentes, sem interpolação de membrana ou animação de locomoção final.

Capturas, resultado e hashes: [estudo 03](../study_03/README.md). A engenharia normal e seus recursos são conferidos por hash em `validation.json`.
