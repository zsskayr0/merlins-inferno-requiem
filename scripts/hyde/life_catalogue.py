"""Writes docs/hyde/model/14_life/README.md from the files the game reads: clips.json, pools.json and the notes."""
import json
import sys
from pathlib import Path

ROOT = Path(__file__).parents[2]
DATA = ROOT / 'src/main/resources/assets/merlins_inferno/hyde'
OUT = ROOT / 'docs/hyde/model/14_life'
clips = json.loads((DATA / 'clips.json').read_text('utf8'))
pools = json.loads((DATA / 'pools.json').read_text('utf8'))
notes = {k: v for k, v in json.loads((OUT / 'clips.json').read_text('utf8')).items()}

TEMPERS = ('bold', 'calm', 'aggressive', 'cautious', 'curious')
POOLS = {
    'stand': ('Postura em pé', 'Parado. Troca a cada 20 a 50 s.'),
    'lie': ('Postura deitado', 'Deitado e acordado. Troca a cada 20 a 50 s.'),
    'sleep': ('Como dorme', 'Depois de um tempo deitado (relógio `doze`). Dorme de 80 a 240 s por vez.'),
    'ambient_stand': ('Gestos em pé', 'Entre um e outro passam de 4,5 a 13 s, vezes o relógio `gap`.'),
    'ambient_sit': ('Gestos sentado', 'Mesmo intervalo dos gestos em pé.'),
    'ambient_lie': ('Gestos deitado', 'Mesmo intervalo dos gestos em pé.'),
    'threat': ('Ameaça', 'Estado THREAT do servidor: cada aviso vai até o fim e dá lugar a outro.'),
    'bite': ('Mordidas', 'Sorteada quando a mordida começa. Dano e tempo são os de sempre.'),
    'eat': ('Comendo', 'Estado EAT, depois de `eat_reach`.'),
    'food_stand': ('Recebe comida em pé', 'O dono deu carne ou Hyde Kibble e ela foi consumida.'),
    'food_sit': ('Recebe comida sentado', 'Idem.'), 'food_lie': ('Recebe comida deitado', 'Idem.'),
    'refuse_stand': ('Recusa comida em pé', 'O dono oferece carne a um Hyde cheio e sem ferimento.'),
    'refuse_sit': ('Recusa comida sentado', 'Idem.'), 'refuse_lie': ('Recusa comida deitado', 'Idem.'),
    'pet_stand': ('Carinho em pé', 'Clique esquerdo do dono com a mão vazia.'),
    'pet_sit': ('Carinho sentado', 'Idem.'), 'pet_lie': ('Carinho deitado', 'Idem.'),
    'greet_stand': ('Dono voltou, em pé', 'O dono passou 10 s ou mais além de 16 blocos e chegou a 8.'),
    'greet_sit': ('Dono voltou, sentado', 'Idem.'), 'greet_lie': ('Dono voltou, deitado', 'Idem.'),
    'walk': ('Jeito de caminhar', 'Sorteado quando começa a andar e mantido até parar. Montado, usa sempre o passo normal.'),
    'land': ('Pouso leve', 'Pouso sem velocidade e sem impacto forte.'),
    'gait': ('Estilo de marcha', 'Sorteado uma vez por indivíduo. Só muda se os traits ou a idade mudarem.'),
}
CLOCKS = {'gap': 'intervalo entre gestos', 'doze': 'tempo acordado deitado (base de 20 a 50 s)'}
WHEN = {
    'sit_down': 'em pé → sentado', 'sit_rise': 'sentado → em pé', 'lie_down': 'sentado → deitado', 'lie_rise': 'deitado → em pé',
    'doze_off': 'deitado → cabeça no chão', 'wake': 'cabeça no chão → deitado', 'roll_side': 'deitado → de lado', 'side_rise': 'de lado → deitado',
    'curl_up': 'deitado → enrolado', 'curl_rise': 'enrolado → deitado', 'sleep_twitch': 'dormindo de lado, a cada 25 a 70 s',
    'eat_reach': 'primeiros 9 ticks do estado EAT', 'eat_swallow': 'o item foi consumido e a refeição acabou', 'lick_muzzle': 'depois de `eat_swallow`',
    'wounded': 'parado com menos de 25% da vida', 'guard': 'parado até 6 s depois de morder ou apanhar; também no pool de ameaça',
    'pant': 'parado com menos de 30% do fôlego, até recuperar 55%', 'walk_limp': 'caminhando com menos de 25% da vida',
    'roar': 'disponível, sem uso no jogo', 'deploy': 'disponível, sem uso no jogo', 'landing_heavy': 'pouso com impacto', 'hurt': 'golpe de frente, de trás ou sem origem', 'sit': 'sentado',
    'exhausted': 'parado e cansado (estado EXHAUSTED) ou rendido na doma (SUBMITTED)', 'exhausted_extreme': 'parado sem nenhum fôlego (estado EXHAUSTED_EXTREME)',
    'exhausted_ease': 'ao passar do colapso (EXHAUSTED_EXTREME) para a exaustão comum', 'exhausted_recover': 'ao sair da exaustão para o idle, já com fôlego',
    'drink_reach': 'primeiros 22 ticks bebendo numa poça de lava (estado DRINK)', 'drink': 'bebendo numa poça de lava (estado DRINK)', 'drink_rise': 'ao terminar de beber, se a cabeça chegou à poça',
    'hurt_left': 'golpe pela esquerda', 'hurt_right': 'golpe pela direita', 'hurt_heavy': 'golpe que tira mais de 12% da vida máxima',
    'death': 'morte parado ou devagar', 'death_run': 'morte em velocidade', 'launch': 'do repouso à corrida em até 12 ticks',
    'launch_burst': 'o mesmo, com o trait Explosive', 'brake_hard': 'freada depois de 1 s ou mais de galope',
    'jump_high': 'salto com 80% ou mais de carga (60% com Explosive)', 'fall_long': 'queda de mais de 1,3 s',
}


def weight(entry, tags):
    if entry.get('only') and not tags & set(entry['only']) or not set(entry.get('needs', ())) <= tags or tags & set(entry.get('not', ())):
        return 0
    w = entry.get('weight', 1)
    for tag, factor in entry.items():
        if tag in tags:
            w *= factor
    return w


def rules(entry):
    parts = [f'{k} ×{v:g}' for k, v in entry.items() if k not in ('weight', 'only', 'needs', 'not')]
    for key, word in (('only', 'só'), ('needs', 'exige'), ('not', 'nunca')):
        if entry.get(key):
            parts.append(f'**{word}** ' + ', '.join(entry[key]))
    return '; '.join(parts)


lines = f'''# Hyde: vida e expressão

{len(clips)} clipes: 38 dos 40 aprovados, sem alteração, e {len(clips) - 38} feitos depois. `exhausted` e `exhausted_extreme` foram refeitos a pedido; os originais estão no backup. Gerado por `scripts/hyde/life_catalogue.py`; não edite à mão.

- **Projeto:** `Hyde_Animations_V2.bbmodel` (modelo, rig, textura e todos os clipes)
- **Prévia:** `viewer.html`, abre direto no navegador
- **Pesos:** `assets/merlins_inferno/hyde/pools.json`, ajustáveis sem recompilar os clipes
- **No jogo:** `/hyde animation play <clipe>`, `next`, `previous`, `stop` e `/hyde animation` (lista), no Hyde montado ou no mais próximo em 8 blocos

## Como a escolha funciona

Cada entrada tem um peso base, multiplicado pelas etiquetas que valem para o indivíduo: personalidade, traits, idade,
amizade, `wild` ou `tame`, e a situação (`near`: dono a menos de 4,5 blocos; `tired`; `ridden`; `equipped`; `night`).
Os dois últimos gestos ficam fora do sorteio. Postura, mordida ou aviso que acabou de sair vale um quarto.

Tudo roda no cliente, a partir do que já era sincronizado. Movimento, combate e ordens têm prioridade e interrompem
qualquer gesto na hora. Nada aqui altera velocidade, hitbox, dano ou amizade.

As tabelas mostram a chance, em %, de um adulto domado, na amizade Friends e com o dono por perto. Onde a amizade decide,
a tabela mostra os cinco estágios para um Hyde Calm. A última coluna traz os fatores aplicados a qualquer Hyde.
'''.splitlines()


def table(name, columns):
    title, when = POOLS[name]
    out = ['', f'### {title} (`{name}`)', '', when, '', '| Clipe | ' + ' | '.join(c[0] for c in columns) + ' | Fatores |',
           '|---|' + '--:|' * len(columns) + '---|']
    totals = [sum(weight(e, tags) for e in pools[name].values()) for _, tags in columns]
    for clip, entry in pools[name].items():
        cells = []
        for (_, tags), total in zip(columns, totals):
            w = weight(entry, tags)
            cells.append(f'{100 * w / total:.0f}' if w else '–')
        out.append(f'| `{clip}` | ' + ' | '.join(cells) + f' | {rules(entry)} |')
    return out


BONDS = ('uneasy', 'tolerant', 'friends', 'loyal', 'bonded')
AGES = ('baby', 'child', 'teen', 'young_adult', 'adult', 'senior')
base = {'adult', 'tame', 'friends', 'near'}
lines += ['', '## Listas e probabilidades']
for name in POOLS:
    if name.startswith(('pet_', 'food_', 'greet_', 'refuse_')):
        columns = [(b.capitalize(), {'calm', 'adult', 'tame', 'near', b}) for b in BONDS]
    elif name == 'gait':
        columns = [(a, {'calm', 'tame', 'friends', a}) for a in AGES] + [(t, {'calm', 'adult', t}) for t in ('athletic', 'robust', 'clumsy')]
    else:
        columns = [(t.capitalize(), base | {t}) for t in TEMPERS]
    if len(pools[name]) > 1:
        lines += table(name, columns)
lines += ['', 'Listas de um clipe só: ' + ', '.join(f'`{n}` → `{next(iter(p))}`' for n, p in pools.items() if len(p) == 1 and n in POOLS) + '.']
lines += ['', '### Relógios', '', '| Relógio | O que mede | Fatores |', '|---|---|---|']
lines += [f'| `{n}` | {text} | {rules(pools[n]["pace"])} |' for n, text in CLOCKS.items()]
lines += ['', '## Por cima de qualquer clipe', '', '''Calculado a cada quadro em `HydeExpression`: olhar que acompanha o dono ou quem está perto, orelhas independentes,
piscada, olhos fechados ao dormir e morrer, boca aberta quando está sem fôlego e a altura de cabeça de cada personalidade
e idade. O olhar desliga durante gestos, corrida, combate e com alguém montado.''']

where = {}
for name, pool in pools.items():
    for clip in pool:
        where.setdefault(clip, []).append(name)
lines += ['', '## Todos os clipes']
groups = {}
for clip in clips:
    groups.setdefault(notes.get(clip, {}).get('group', 'Approved'), []).append(clip)
missing = []
for group, members in groups.items():
    lines += ['', f'### {group}', '', '| Clipe | Duração | Quando | O que mostra |', '|---|--:|---|---|']
    for clip in members:
        when = [WHEN[clip]] if clip in WHEN else []
        when += ['lista ' + ', '.join(f'`{p}`' for p in where[clip])] if clip in where else []
        if clip.partition('_')[0] in ('walk', 'trot', 'run', 'sprint') and clip.endswith(('_fluid', '_heavy', '_loose')):
            when.append('marcha do estilo `' + clip.rsplit('_', 1)[1] + '`')
        if not when:
            when = ['estado de movimento do servidor, como antes']
            if group != 'Approved':
                missing.append(clip)
        c = clips[clip]
        lines.append(f'| `{clip}` | {c["ticks"] / 20:.2f} s{" ↻" if c["loop"] else ""} | {"; ".join(when)} | {notes.get(clip, {}).get("note", "")} |')
(OUT / 'README.md').write_text('\n'.join(lines) + '\n', 'utf8', newline='\n')
print(len(lines), 'lines; without a trigger of their own:', missing, file=sys.stderr)
