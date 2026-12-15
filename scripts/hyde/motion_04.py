"""Additional clips on the approved Hyde rig. Run from the repository root."""
import argparse
import json
import shutil
from copy import deepcopy
from pathlib import Path

import numpy as np
import basalt_motion as rig
from basalt_motion import bez, cycle, ground, pos, pose, rot, tail, wave
from native_cube_io import euler, matrix_rotation

project = Path('docs/hyde/model/10_motion')
asset = rig.runtime / 'hyde.animation.json'
original = json.loads((rig.out / asset.name).read_bytes())
prefix = 'animation.hyde.'


def paddle(t, rest):
    p = pose()
    # A long recovery near the chest, broad catch, then sweep back under the belly.
    u = t * (2 if rest else 1)
    heave = wave(2*u-.1)
    rock = wave(u-.18)
    rot(p, 'body', (-12 if rest else -4) + 1.6*heave, 3*rock, (3 if rest else 5)*rock)
    pos(p, 'body', -2.3+.6*wave(2*u-.28)+.4*wave(t), 0, .55*rock)
    rot(p, 'pelvis', -3+2*wave(2*u-.22), -6*wave(u-.3), -3*rock)
    rot(p, 'neck', (-7 if rest else -11)-2.6*wave(2*u-.18), -2*rock, -2*rock)
    rot(p, 'head', (9 if rest else 7)+1.4*wave(2*u-.3), 6*wave(t-.14) if rest else -rock, -1.8*rock)
    rot(p, 'jaw', 1.8+1.5*wave(2*u-.42))
    for s,k in rig.sides:
        phase = u + (.5 if s < 0 else 0)
        shoulder, elbow, wrist, reach, fan = bez(phase%1, [
            (0, [-52, 28, -1, -2.5, 12]),
            (.16, [-38, 31, 30, -1.6, 19]),
            (.43, [14, 21, 49, 1, 13]),
            (.56, [32, -7, 64, 2, 7]),
            (.72, [9, -43, 71, .4, 5]),
            (.91, [-39, 2, 15, -1.8, 9]),
            (1, [-52, 28, -1, -2.5, 12])])
        if rest:
            shoulder = .56*shoulder+11
            elbow = .69*elbow-6
            wrist = .67*wrist+14
            reach *= .45
        rot(p, 'front'+k, shoulder, 0, fan*s)
        pos(p, 'front'+k, 0, reach)
        rot(p, 'forearm'+k, elbow, s*5, s*(fan-12)*.6)
        rot(p, 'hand'+k, wrist, s*(fan-8), -s*fan*.8)
        thigh, shin, heel, foot = bez((phase+.37)%1, [
            (0, [-26, 25, 5, 32]), (.21, [-10, 29, 9, 38]),
            (.49, [39, 6, 23, 46]), (.64, [44, -1, 9, 56]),
            (.85, [4, 9, -27, 57]), (1, [-26, 25, 5, 32])])
        rot(p, 'hind'+k, thigh*.65-7 if rest else thigh, 0, s*(12+5*wave(phase)))
        rot(p, 'shin'+k, shin, 0, -s*4)
        rot(p, 'hock'+k, heel)
        rot(p, 'foot'+k, foot, s*8)
        rot(p, 'ear'+k, -11+2*wave(2*u-.35+s*.041), s*6)
    # Tail breaks the waterline in a travelling wave. Keep both membranes folded.
    tail(p, [21+3*wave(u), 9+4*wave(u-.15), -9+4*wave(u-.32), -16+7*wave(u-.5)],
         [a*wave(t-.12*i) for i,a in enumerate((10,14,17,22) if rest else (11,12,14,17))])
    return p


def plant(p, k, fore, curl=0):
    """Level the palm even with a rolled shoulder and a yawing pelvis."""
    chain = ['front','forearm'] if fore else ['hind','shin','hock']
    basis = rig.mat(p,'body')[:3,:3]
    if not fore:
        basis = basis @ rig.mat(p,'pelvis')[:3,:3]
    for bone in chain:
        basis = basis @ matrix_rotation(np.array(p[bone+k]['rotation'])*[-1,-1,1])
    local = basis.T @ matrix_rotation([-curl,0,0])
    rot(p, ('hand' if fore else 'foot')+k, *(np.array(euler(local))*[-1,-1,1]))


def wall(t, direction):
    p = pose()
    side = {'left': -1, 'right': 1}.get(direction, 0)
    down = direction == 'down'
    hold = direction == 'idle'
    # The renderer takes the local ground plane to the wall, including the rider.
    pull = wave(2*t-.15)
    shift = wave(t-.1)
    if hold:
        look = bez(t, [(0,0), (.26,1), (.46,1), (.67,-.35), (.86,-.35), (1,0)])
        rot(p, 'body', 2.8-.8*pull, shift, -2.2*shift)
        pos(p, 'body', -3.25+.37*pull, .75+.36*wave(2*t-.31), -.73*shift)
        rot(p, 'neck', -16-2*pull, 9*look, 2*shift)
        rot(p, 'head', 7+2*wave(2*t-.31), 7*look, -3*look)
    else:
        rot(p, 'body', (4 if down else 1.7)+1.75*pull, side*5+3*shift, -4*shift-side*3)
        pos(p, 'body', -2.9+.65*pull, (.72 if down else -.62)+.45*wave(2*t-.25), -1.14*shift)
        rot(p, 'neck', (12 if down else -11)-2.6*wave(2*t-.29), side*13-2*shift, 2.8*shift)
        rot(p, 'head', (9 if down else 3)-1.25*pull, side*8, shift-side*5)
    rot(p, 'jaw', (5 if hold else 10)+3*wave(2*t-.38))
    rot(p, 'pelvis', -4-2*pull, -4*shift-side*7, 4*shift)
    for s,k in rig.sides:
        rot(p, 'ear'+k, -7+3*wave(2*t-.22+s*.03), s*6)
        for fore in (True, False):
            spread = (2.1 if fore else 1.65)*s
            if hold:
                ground(p, k, fore, (-4.7 if fore else 1.3)+s*(2 if fore else -2),
                       offset=spread, blade=-1 if fore else 0)
                plant(p,k,fore)
                continue
            # Cross-pair support. On descent the rear feet probe first.
            phase = (.5 if s < 0 else 0) + (0 if fore else (.46 if down else .54))
            u = (t-phase)%1
            duty = .54 if side else .5
            if u < duty:
                slide, lift, curl = u-duty/2, 0, 0
            else:
                slide, lift, curl = bez((u-duty)/(1-duty), [
                    (0, [duty/2,0,0]), (.13, [duty/2+.022,1.4,12]),
                    (.38, [.105,4.3,26]), (.69, [-.191,3.6,7]),
                    (.89, [-duty/2-.018,1.6,-6]), (1, [-duty/2,0,0])])
            if side:
                x = spread - side*20.16*slide
                z = (-3.7 if fore else 1.4) + s*side*(-1.4 if fore else 1) - .34*lift
            else:
                x = spread + .32*s*lift
                z = (-1.1 if fore else .6) + (-38.4 if down else 38.4)*slide
            ground(p, k, fore, z, lift*(1 if fore else .86), offset=x, blade=z*(.33 if fore else .22))
            plant(p,k,fore,curl*(-.45 if down else .8))
    tail(p, [17+2*pull, 10+3*wave(2*t-.24), -17+4*wave(t-.32), -7+5*wave(t-.46)],
         [a*wave(t-.15*i)-side*b for i,(a,b) in enumerate([(6,14),(8,6),(9,-7),(13,-15)])])
    return p


def collapse(t):
    p = pose()
    # Two short attempts to rise, then the head drops and hangs on a long exhale.
    rise, sag, mouth, tremor = bez(t, [
        (0, [0,0,30,0]), (.10, [.8,3,19,.8]), (.16, [.9,9,23,-.4]),
        (.26, [.29,3,37,.6]), (.32, [.22,2,35,-.7]), (.43, [1,10,17,.6]),
        (.49, [.89,12,24,-1]), (.60, [-.08,-2,39,.4]), (.69, [-.21,-3,34,-.45]),
        (.80, [-.1,-2,33,.12]), (.93, [.05,1,27,-.15]), (1, [0,0,30,0])])
    rot(p, 'body', 7-3.8*rise, 1.4*wave(t), -2.5+1.6*wave(t)+.65*tremor)
    pos(p, 'body', -4.35+1.45*rise, -.78+.54*rise, -.56+.34*wave(t))
    rot(p, 'pelvis', -7+3*rise, -1.7*wave(t), 2.8-wave(t))
    pos(p, 'pelvis', .42-.38*rise)
    for s,k in rig.sides:
        ground(p,k,True,-4.6+1.6*s,offset=2.7*s,blade=-1.7)
        ground(p,k,False,.9-1.3*s,offset=1.4*s)
        plant(p,k,True)
        plant(p,k,False)
        rot(p,'ear'+k,-22+3.6*rise+1.4*tremor,16*s,-s*8)
    rot(p,'neck', 17-sag, 4*wave(t-.1), 2*wave(t-.2))
    rot(p,'head', -12-3*rise+1.1*tremor, -4+3*wave(t-.22), 6+2*wave(t))
    rot(p,'jaw', mouth)
    tail(p,[4+rise,3,-2,2+1.4*wave(t-.28)],[-9,-8,-7+2*wave(t),3*wave(t-.34)])
    return p

def shake(t, gait, laps):
    standing = gait == 'idle'
    p = rig.idle(0, 'idle') if standing else rig.gait((t*laps)%1, gait)
    # The shake starts with a head tuck, accelerates, then runs out along the tail.
    size, beats, delay = {'idle':(1., 4.25, .058), 'trot':(.82, 3.6, .055),
                          'run':(.7, 3.25, .052), 'sprint':(.57, 4.4, .043)}[gait]
    def pulse(lag, offset=0):
        u = (t-lag*delay)/(1-4.5*delay)
        if u <= 0 or u >= 1:
            return 0
        gain = bez(u, [(0,0), (.14,.64), (.32,1), (.61,.88), (.83,.49), (1,0)])
        return size*gain*wave(beats*(u-.064*wave(.5*u)) + offset)
    tuck = size*bez(t, [(0,0), (.108,1), (.24,.41), (.56,.35), (.78,-.24), (1,0)])
    def add(bone, *delta):
        rot(p, bone, *(np.asarray(p[bone]['rotation'])+delta))
    if standing:
        add('tail', 1.7*wave(t*.5)**2, 0, 0)
        add('body', 3*tuck, 3*pulse(1.3), 10*pulse(1.5))
        pos(p,'body', -1.6*tuck-.42*abs(pulse(1.6)), 0, .84*pulse(1.42))
        add('pelvis', -2*tuck, -4*pulse(1.55), 6*pulse(2)-8*pulse(1.5))
        for s,k in rig.sides:
            ground(p,k,True)
            ground(p,k,False)
    add('neck', 12*tuck+2*pulse(.33), 10*pulse(.55), 17*pulse(.72))
    add('head', -5*tuck+4*pulse(.03,.25), 13*pulse(0), 31*pulse(.08))
    add('jaw', 3*tuck+5*abs(pulse(.76)))
    for s,k in rig.sides:
        add('ear'+k, -12*tuck+s*12*pulse(.64), s*6*tuck+11*pulse(.68+s*.08), 19*pulse(.65))
    for i,bone in enumerate(('tail','tail_2','tail_3','tail_4')):
        add(bone, (6 if i<2 else -6)*tuck+(1 if standing else 2)*pulse(2.2+i*.71,.22),
            (7+3*i)*pulse(2.2+i*.71), 4*pulse(2+i*.65))
    return p


def dry(gait, laps):
    name = 'dry_'+gait
    duration = round(rig.gaits[gait][0]*laps,2) if laps else 1.65
    cycle(name, duration, max(100,laps*40), lambda t: shake(t,gait,laps), False)
    clip = rig.clips[prefix+name]
    bbclip = rig.bb['animations'][-1]
    clip['loop'] = False
    bbclip['loop'] = 'once'
    if not laps:
        return
    # Repeat the original reduced contact curves verbatim. Re-reducing across
    # the boundary can shift the first and last keys of the contact interval.
    source = original['animations'][prefix+gait]
    period = source['animation_length']
    bbgait = next(a for a in rig.bb['animations'] if a['name'] == prefix+gait)
    for bone, channels in source['bones'].items():
        if bone.startswith(('head','jaw','ear','neck','tail')):
            continue
        for channel, keys in channels.items():
            clip['bones'][bone][channel] = keys if isinstance(keys,list) else {
                str(round(float(time)+lap*period,5)): v
                for lap in range(laps) for time,v in keys.items()}
        node = rig.uid(bone)
        frames = bbclip['animators'][node]['keyframes'] = []
        for frame in bbgait['animators'][node]['keyframes']:
            keys = channels[frame['channel']]
            for lap in range(laps if isinstance(keys,dict) else 1):
                if lap and frame['time']==0:
                    continue
                time = round(frame['time']+lap*period,5)
                frames.append(dict(frame, time=time, uuid=rig.uid(name+frame['uuid']+str(lap))))


def build():
    rig.clips.clear()
    rig.bb = json.loads((rig.out/'hyde_motion.bbmodel').read_bytes())
    rig.bb['name'] = 'Hyde • Motion 04'
    cycle('swim',.9,48,lambda t:paddle(t,False))
    cycle('swim_idle',2.4,88,lambda t:paddle(t,True))
    for direction, seconds, frames in [('up',.4,48),('idle',3.2,64),('down',.4,48),
                                       ('left',.35,48),('right',.35,48)]:
        cycle('climb'+('' if direction=='up' else '_'+direction),seconds,frames,
              lambda t:wall(t,direction))
    for gait,laps in [('idle',0),('trot',2),('run',2),('sprint',3)]:
        dry(gait,laps)
    cycle('exhausted_extreme',2.2,88,collapse)
    result = deepcopy(original)
    result['animations'].update(rig.clips)
    assert len(result['animations']) == len(rig.bb['animations']) == 37
    return result


if __name__ == '__main__':
    cli = argparse.ArgumentParser()
    cli.add_argument('--publish', action='store_true')
    args = cli.parse_args()
    data = build()
    project.mkdir(exist_ok=True)
    (project/'hyde_motion_04.bbmodel').write_text(json.dumps(rig.bb,ensure_ascii=False),encoding='utf8')
    output = project/asset.name
    output.write_text(json.dumps(data,indent=2),encoding='utf8')
    if args.publish:
        current = json.loads(asset.read_bytes())
        assert all(current['animations'][n]==v for n,v in original['animations'].items())
        assert current['animations'].keys() <= data['animations'].keys()
        shutil.copyfile(output,asset)

