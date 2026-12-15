# Hyde · ecologia · handoff de arte

14/12/2026 · [Ecologia](README.md)

A primeira versão usa só blocos vanilla (soul soil, cascalho, bloco de osso, crânio de esqueleto) e a rocha do local. Nada abaixo foi criado ou colocado no mod: cada item passa por prévia e aprovação antes de virar asset.

## Blocos de vestígio

| Asset | Uso | Notas |
|---|---|---|
| Tufo de pelo (3 cores: Basalt, Quartz, Carmite) | Chão e quinas da toca, tom do residente | Plano cruzado baixo, sem colisão, quebra sem drop ou com 1 fibra. A cor seguiria a pelagem do residente no momento da geração. |
| Rocha arranhada | Paredes perto da boca | Variante com sulcos diagonais em 3 traços para blightstone, carmite e blackstone. Sem nova dureza. |
| Ossos roídos / restos de presa | Boca da toca, trilha | Camada baixa (tipo carpete) com 2–3 variações; substitui o bloco de osso inteiro, que é grande demais para a escala do resto. |
| Terra pisada | Cama e trilha | Variante gasta da soul soil ou do solo de Oblivion, mais escura e lisa. |
| Vegetação amassada | Trilha | Variantes deitadas das plantas de Oblivion Forest e Ashen Fields. |

## Animações selvagens (GeckoLib, geo + animation)

- **Dormir deitado** (loop longo, respiração lenta) e **acordar** (transição curta).
- **Farejar** chão e ar, usado ao explorar e ao achar rastro.
- **Ameaça** em pé de frente: orelhas para trás, dentes, cauda baixa; antes da carga.
- **Proteger filhote**: corpo entre o filhote e a ameaça, cabeça baixa.
- **Filhote seguindo** (passo curto, cabeça erguida para a mãe) e **brincar**.
- **Comer** caça abatida.

Hoje a pose selvagem reutiliza sentar e deitar existentes.

## Sons

Rosnado territorial curto, chamado da mãe, resposta do filhote, ronco/respiração dormindo, mastigar ossos. A ecologia ainda não toca sons próprios.
