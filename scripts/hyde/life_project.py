"""Writes what life_motion.py builds: the GeckoLib library, the clip manifest the game reads and the Blockbench project."""
import json
from pathlib import Path

import basalt_motion as rig
from life_rig import CLIPS
from native_cube_io import uid

FOLDER = Path('docs/hyde/model/14_life')
ASSET = rig.runtime / 'hyde.animation.json'
MANIFEST = Path('src/main/resources/assets/merlins_inferno/hyde/clips.json')
MODELS = Path('../src/Models/Hyde/Hyde_Animations_V2.bbmodel')
PREFIX = 'animation.hyde.'
NOTES = json.loads(Path(__file__).with_name('life_notes_pt.json').read_text(encoding='utf8'))
SIGNS = {'rotation': (-1, -1, 1), 'position': (-1, 1, 1), 'scale': (1, 1, 1)}
REMADE = ('exhausted', 'exhausted_extreme')
LOOPS = {True: 'loop', False: 'once', 'hold_on_last_frame': 'hold'}


def project_clip(name, clip):
    """A Blockbench animation with one editable key for each key of the library, channel by channel."""
    animators = {}
    for bone, channels in clip['bones'].items():
        keys = []
        for channel, track in channels.items():
            for time, value in (track.items() if isinstance(track, dict) else [('0.0', track)]):
                point = {axis: f'{v * s:.6g}' for axis, v, s in zip('xyz', value, SIGNS[channel])}
                keys.append(dict(channel=channel, data_points=[point], uuid=uid(f'{name}/{bone}/{channel}/{time}'),
                                 time=float(time), interpolation='linear'))
        animators[uid(bone)] = dict(name=bone, type='bone', keyframes=keys)
    return dict(uuid=uid('motion.' + name), name=name, loop=LOOPS[clip['loop']], override=False,
                length=clip['animation_length'], snapping=120, animators=animators)


def compact(library):
    """One channel to a line: small enough to ship, still readable in a diff."""
    flat = lambda v: json.dumps(v, separators=(',', ':'))
    clips = []
    for name, clip in library['animations'].items():
        bones = ',\n'.join(f'    {json.dumps(bone)}: {{' + ', '.join(f'{json.dumps(ch)}: {flat(track)}' for ch, track in channels.items()) + '}'
                           for bone, channels in clip['bones'].items())
        clips.append(f'  {json.dumps(name)}: {{"loop": {json.dumps(clip["loop"])}, "animation_length": {clip["animation_length"]}, "bones": {{\n{bones}\n  }}}}')
    return '{"format_version": ' + json.dumps(library['format_version']) + ', "animations": {\n' + ',\n'.join(clips) + '\n}}\n'


def note(name):
    """What the clip shows, in the language of the catalogue. Variants share the note of the clip they vary."""
    base, _, last = name.rpartition('_')
    text = NOTES.get(name) or NOTES.get(last) or NOTES.get(base)
    return text and text + {'sit': ', sentado', 'lie': ', deitado'}.get(last if name not in NOTES else '', '')


def write(groups, publish):
    FOLDER.mkdir(parents=True, exist_ok=True)
    current = json.loads(ASSET.read_bytes())
    fresh = {PREFIX + n for n in CLIPS}
    approved = {n: c for n, c in current['animations'].items() if n not in fresh}
    # Of the first forty, these have since been authored again in life_motion.py.
    assert len(approved) + len(fresh & {PREFIX + n for n in REMADE}) == 40, len(approved)
    library = dict(format_version=current['format_version'], animations={**approved, **rig.clips})
    (FOLDER / ASSET.name).write_text(compact(library), encoding='utf8', newline='\n')

    entries = {}
    for name, clip in library['animations'].items():
        short = name[len(PREFIX):]
        entries[short] = dict(ticks=round(clip['animation_length'] * 20), loop=clip['loop'] is True, group=groups.get(short, 'Approved'))
        if short in groups:
            assert note(short), short
            entries[short]['note'] = note(short)
    manifest = '{\n' + ',\n'.join(f'  {json.dumps(n)}: {json.dumps(e, ensure_ascii=False)}' for n, e in entries.items()) + '\n}\n'
    (FOLDER / 'clips.json').write_text(manifest, encoding='utf8', newline='\n')

    model = json.loads((rig.out / 'hyde_motion.bbmodel').read_bytes())
    model['name'] = 'Hyde • Animations V2'
    model['animations'] = [project_clip(n, c) for n, c in library['animations'].items()]
    text = json.dumps(model, ensure_ascii=False)
    (FOLDER / MODELS.name).write_text(text, encoding='utf8')
    print(f'{len(rig.clips)} new clips, {len(library["animations"])} in all, library {len(compact(library)) / 1e6:.1f} MB, project {len(text) / 1e6:.1f} MB')
    if publish:
        ASSET.write_text(compact(library), encoding='utf8', newline='\n')
        MANIFEST.parent.mkdir(parents=True, exist_ok=True)
        game = ',\n'.join(f'  {json.dumps(n)}: ' + json.dumps({k: e[k] for k in ('ticks', 'loop')}) for n, e in entries.items())
        MANIFEST.write_text('{\n' + game + '\n}\n', encoding='utf8', newline='\n')
        MODELS.write_text(text, encoding='utf8')
        print('published')
