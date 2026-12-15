"""Offline parity checks for the Blockbench project and the GeckoLib library."""
import json
from pathlib import Path

folder = Path('docs/hyde/model/10_motion')
base = folder.parent/'08_motion'
assets = Path('src/main/resources/assets/merlins_inferno')
file = folder/'hyde.animation.json'
assert file.read_bytes() == (assets/'animations'/file.name).read_bytes()
assert (assets/'geo/hyde.geo.json').read_bytes() == (base/'hyde.geo.json').read_bytes()
old = json.loads((base/file.name).read_bytes())['animations']
library = json.loads(file.read_bytes())['animations']
model = json.loads((folder/'hyde_motion_04.bbmodel').read_bytes())
approved = json.loads((base/'hyde_motion.bbmodel').read_bytes())
for key in ('elements','outliner','textures','resolution'):
    assert model[key] == approved[key], key
assert model['animations'][:len(old)] == approved['animations']
assert all(library[name] == clip for name,clip in old.items())
extra = library.keys() - old.keys()
assert extra == {'animation.hyde.'+n for n in (
    'swim','swim_idle','climb','climb_down','climb_idle','climb_left','climb_right',
    'dry_idle','dry_trot','dry_run','dry_sprint','exhausted_extreme')}
assert len(model['animations']) == len(library) == 37
assert {a['name'] for a in model['animations']} == library.keys()
ids = set()
signs = {'rotation':(-1,-1,1),'position':(-1,1,1),'scale':(1,1,1)}
for anim in model['animations']:
    name = anim['name']
    if name not in extra:
        continue
    clip = library[name]
    looping = not name.startswith('animation.hyde.dry_')
    assert clip['loop'] is looping and anim['loop'] == ('loop' if looping else 'once')
    assert clip['animation_length'] == anim['length']
    assert clip['bones'].keys() == old['animation.hyde.idle']['bones'].keys()
    tracks = {}
    for item in anim['animators'].values():
        bone = item['name']
        for frame in item['keyframes']:
            assert frame['uuid'] not in ids
            ids.add(frame['uuid'])
            ch = frame['channel']
            time = frame['time']
            point = frame['data_points'][0]
            assert (bone,ch,time) not in tracks
            assert 0 <= time <= anim['length']
            tracks[bone,ch,time] = [float(point[k])*s for k,s in zip('xyz',signs[ch])]
    for bone,channels in clip['bones'].items():
        if bone.startswith('spread'):
            assert channels['rotation'] == [0,0,0]
        if bone.startswith('patagium'):
            assert channels['scale'] == [1,1,1]
        for ch,keys in channels.items():
            if isinstance(keys,list):
                keys = {'0.0':keys}
            elif looping:
                assert keys['0.0'] == keys[str(anim['length'])], (name,bone,ch)
            times = list(map(float,keys))
            assert times == sorted(set(times))
            for t,v in keys.items():
                assert tracks.pop((bone,ch,float(t))) == v, (name,bone,ch,t)
    assert not tracks

for gait,laps in [('trot',2),('run',2),('sprint',3)]:
    baseclip = old['animation.hyde.'+gait]
    dry = library['animation.hyde.dry_'+gait]
    length = baseclip['animation_length']
    assert round(laps*length,4) == dry['animation_length']
    for bone,channels in baseclip['bones'].items():
        for ch,keys in channels.items():
            track = dry['bones'][bone][ch]
            if isinstance(keys,list):
                a = b = keys
            else:
                a,b = keys['0.0'],keys[str(length)]
            if isinstance(track,list):
                assert a == b == track
            else:
                assert a == track['0.0'] and b == track[str(dry['animation_length'])], (bone,gait)
            if bone.startswith(('head','ear','jaw','tail','neck')):
                continue
            if isinstance(keys,dict):
                for lap in range(laps):
                    for t,values in keys.items():
                        assert track[str(round(float(t)+lap*length,5))] == values
            else:
                assert keys == track
print(f'OK: {len(old)} original clips, {len(extra)} new clips, {len(ids)} matching keys, 3 unchanged contact sequences.')

