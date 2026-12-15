# Hyde — cabeça, refinamento 02

> **Superado pelo estudo 03.** O usuário considerou esta construção excessivamente fragmentada e pediu maior simplicidade com qualidade anatômica. A [revisão atual](../study_03/README.md) consolida os volumes; as capturas e os números abaixo pertencem à versão 02.

**Para revisão facial; sem aprovação definitiva. Corpo suspenso e engenharia preservada.**

[Boca fechada — .bbmodel](hyde_head_closed.bbmodel) · [Boca aberta — .bbmodel](hyde_head_open.bbmodel) · [Prancha preliminar](prancha_preliminary.png) · [Prancha neutra](prancha_neutral.png) · [Capturas reais no Blockbench](blockbench/README.md)

## Alterações desta revisão

- Focinho discretamente encurtado; base maxilar mais larga. Duas metades terminais rotacionadas substituem a face frontal única, preservando o nariz exclusivamente texturizado nessas superfícies.
- Mandíbula posterior e queixo mais espessos. Ramos ascendentes, corpos posteriores, corpos anteriores e sínfise mudam de seção/eixo ao redor da articulação, com abertura estática de 31°.
- Dez planos dentários independentes: quatro segmentos laterais superiores, quatro inferiores e duas faixas frontais. Todos têm espessura exatamente zero e UV própria; os segmentos contíguos usam partes da mesma faixa pintada. Dentes laterais irregulares permanecem expostos em repouso.
- Orelhas recuadas com raiz sólida larga e dobra volumosa; lâminas lanceoladas e afuniladas, guiadas pela referência fornecida de Nargacuga. Sem chifres.
- Removido o volume adicional sobre a testa. A ponte nasal se liga diretamente à caixa craniana e aos planos temporais.
- Textura preliminar com mechas agrupadas orientadas para trás; recortes temporais, malares e mandibulares diferentes, em lugar de repetir a mesma franja.

São **27 cubos volumétricos, 20 planos e quatro bones** (`head`, `jaw`, `ear_L`, `ear_R`). Não houve teto de elementos; cada parte e sua função estão em [authored-head.json](authored-head.json). Sem meshes, armaduras, chifres ou corpo.

## Apresentação e materiais

As pastas `preliminary` e `neutral` contêm exclusivamente frontal, lateral e três quartos, com boca aberta/fechada. Os seis quadros de cada prancha mantêm câmera ortográfica, escala e iluminação iguais entre poses. As prévias foram rasterizadas da geometria e do atlas entregues, sem imagegen.

Os `.bbmodel` foram **abertos e inspecionados no Blockbench 5.2.4**. Há 12 capturas diretas: três vistas × duas poses × modos Textured/Solid. Os PNG individuais são capturas integrais da janela, sem retoque. No modo Solid, as máscaras alpha deixam de recortar dentes, pelos e orelhas, revelando os retângulos de suporte; a prancha neutra mantém alpha para conferir a silhueta percebida.

Olhos vermelhos preservados. `hyde_head_emissive_mask.png` contém somente os pixels de emissão; o render offline os mostra sem atenuação. As capturas do Blockbench usam a iluminação padrão do viewport e não comprovam uma camada emissiva de runtime. Esta etapa não instala renderizador, material ou camada na entidade.

Atlas preliminar de 256² incorporado aos dois projetos. `.geo.json` Bedrock 1.12 nativo por cubos e UV de face; sem `poly_mesh`. As duas poses são estudos estáticos editáveis, não animação final.

## Verificação e limites

[Validação](validation.json): hierarquia restrita à cabeça, formato nativo, correspondência de UV/transformações nos dois exports, dez blocos dentários zero, crânio invariável entre poses, atlas incorporado e hashes dos arquivos de runtime registrados anteriormente. Também registra tamanho e hash das 12 capturas reais.

O estudo das quatro referências reabertas está em [reference-study.md](../reference-study.md). Há progresso na separação de seções e na articulação, mas a fidelidade facial à v11 e a leitura de pelagem ainda dependem da revisão artística. Testes não aprovam anatomia. Não foi iniciado Minecraft, trabalhado o corpo nem alterada a entidade.

Reproduzir os arquivos, na raiz do repositório: `python scripts/hyde/author_head_study.py`. Validar após as capturas: `python scripts/hyde/validate_head_study.py`.
