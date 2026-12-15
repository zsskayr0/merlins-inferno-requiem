# Hyde · auditoria de engenharia e jogabilidade, 13/12/2026

Base local em main, 6d842882 mais arquivos ainda fora do Git. O commit sozinho não contém Hyde. Foram preservados os fontes iniciais de engenharia em build/hyde-drive/base para comparação e mantidos intactos modelos, renderer, assento, fenótipos, animações e texturas. Esta página descreve o **antes**. A [entrega](entrega.md) registra o que mudou.

> **Decisão posterior à auditoria.** O usuário definiu imunidade total a dano de queda. O achado de abertura tardia abaixo descreve a regra antiga. Hoje o critério é preservar a vida em toda queda, mesmo sem abrir o patágio. A velocidade de contato ainda diferencia a animação.

## Evidências e limites

NeoForge 21.1.249, Minecraft 1.21.1, Java 21, GeckoLib 4.8.4. Li a nota Hyde — Game Design, task-Wyverns, O papel das Wings, Wyverns e o Halo, Círculos, o contrato técnico e os handoffs de arte e movimento. Conferi ProgressionHelper, OblivionPortalBlock, Mob/Entity/LivingEntity, o caminho de pacotes vanilla e ModNetwork, MireSoilBlock, Imp e Cinder. O círculo é hoje uma regra mundial de 1 a 3. A entrada de Oblivion abre em C2. O resumo antigo por jogador e a previsão de Oblivion exclusivo de C3 conflitam com o código. O Hyde precisa ser acessível em C2 antes da expedição por ovos no Evergarden. A Wyvern mundana cobre travessias aéreas, a rota angelical culmina no Halo. O uso terrestre deve continuar vantajoso entre troncos, lama e desníveis em todas as rotas.

Rodei 26 testes JUnit sem falhas. Os 14 de física testam limites locais, salto, frenagem, ré, gelo e orçamento, mas o teste de drift consagra os 7° do algoritmo. Os sete de movimento visual cobrem marcha, giro, pouso, gestos e contatos simulados. Dois de vínculo verificam NBT básico e três de pelagem verificam IDs. Nenhum executa travel, Entity.move, dano real, colisão do passageiro ou dois clientes. O [CSV histórico](../model/08_motion/minecraft.csv) traz 1.069 quadros, inclusive 66 de drift e 41 de planagem, em cena programada com IA suspensa. Não demonstra diversão, multiplayer ou sobrevivência.

## Diagnóstico por impacto

| Prioridade | Estado anterior e consequência | Critério para revisão |
|---|---|---|
| Alta | Em HydeEntity.travel a primeira abertura limita fallDistance a 3 mesmo a grande velocidade vertical. HydeMotion também toma qualquer GLIDE anterior por pouso suave. | Frear fisicamente antes de eliminar dano. Medir quedas iguais com abertura cedo e tardia. |
| Alta | O drift é opcional mas só gira o vetor 7° contra 11° na corrida. Tecla mantida em linha reta sinaliza direita. A ré pode virar de lado na faixa de 0,1. | Comparar espaço consumido na curva, energia, liberação, gelo e inversão. |
| Alta | Primeira amostra do tick descarta todas as demais, inclusive toques. O timeout limpa a memória de tecla segurada. A IA de passeio pode disputar o controle porque o passageiro vanilla é nulo. | Coalescer níveis e ações, limitar por tick e vínculo, expirar, encerrar na desmontagem. Não delegar posição ao cliente. |
| Alta | Só o bypass dev autoriza montar. O sinal dev é privado do servidor. Vínculo é dono + enum fixo. Não há encontro, conquista ou progressão. | Testar jovem e adulto, desistência, rendição, disputa de autoria, recarga e cooperação. |
| Média | Velocidade publicada vem do vetor, inclusive após colisões. Todo toque de parede vira impacto. Fluido parado sempre anda. Salto, pouso e orçamento existem, mas estado de pouso pode mascarar a manobra seguinte. | Medir deslocamento após colisão e respeitar prioridade de manobras e ações. |
| Média | 1,35 × 1,55, assento a 1,45. O corpo cabe em dois blocos de largura. Não há garantia de altura livre para o jogador nem piso seguro no fallback da desmontagem. | Testar degraus, tetos, barrancos e saída em fluido. |
| Média | Sem predição. Até dez ticks de intenção válida. Payload não controla velocidade ou dono. Verificação vanilla exige passageiro controlador e o Hyde retorna null. Limitar ações não limita o volume de pacotes recebido. | Medir atraso sob jitter e TPS baixo, saída, retorno e troca de dimensão, sem simular sucesso com um único cliente. |
| Média | A entidade concentra rede, colisão, NBT, controle e efeitos. Dois testes de apoio por tick de marcha no cliente, atualização de posição a cada tick, partículas em drift. | Manter lógica pura separada, sondagens limitadas, evitar varrer mobs a cada tick e medir com grupos. |

### Comparação reproduzível antes das mudanças

Partida em +Z a 0,70 bloco/tick, olhar vira +90°, W e sprint mantidos até o vetor atingir a perpendicular. Aderência 1, curva comum em 10 ticks e avanço de 4,097 blocos. Drift em 13 ticks e 5,169 blocos. No gelo (0,5), 17 e 26 ticks, com avanços de 6,481 e 10,295. No piso padrão do controlador (1,1), 10 e 12 ticks, 4,097 e 4,688. A rotação do pescoço engana a avaliação visual. A trajetória real amplia o raio. Este ensaio usa a classe Java, sem colisões do jogo.

### Arte e estados

O único JSON apontado por HydeModel tem **25** clipes. walk, trot, run, sprint, idle, alert, sniff, trust, hurt, drift_left, drift_right, landing, landing_heavy, impact, brake, jump, jump_run, fall e glide têm caminhos de execução. charge e exhausted dependem de estados que ninguém produz. growl, roar e bite estão disponíveis. deploy é estudo de abertura, já interpolada pelo rig. Não encontrei submissão, garras, sono ou os 42+ clipes informados. Não presumir que Basalt, Quartz ou Carmite definam atributos. A anatomia atual prevalece sobre menções históricas a chifres.

### Direção dos experimentos

- [Palamute](https://game.capcom.com/manual/Multi-Platform/en/ps4/page/12/3) e [circuito de Guild Wars 2](https://wiki.guildwars2.com/wiki/Reach_the_finish_line!_(Wintersday)) orientam uma curva acionada conscientemente, avaliada por espaço poupado. Sem turbo.
- [Maewing](https://ark.wiki.gg/wiki/Maewing) inspira a continuidade. Conservar limite descendente e separar determinação, fôlego e vida. [Rockstar](https://www.rockstargames.com/reddeadonline/features/getting-started) associa cuidado ao vínculo e recuperação a desacelerar. Permitir descanso em movimento.
- [Zelda](https://play.nintendo.com/news-tips/tips-tricks/how-to-tame-horses-in-legend-of-zelda-breath-of-the-wild/) motiva reações individuais legíveis. A [entrevista da equipe sobre Agro](https://www.siliconera.com/how-shadow-of-the-colossus-colossi-came-to-life/) motivou deixar a individualidade aparecer nas reações da criatura e preservar a precisão das entradas montadas. [Domestication Innovation](https://www.curseforge.com/minecraft/mc-mods/domestication-innovation) orienta comandos úteis ao desmontar. Referências documentais, sem alegação de teste desses jogos.

### Sequência e decisões

1. Correções de trajetória, contato, queda e intenções. Comparar curvas e validar o corredor no jogo.
2. Reserva e exaustão distintas. Ataques devem ter antecipação, alvo válido, recuperação, visada e custo. Investida comprometida, sem atravessar blocos ou ferir aliados.
3. Encontro selvagem com aviso, reação, rendição exclusiva e confirmação. Compartilhar vínculo e experiências com futuras espécies. Manter Resolve, ataque e patágio próprios do Hyde.
4. Equipamento único removível e habitat ajustável. Faltam decisões finais sobre momento no C2 se Oblivion migrar, densidade e abrigos, idade, duração do treino, dieta, materiais e transporte. Tratar valores como ensaio reversível.
5. Testar salvamento, restauração, adversidades e dois jogadores, comparar terreno real e pista. Só avaliação humana pode fechar sensação de controle e aprendizado.
