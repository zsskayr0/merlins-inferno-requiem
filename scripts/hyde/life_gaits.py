"""Strides, leaps and falls with a build of their own, derived from the approved gaits.

Stride length, duty clock and duration stay what they were, so the game's cadence (distance per cycle) still matches and
planted paws do not slide. What changes is how the body carries itself over them.
"""
import math

import numpy as np

import basalt_motion as rig
from basalt_motion import bez, ground, pos, rot, wave
from life_rig import CLIPS, ONLY

TAIL = ('tail', 'tail_2', 'tail_3', 'tail_4')
MEANS = {}


def record(name, seconds, count, fn, loop=True, note=''):
    if ONLY and name not in ONLY:
        return
    rig.cycle(name, seconds, count, fn, loop)
    CLIPS[name] = dict(ticks=round(seconds * 20), loop=loop, note=note)


def mean(name):
    """Where each bone of a gait sits on average: a style changes the swing around it."""
    if name not in MEANS:
        frames = [rig.gait(i / 40, name) for i in range(40)]
        MEANS[name] = {b: {c: np.mean([f[b][c] for f in frames], axis=0) for c in frames[0][b]}
                       for b in ('body', 'pelvis', 'neck', 'head') + TAIL}
    return MEANS[name]


def leg(p, k, side, fore, t, duty, stride, high, out=0., flare=.5, reach=None):
    """The approved step, with a duty and a track width of its own."""
    span = duty * stride
    if t < duty:
        z, lift, toe = t * stride - span / 2, 0, 0
    else:
        u = (t - duty) / (1 - duty)
        z = span * float(bez(u, [(0, .5), (.11, .57), (.36, .24), (.72, -.49), (.89, -.57), (1, -.5)]))
        lift = high * float(bez(u, [(0, 0), (.19, .64), (.38, 1), (.68, .72), (.87, .28), (1, 0)]))
        toe = high * float(bez(u, [(0, 0), (.15, 3), (.39, 5.2), (.6, 1), (.78, -2.2), (1, 0)]))
        out *= 1 + flare * math.sin(math.pi * u)
        if min(high, reach or high) > 4.5:
            # A higher step does not reach further: the limb is already as long as it gets.
            burst = min(high, reach or high) - 4.5
            if fore:
                z -= burst * 2.45 * float(bez(u, [(0, 0), (.56, 0), (.78, 1), (1, 0)]))
            else:
                push = float(bez(u, [(0, 0), (.17, 1), (.39, 0)]))
                z += burst * 3.55 * push
                toe += burst * 16 * push
                lift += burst * 1.4 * push
    ground(p, k, fore, z, lift, toe, offset=side * out, blade=z * (.30 if fore else .17))


STYLES = {
    'fluid': dict(swing=.55, bob=.72, sink=.1, high=.94, duty=0, out=-.35, calm=.42, neck=-3.5, lift=2, wag=1.15, jaw=-2),
    'heavy': dict(swing=1.45, bob=1.3, sink=-.75, high=.72, duty=.045, out=.75, calm=1.5, neck=5, lift=-5, wag=.65, jaw=2),
}


def styled(t, name, style):
    v = STYLES[style]
    _, duty, stride, high, contacts = rig.gaits[name]
    p = rig.gait(t, name)
    middle = mean(name)

    def about(bone, channel, by, add=(0, 0, 0)):
        m = middle[bone][channel]
        p[bone][channel] = (m + (np.array(p[bone][channel], float) - m) * np.array(by) + np.array(add)).tolist()

    about('body', 'rotation', [v['swing']] * 3)
    about('body', 'position', [v['swing'], v['bob'], 1], (0, v['sink'], 0))
    about('pelvis', 'rotation', [.5 + .5 * v['swing']] * 3)
    about('neck', 'rotation', [v['calm']] * 3, (v['neck'], 0, 0))
    about('head', 'rotation', [v['calm']] * 3, (-.7 * v['neck'], 0, 0))
    for i, b in enumerate(TAIL):
        about(b, 'rotation', [1 if style == 'fluid' else .8, v['wag'], 1], (v['lift'] * (1, .6, .2, 0)[i], 0, 0))
    p['jaw']['rotation'][0] = max(0, p['jaw']['rotation'][0] + v['jaw'])
    if style == 'heavy':
        # Every footfall is felt: a short give just after each fore contact.
        for c in contacts[:2]:
            u = (t - c) % 1
            dip = math.exp(-9 * u) * math.sin(min(1, u * 5) * math.pi)
            p['body']['position'][1] -= .7 * dip
            p['neck']['rotation'][0] += 4 * dip
    for i, (s, k) in enumerate(rig.sides):
        for j in range(2):
            leg(p, k, s, j == 0, (t - contacts[i + 2 * j]) % 1, duty + v['duty'], stride,
                high * (1 - .11 * j) * v['high'], v['out'])
    return p


# Extra height and width of each paw on each of the two strides.
ODD = {('_L', True): ((1.35, .7), (.85, -.5)), ('_R', True): ((.9, -.2), (1.45, 1.)),
       ('_L', False): ((.9, .9), (1.2, .1)), ('_R', False): ((1.3, .1), (.85, 1.1))}


def loose(t, name):
    """Two strides with no two steps alike: legs still learning, or never quite in step."""
    _, duty, stride, high, contacts = rig.gaits[name]
    u = 2 * t
    p = rig.gait(u % 1, name)
    sway, hop = wave(t), wave(t - .2)

    def add(bone, channel, by, plus):
        p[bone][channel] = (np.array(p[bone][channel], float) * by + plus).tolist()

    add('body', 'rotation', [1.15, 1.5, 1.5], [1.2 * hop, 1.8 * sway, 2.6 * sway])
    add('body', 'position', 1, [-.7 * sway, -.25 + .35 * hop, 0])
    add('pelvis', 'rotation', 1.25, [0, -3.5 * wave(t - .12), 2 * hop])
    add('neck', 'rotation', 1.2, [-3 + 3 * hop, 4 * wave(t - .3), 0])
    add('head', 'rotation', 1.2, [2 * wave(t - .35), 3 * wave(t - .4), 5 * wave(t - .25)])
    for i, b in enumerate(TAIL):
        add(b, 'rotation', 1, [0, (5, 6, 7, 10)[i] * wave(t - .12 * i), 0])
    for i, (s, k) in enumerate(rig.sides):
        for j in range(2):
            fore = j == 0
            phase = u - contacts[i + 2 * j]
            which = math.floor(phase + 1e-9) % 2
            up, wide = ODD[k, fore][which]
            following = ODD[k, fore][1 - which][1]
            f = (phase + 1e-9) % 1
            # The paw lands where this stride puts it and stays there until it lifts again.
            if f >= duty:
                wide += (following - wide) * float(bez((f - duty) / (1 - duty), [(0, 0), (1, 1)]))
            leg(p, k, s, fore, f, duty, stride, high * (1 - .11 * j) * up, wide, flare=0, reach=high * (1 - .11 * j))
    return p


def walks():
    """Walks with something on their mind."""
    _, duty, stride, high, contacts = rig.gaits['walk']

    def legs(p, t, up, out, extra=0., skip=None):
        for i, (s, k) in enumerate(rig.sides):
            for j in range(2):
                if skip != (k, j == 0):
                    leg(p, k, s, j == 0, (t - contacts[i + 2 * j]) % 1, duty + extra, stride, high * (1 - .11 * j) * up, out)

    def prowl(t):
        p = rig.gait(t, 'walk')
        x, y, _ = p['body']['position']
        pos(p, 'body', y * .5 - 2.3, 0, -x)
        # Head and shoulders carried on one line; the blades do the moving.
        rot(p, 'body', 2.2 + .4 * wave(2 * t), 3 * wave(t - .16), -3.4 * wave(t - .11))
        rot(p, 'neck', 19 - 1.2 * wave(2 * t - .15), -3.2 * wave(t - .18), 3 * wave(t - .12))
        rot(p, 'head', -18 - .6 * wave(2 * t), wave(t - .2), .6 * wave(t - .2))
        rot(p, 'jaw', 3 + wave(2 * t))
        for s, k in rig.sides:
            rot(p, 'ear' + k, 6 - 3 * wave(t + .25 * s), 3 * s)
        rig.tail(p, [-4 + wave(2 * t), -1, 1, 2], [a * wave(t - .14 * i) for i, a in enumerate((4, 4, 5, 8))])
        legs(p, t, .82, -.5, .05)
        return p
    record('walk_prowl', .95, 40, prowl, note='low, level and quiet; every paw placed')

    def nosing(t):
        u = 2 * t
        p = rig.gait(u % 1, 'walk')
        x, y, _ = p['body']['position']
        a, b, c = p['body']['rotation']
        d, e, f = p['pelvis']['rotation']
        pos(p, 'body', y - 1.5, 0, -x)
        rot(p, 'body', 5 + a * .7, b, c)
        rot(p, 'pelvis', -4 + d, e, f)
        rot(p, 'neck', 39 + 2 * wave(2 * u - .15) - 3 * wave(t + .2), 11 * wave(t - .05), 2 * wave(u - .15))
        rot(p, 'head', -3 + 1.6 * wave(4 * u) + 2 * wave(2 * u), 9 * wave(t - .12), 6 * wave(t - .2))
        rot(p, 'jaw', 2.2 + 1.2 * wave(4 * u - .2))
        for s, k in rig.sides:
            rot(p, 'ear' + k, 5 + 4 * wave(t + .3 * s), 8 * s * wave(t + .1))
        rig.tail(p, [3 + 2 * wave(2 * u - .12), 2, 1, -1], [v * wave(u - .14 * i) for i, v in enumerate((6, 6, 6, 9))])
        legs(p, u, .85, 0)
        return p
    record('walk_sniff', 1.9, 80, nosing, note='nose along the ground, following something')

    def limp(t):
        p = rig.gait(t, 'walk')
        # The left fore is off again early; the head goes up as it takes weight.
        f = (t - contacts[0]) % 1
        sore = float(bez(f, [(0, .2), (.12, 1), (.34, 0), (.62, -.7), (.82, -.4), (1, .2)]))
        rot(p, 'body', 2.4 - 2.6 * sore, 1.6 * wave(t - .16), -2.4 - 3.4 * sore)
        pos(p, 'body', -1.5 + .75 * sore, .3, -.9 - .5 * sore)
        rot(p, 'neck', 14 - 10 * sore, -2 * wave(t - .18), 2 * sore)
        rot(p, 'head', -9 + 3 * sore, -1, 3)
        rot(p, 'jaw', 11 + 3 * wave(2 * t - .3))
        for s, k in rig.sides:
            rot(p, 'ear' + k, -19 - 3 * sore, 9 * s, -6 * s)
        rig.tail(p, [-3.5, -1 + wave(2 * t), 1, 2], [a * wave(t - .14 * i) for i, a in enumerate((3, 4, 4, 6))])
        legs(p, t, .72, .4, .04, skip=('_L', True))
        short = .36
        span = short * stride
        if f < short:
            z, lift, toe = f * stride - span / 2, 0, 0
        else:
            u = (f - short) / (1 - short)
            z = span * float(bez(u, [(0, .5), (.15, .3), (.5, -.2), (.85, -.62), (1, -.5)]))
            lift = 3.1 * float(bez(u, [(0, 0), (.22, .9), (.6, 1), (.86, .4), (1, 0)]))
            toe = 26 * float(bez(u, [(0, 0), (.25, 1), (.7, .6), (1, 0)]))
        ground(p, '_L', True, z, lift, toe, offset=.2, blade=.2 * z)
        return p
    record('walk_limp', .95, 44, limp, note='spares the left foreleg; the head rises as it takes the weight')


def builds():
    for name in ('walk', 'trot', 'run', 'sprint'):
        seconds = rig.gaits[name][0]
        for style, note in (('fluid', 'spine quiet, head level, nothing wasted'),
                            ('heavy', 'wide and grounded, every footfall felt')):
            record(f'{name}_{style}', seconds, 40, lambda t: styled(t, name, style), note=note)
        record(f'{name}_loose', seconds * 2, 80, lambda t: loose(t, name), note='no two steps quite alike')


def airborne():
    def soar(t):
        # The approved leap reaching further: forelegs tucked, hind legs thrown out, throat up.
        p = rig.leap(t, False)
        e = float(bez(t, [(0, 0), (.4, 1), (1, .55)]))
        for b, d in (('body', -7), ('neck', -6), ('head', -4), ('jaw', 9), ('tail', 4), ('tail_2', 5)):
            p[b]['rotation'][0] += d * e
        for s, k in rig.sides:
            for b, d in (('front', -14 + 4 * s), ('forearm', -16), ('hand', 20), ('hind', 12 - 3 * s), ('foot', 12)):
                p[b + k]['rotation'][0] += d * e
        return p
    record('jump_high', .34, 14, soar, False, 'a full bound: forelegs folded to the chest, hind legs trailing')

    def plunge(t):
        p = rig.fall(t)
        rot(p, 'body', 14 + 3 * wave(t), 2 * wave(t - .1), 4 * wave(t + .2))
        rot(p, 'neck', -7 - 3 * wave(t), 5 * wave(t - .2))
        rot(p, 'jaw', 17 + 3 * wave(2 * t))
        for s, k in rig.sides:
            u = t + (.5 if s > 0 else 0)
            rot(p, 'ear' + k, 12 + 4 * wave(2 * t + .1 * s), s * 4)
            rot(p, 'front' + k, -34 + 13 * wave(u), 0, s * 24)
            rot(p, 'forearm' + k, 12 + 12 * wave(u - .2))
            rot(p, 'hand' + k, -4 + 12 * wave(u - .35), 0, -s * 12)
            rot(p, 'hind' + k, 16 + 14 * wave(u + .4), 0, s * 15)
            rot(p, 'shin' + k, 6 + 8 * wave(u + .2))
            rot(p, 'foot' + k, 14 + 6 * wave(u))
        rig.tail(p, [28, 14 + 6 * wave(t), -4 + 6 * wave(t - .2), -12 + 9 * wave(t - .38)],
                 [a * wave(t - .2 * i) for i, a in enumerate((11, 12, 13, 15))])
        return p
    record('fall_long', .9, 30, plunge, note='a long drop: legs searching for the ground, tail steering')


def build():
    walks()
    builds()
    airborne()
