"""Hyde's living repertoire: rest, appetite, affection, temper and play. Run from the repository root.

    python scripts/hyde/life_motion.py            # project and library under docs/hyde/model/14_life
    python scripts/hyde/life_motion.py --publish  # and into the mod's assets

The forty approved clips are taken from the current asset and written back untouched; only the clips authored here are
added or replaced. Strides and leaps are in life_gaits.py, the stance solver in life_rig.py, the .bbmodel in life_project.py.
"""
import argparse
import json
import math
from pathlib import Path

import numpy as np

import basalt_motion as rig
import life_gaits
from life_rig import act, bump, exact, inhale, osc, read, solve, stance

# ---------------------------------------------------------------- stances

STAND = read(rig.idle(0, 'idle'))
SIT = stance(body=(-22, 0, 0), at=(-5.6, 1.8, 0), hips=(22, 0, 0), neck=(6.4, 0, 0), head=(11.7, -3, 2.4), jaw=.3,
             ear_l=(-4, 9, -4), ear_r=(-4, -9, 4), tx=(14, 10, -13, -6), ty=(-18, -24, -19, -16.2),
             fl=(-1, 0, 1.4), fr=(-3, 0, 1.4), hl=(-5.45, 0, 2.2, 0, 0, -53), hr=(-6.55, 0, 2.2, 0, 0, -53))
LIE = stance(body=(1, 0, 0), at=(-10.3, 0, 0), hips=(-1, 0, 0), neck=(22.4, 0, 0), head=(-20.3, -2.4, 2.4), jaw=.3,
             ear_l=(-20, 9, -4), ear_r=(-20, -9, 4), tx=(14, 10, -13, -6), ty=(-18, -24, -19, -16.2),
             fl=(-9, 0, 1.4), fr=(-11, 0, 1.4), hl=(-5.45, 0, 2.2, 0, 0, -53), hr=(-6.55, 0, 2.2, 0, 0, -53))
# Sphinx: the same body, head up and taking things in.
WATCH = stance(LIE, body=(-3, 0, 0), hips=(3, 0, 0), neck=(-24, 0, 0), head=(17, 2.4, -2.4),
               ear_l=(19, 0, 0), ear_r=(19, 0, 0))
# Chin down on the forepaws.
CHIN = stance(LIE, body=(3.5, 0, 0), at=(-.2, 0, 0), hips=(-3.5, 0, 0), neck=(7, 4, 0), head=(-9, 3, 7),
              ear_l=(-8, 10, -8), ear_r=(-8, -10, 8), fl=(-1.5, 0, -2.2), fr=(1, 0, -1.6))


def limbs(s, toe='kfl kfr khl khr'.split()):
    """The angles a planted stance ends up with, as free limbs."""
    p = solve(s)
    out = {}
    for key in toe:
        k = '_L' if key[2] == 'l' else '_R'
        chain = ('front', 'forearm', None, 'hand') if key[1] == 'f' else ('hind', 'shin', 'hock', 'foot')
        a = [p[b + k]['rotation'][0] if b else 0 for b in chain]
        out[key] = np.array([a[0], p[chain[0] + k]['rotation'][2], *a[1:], 1.])
    return out


FOLDED = limbs(LIE)
# Flat on its left flank, limbs let go.
SIDE = exact(LIE, body=(0, 4, -80), at=(-9.6, 0, 2), hips=(-2, 3, -2), neck=(12, 2, -4), head=(-4, 0, -4), jaw=3,
             ear_l=(-14, 8, -10), ear_r=(-22, -10, 12), tx=(-4, -6, -6, -4), ty=(1, -2, -3, 1),
             kfl=(-40, -30, 34, 0, 26, 1), kfr=(-24, 14, 30, 0, 26, 1), khl=(-34, -26, 24, -16, 26, 1),
             khr=(-14, 12, 16, -12, 26, 1))
# Wound round itself, muzzle over the flank and the tail coming to meet it.
CURL = exact(LIE, body=(0, 8, -3), at=(-9.9, 0, -1), hips=(0, -40, 1), neck=(27, 46, 2), head=(-20, 42, 4), jaw=.2,
             ear_l=(-20, 10, -8), ear_r=(-24, -10, 8), tx=(16, 5, 1, 0), ty=(-36, -42, -42, -34),
             fl=(-3, 0, -.5), fr=(-6.5, 0, 1), khl=FOLDED['khl'] * [1, 0, 1, 1, 1, 1],
             khr=FOLDED['khr'] * [1, 0, 1, 1, 1, 1] + [-14, -6, 10, 0, 6, 0])
# Jaws at the ground between braced forepaws.
FEED = stance(STAND, body=(10, 0, 0), at=(-2.6, -.6, 0), hips=(-8, 0, 0), neck=(44, 0, 0), head=(-11, 0, 0), jaw=5,
              ear_l=(-10, 4, -4), ear_r=(-10, -4, 4), tx=(5, 3, 2, 0), fl=(-2.4, 0, 1.4), fr=(-1.2, 0, 1.6),
              hl=(.8, 0, .4), hr=(-.6, 0, .4))


# Legs kept gathered while the body goes over, so it does not climb onto them.
GATHERED = dict(kfl=(-56, -18, -34, 0, 62, 1), kfr=(-46, 2, -22, 0, 58, 1), khl=(-52, -8, 66, -72, 48, 1), khr=(-46, 0, 60, -60, 44, 1))


def between(a, b, u, **over):
    """Part way from one stance to another, with the given groups replaced."""
    return exact({k: a[k] + u * (b[k] - a[k]) for k in a}, **over)


def ears(*l, **other):
    """Both ears the same: pitch, then how far they splay."""
    pitch, splay = (*l, 0)[:2]
    return dict(ear_l=(pitch, .6 * splay, -splay), ear_r=(pitch, -.6 * splay, splay), **other)


def jolt(t, at, size, hertz=5, decay=7):
    """A knock at a moment that rings out."""
    return size * math.exp(-decay * (t - at)) * osc(t - at, hertz) if t > at else 0


def on(bases, name, *args, **kw):
    """The same head and shoulder work, played standing and also sitting or lying."""
    act(name, *args, base=STAND, **kw)
    for suffix, base in (('sit', SIT), ('lie', LIE)):
        if suffix in bases:
            act(f'{name}_{suffix}', *args, base=base, **kw)


# ---------------------------------------------------------------- quiet stances

def stances():
    def proud(t, s):
        s['neck'][1] += 4 * osc(t, 1 / 9) + 1.5 * osc(t, 2 / 9, .2)
        s['head'][1] += 5 * osc(t, 1 / 9, -.04)
        s['ty'] += np.array([3, 3, 4, 6]) * osc(t, 2 / 9, -.1)
    act('idle_proud', 9, [
        (0, {}), (3.1, dict(neck=(-1.5, 5, 0))), (4.4, dict(neck=(-1.5, 6, 0), head=(0, 3, 0))),
        (6.6, dict(neck=(1, -5, 0), head=(-1, -3, -2))), (9, {})],
        stance(STAND, body=(-2.6, 0, 0), at=(.35, -.5, 0), hips=(2.2, 0, 0), neck=(-10, 0, 0), head=(5, 0, 0),
               tx=(7, 4, 0, -2), fl=(-.9, 0, .5), fr=(.5, 0, .5), **ears(7, -2)),
        True, 3, over=proud, note='head high, chest out, a level stare')

    def lazy(t, s):
        s['ty'] += np.array([2, 4, 6, 9]) * osc(t, 2 / 10, -.1)
        s['jaw'][0] += .8
    act('idle_hipshot', 10, [
        (0, {}), (3.2, dict(neck=(3, 3, 0), head=(2, 3, 0), at=(-.1, 0, .2))),
        (6.4, dict(neck=(1, -4, 0), head=(1, -3, -2))), (10, {})],
        stance(STAND, body=(0, 1.5, 3), at=(-.5, 0, 1.1), hips=(0, -2, -5.5), hip_at=(-.4, 0), neck=(8, 0, -2), head=(0, 0, 2),
               ear_l=(-7, 12, -10), ear_r=(-5, -14, 12), tx=(-3, -2, 1, 2), hr=(-2.4, .9, -.3, 18, 0, 14), fl=(.4, 0, 0),
               fr=(-.6, 0, 0)),
        True, 2, 1.25, over=lazy, note='one hind leg let go, head low, slow breath')

    def tense(t, s):
        s['jaw'][0] += 4 * bump(t, 1.1, 2.4) + 5 * bump(t, 4.2, 5.2) + .5 * osc(t, 7) * bump(t, 1.1, 2.4)
        s['ty'] += np.array([4, 8, 13, 17]) * (bump(t, 2.6, 3.0, .4) - .7 * bump(t, 3.0, 3.4, .4) + .8 * bump(t, 5.4, 5.8, .4))
    act('idle_tense', 7, [
        (0, {}), (1.6, dict(neck=(1, -7, 0), head=(0, -5, 2), at=(-.2, 0, -.5))),
        (3.4, dict(neck=(2, -7, 0), head=(0, -6, 2), at=(-.2, 0, -.5))),
        (4.3, dict(neck=(-1, 8, 0), head=(0, 7, -2), at=(0, 0, .5))),
        (5.9, dict(neck=(0, 8, 0), head=(0, 7, -2), at=(0, 0, .5))), (7, {})],
        stance(STAND, body=(1.6, 0, 0), at=(-1.2, -.5, 0), hips=(-1.2, 0, 0), neck=(9, 0, 0), head=(-10, 0, 0), jaw=2.5,
               tx=(6, 3, -3, -5), fl=(-1.4, 0, 1.1), fr=(.2, 0, 1.1), hl=(.6, 0, .6), hr=(1.4, 0, .6), **ears(-13, 4)),
        True, 4, .8, over=tense, note='low and loaded, jaw working, tail lashing')

    def wary(t, s):
        s['ear_l'] += [6 * bump(t, .8, 2.4) - 20 * bump(t, 4.6, 6.0), 34 * bump(t, 4.5, 6.1), -8 * bump(t, 4.5, 6.1)]
        s['ear_r'] += [-18 * bump(t, 1.3, 2.7), -36 * bump(t, 1.2, 2.8), 8 * bump(t, 1.2, 2.8)]
    act('idle_wary', 8, [
        (0, {}), (.7, dict(neck=(-6, 17, 0), head=(-2, 13, 0), at=(.3, 0, .3))),
        (2.5, dict(neck=(-6, 19, 0), head=(-2, 14, 1), at=(.3, 0, .3))),
        (3.1, dict(neck=(3, 1, 0), head=(1, 0, 0))), (4.1, dict(neck=(4, -1, 0), head=(2, -2, 0))),
        (4.7, dict(neck=(-5, -20, 0), head=(-2, -14, -1), at=(.3, .2, -.4))),
        (6.7, dict(neck=(-5, -18, 0), head=(-2, -13, -1), at=(.3, .2, -.4))), (8, {})],
        stance(STAND, body=(-.6, 0, 0), at=(-.9, .9, 0), hips=(.8, 0, 0), neck=(6, 0, 0), head=(-7, 0, 0),
               tx=(-9, -5, -2, 0), fl=(-.6, 0, .2), fr=(1, 0, .2), **ears(8)),
        True, 4, .7, over=wary, note='weight back, tail low, head and ears never both at rest')

    def ragged(t, s):
        s['jaw'][0] += 5 * osc(t, 5 / 3.2, .1)
        s['at'][2] += .22 * osc(t, 2 / 3.2) + .1 * osc(t, 13 / 3.2)
        s['fl'][1] += .5 * osc(t, 3 / 3.2)
    act('wounded', 3.2, [
        (0, {}), (1.2, dict(neck=(3, 4, 0), head=(-2, 4, 0))), (2.1, dict(neck=(-2, 5, 0), head=(0, 5, -2))), (3.2, {})],
        stance(STAND, body=(2.6, 0, 4.5), at=(-2.2, .3, -1.3), hips=(-2, 0, -3), neck=(17, -2, -3), head=(-12, 0, 5), jaw=10,
               tx=(-8, -4, 0, 2), fl=(-2.2, 1.5, -.4, 26), fr=(-.4, 0, 1.6), hl=(1, 0, .8), hr=(-.8, 0, .9), **ears(-19, 8)),
        True, 5, 1.5, over=ragged, note='a foreleg kept off the ground, still facing the threat')

    def brace(t, s):
        s['at'][2] += .7 * osc(t, 1 / 2.8)
        s['body'][2] += 1.6 * osc(t, 1 / 2.8, .05)
        s['neck'][1] += 4 * osc(t, 1 / 2.8, -.1)
        s['jaw'][0] += 2.5 * osc(t, 3 / 2.8) + .7 * osc(t, 25 / 2.8)
        s['ty'] += np.array([5, 8, 10, 13]) * osc(t, 2 / 2.8, -.15)
    act('guard', 2.8, [(0, {}), (2.8, {})],
        stance(STAND, body=(3, 0, 0), at=(-2.4, .4, 0), hips=(-2, 0, 0), neck=(10, 0, 0), head=(-13, 0, 0), jaw=11,
               tx=(12, 6, -4, -8), fl=(-2.6, 0, 1.6), fr=(-.4, 0, 1.6), hl=(1.8, 0, 1), hr=(.6, 0, 1), **ears(-19, 5)),
        True, 3, .9, over=brace, note='squared up, weight rocking, ready to go')

    def panting(t, s):
        beat = osc(t, 2.5)
        s['jaw'][0] += 6 * beat
        s['at'][0] += .2 * beat
        s['neck'][0] -= 1.2 * beat
        s['body'][0] -= .5 * beat
    act('pant', 2.4, [(0, {}), (1.1, dict(neck=(2, 5, 0), head=(0, 4, 0))), (2.4, {})],
        stance(STAND, body=(1.4, 0, 0), at=(-.5, 0, 0), neck=(5, 0, 0), head=(-5, 0, 0), jaw=14, fl=(-.6, 0, .4),
               fr=(.5, 0, .4), **ears(-9, 6)),
        True, over=panting, note='getting its wind back on its feet')

    # Spent. These two take the place of the first exhausted clips, which were one short even heave.
    SPENT = stance(STAND, body=(4.5, 0, 0), at=(-1.7, -.3, 0), hips=(-3, 0, 0), neck=(20, 0, 0), head=(-7, 0, 0), jaw=15,
                   tx=(-10, -6, -2, 2), fl=(-1.3, 0, 1.1), fr=(-.5, 0, 1.2), hl=(.6, 0, .4), hr=(-.3, 0, .5), **ears(-13, 10))
    DONE = stance(STAND, body=(9, 0, 0), at=(-4.4, -.8, 0), hips=(-7, 0, 0), neck=(17, 0, 0), head=(-4, 0, 0), jaw=19,
                  tx=(-16, -10, -4, 2), fl=(-2.2, 0, 2.6), fr=(-1.2, 0, 2.8), hl=(1, 0, .9), hr=(-.2, 0, 1), **ears(-20, 14))

    def gather(a, b, steps, more):
        """From one stance up to a taller one: the forepaws come in under it one at a time, each as the weight leaves it."""
        (l0, l1), (r0, r1) = steps
        keys = [(0, {}, a)]
        for t, u, left, right, lift in ((l0, .08, 0, 0, None), ((l0 + l1) / 2, .3, .5, 0, 'fl'), (l1, .5, 1, 0, None),
                                        (r0, .6, 1, 0, None), ((r0 + r1) / 2, .78, 1, .5, 'fr'), (r1, .92, 1, 1, None)):
            feet = dict(fl=a['fl'] + left * (b['fl'] - a['fl']), fr=a['fr'] + right * (b['fr'] - a['fr']))
            if lift:
                feet[lift] = feet[lift] + np.pad([0, 1., 0, 12], (0, len(feet[lift]) - 4))
            keys.append((t, more.get(t, {}), between(a, b, u, **feet)))
        return keys

    def lifting(seconds, depth, ends):
        """Still blowing on the way up, less with every breath; `ends` is where the mouth finally shuts."""
        def over(t, s):
            ease = 1 - bump(t, ends - .7, seconds + 1, .7) if ends else 1
            air = .5 - .5 * math.cos(2 * math.pi * 1.25 * t)
            inhale(s, depth * (.4 + .6 * ease) * air)
            s['jaw'][0] += 6 * ease * (1 - air)
            s['neck'][0] -= 2 * ease * air
            # Whichever forepaw is in the air, the shoulders lean off it.
            lean = s['fr'][1] - s['fl'][1]
            s['at'][2] += .6 * lean
            s['body'][2] += 2.2 * lean
            s['hips'][2] -= 1.2 * lean
        return over
    act('exhausted_ease', 2.4, gather(DONE, SPENT, ((.5, .95), (1.25, 1.7)), {
            .5: dict(neck=(4, 0, 0), head=(-3, 0, 0)), .95: dict(neck=(7, 2, 0), head=(-3, 0, 2)),
            1.25: dict(neck=(6, 0, 0), head=(-2, 0, 0)), 1.7: dict(neck=(3, -2, 0), head=(0, 0, -2))}) + [(2.4, {}, SPENT)],
        SPENT, over=lifting(2.4, 2, 0), trail=1.2,
        note='gets its forelegs back under it and its chest off the ground, the head the last thing to follow')
    act('exhausted_recover', 3, gather(SPENT, STAND, ((.7, 1.1), (1.35, 1.75)), {
            .7: dict(neck=(-2, 0, 0), jaw=-4, **ears(4)), 1.1: dict(neck=(2, 3, 0), head=(-2, 2, 0), jaw=-6),
            1.35: dict(neck=(1, 3, 0), head=(-2, 3, 0), jaw=-5), 1.75: dict(neck=(-3, 0, 0), head=(-2, 0, 0), jaw=-2)}) + [
            (2.2, dict(neck=(-7, -2, 0), head=(3, -2, 0), at=(.35, -.2, 0), body=(-1.2, 0, 0), jaw=1, **ears(6)), STAND),
            (2.6, dict(neck=(-3, 0, 0), head=(-3, 0, 0), jaw=-.5, **ears(3)), STAND), (3, {}, STAND)],
        STAND, over=lifting(3, 1.5, 2.3), trail=1.2,
        note='its breathing slows, the forepaws come back under it and the head comes up for one long breath')

    def spent(t, s, T=5.4, count=7):
        swallow = bump(t, 3.3, 4.05, .3)
        air = .5 - .5 * math.cos(2 * math.pi * (t * count / T + .1 * osc(t, 1 / T)))
        # No two breaths the same depth, and it has to stop breathing to swallow.
        depth = (1 + .3 * osc(t, 1 / T, .15) + .18 * osc(t, 2 / T, .4)) * (1 - .85 * swallow)
        inhale(s, 1.7 * depth * air)
        s['jaw'][0] += 7 * depth * (1 - air) - 13 * swallow
        s['neck'][0] += -2.2 * depth * air - 7 * swallow
        s['head'][0] += 1.5 * depth * air - 3 * swallow + jolt(t, 3.78, 5, 4, 10)
        s['at'][2] += .55 * osc(t, 1 / T, .1)
        s['body'][2] += 1.6 * osc(t, 1 / T, .06)
        s['hips'][2] -= 1.1 * osc(t, 1 / T)
        s['neck'][1] += 4 * osc(t, 1 / T, -.05)
        s['head'][1] += 3 * osc(t, 1 / T, -.12)
        s['head'][2] += 3 * osc(t, 1 / T, -.16) + 1.2 * osc(t, 2 / T, .3)
        s['ty'] += np.array([3, 5, 7, 10]) * osc(t, 1 / T, -.2)
        for ear in ('ear_l', 'ear_r'):
            s[ear][0] += 4 * depth * air
    act('exhausted', 5.4, [
        (0, {}), (1.9, {}), (2.12, dict(fl=(.5, .9, .1, 10))), (2.36, dict(fl=(1, 0, .2))), (4.5, dict(fl=(1, 0, .2))),
        (4.74, dict(fl=(.5, .8, .1, 10))), (5, {}), (5.4, {})],
        SPENT, True, over=spent, note='head hanging over spread forelegs, heaving, swaying, stopping only to swallow')

    def done(t, s, T=6.4, count=9):
        lift = bump(t, 4.1, 5.5, .35)
        air = .5 - .5 * math.cos(2 * math.pi * (t * count / T + .12 * osc(t, 1 / T, .3)))
        depth = (1 + .25 * osc(t, 1 / T, .4) + .2 * osc(t, 3 / T)) * (1 - .35 * lift)
        inhale(s, 2.3 * depth * air)
        s['at'][1] += .5 * depth * (air - .5)
        s['jaw'][0] += 8 * depth * (1 - air)
        s['neck'][0] -= 2.6 * depth * air
        s['head'][0] += 2 * depth * air
        # Legs that have nothing left: worst just before one of them gives.
        shake = .35 + .65 * bump(t, .5, 1.5, .4) + .4 * bump(t, 5.3, 6.2, .4)
        s['at'][0] += .16 * shake * osc(t, 58 / T)
        s['fl'][2] += .22 * shake * osc(t, 61 / T)
        s['fr'][2] += .22 * shake * osc(t, 53 / T, .3)
        s['body'][2] += .7 * shake * osc(t, 29 / T) + 1.4 * osc(t, 1 / T)
        s['at'][2] += .5 * osc(t, 1 / T, .04)
        s['head'][2] += 4 * osc(t, 1 / T, -.12)
        s['neck'][1] += 3 * osc(t, 1 / T, -.06)
        s['ty'] += np.array([2, 3, 5, 7]) * osc(t, 1 / T, -.2)
    act('exhausted_extreme', 6.4, [
        (0, {}), (1.12, {}),
        (1.34, dict(at=(-1.5, -.5, .8), body=(3, 0, -4.5), hips=(-2, 0, 3), neck=(-4, -3, 0), head=(-3, 0, 5), fl=(0, 0, .5, 14))),
        (1.56, dict(at=(-.7, -.1, .3), body=(1.2, 0, -1.8), neck=(-3, 0, 0), head=(-2, 0, 2))), (2.2, {}), (4, {}),
        (4.6, dict(neck=(-13, 5, 0), head=(-6, 4, 0), jaw=-9, at=(.5, .3, 0), **ears(9, -4))),
        (5.1, dict(neck=(-11, 6, 0), head=(-5, 5, -3), jaw=-7, at=(.4, .3, 0), **ears(6, -3))),
        (5.75, dict(neck=(2, 0, 0), head=(1, 0, 0), jaw=2, at=(-.3, -.2, 0))), (6.4, {})],
        DONE, True, over=done, trail=1.3,
        note='chest nearly on the ground, legs shaking; one gives and catches, the head tries to come up and cannot stay')


# ---------------------------------------------------------------- small things an animal does

def ambient():
    def look_ears(t, s):
        s['ear_l'][1] += 22 * bump(t, 1, 1.7)
        s['ear_r'][1] -= 24 * bump(t, 2.9, 3.7)
    on(('sit', 'lie'), 'look_around', 4.7, [
        (0, {}), (.55, dict(neck=(-5, 17, 0), head=(-2, 15, 3), body=(0, 1.5, 0), **ears(8))),
        (1.75, dict(neck=(-6, 20, 0), head=(-1, 18, 4), body=(0, 1.8, 0), **ears(8))),
        (2.35, dict(neck=(0, -9, 0), head=(3, -5, -1), **ears(3))),
        (2.75, dict(neck=(-5, -19, 0), head=(-3, -19, -4), body=(0, -1.6, 0), **ears(8))),
        (3.9, dict(neck=(-6, -21, 0), head=(-2, -18, -5), body=(0, -1.8, 0), **ears(8))), (4.7, {})],
        breaths=1, over=look_ears, note='takes in one side, then the other')

    def radar(t, s):
        s['ear_l'] += [-9 * bump(t, .9, 1.7), 40 * bump(t, .8, 1.8) - 14 * bump(t, 2.1, 2.8), -9 * bump(t, .8, 1.8)]
        s['ear_r'] += [-12 * bump(t, 1.6, 2.5), 10 * bump(t, .9, 1.5) - 42 * bump(t, 1.6, 2.6), 9 * bump(t, 1.6, 2.6)]
    on(('sit', 'lie'), 'listen', 3.3, [
        (0, {}), (.35, dict(neck=(-9, 3, 0), head=(0, 2, 5), jaw=-1, **ears(13))),
        (2.7, dict(neck=(-9, 4, 0), head=(0, 3, 7), jaw=-1, **ears(12))), (3.3, {})],
        over=radar, trail=.5, note='goes still; each ear searches on its own')

    def whiff(t, s):
        b = bump(t, .6, 1.5, .3) + bump(t, 1.8, 2.8, .3)
        s['head'][0] += 1.7 * osc(t, 4.2) * b
        s['jaw'][0] += (1.2 + 1.2 * osc(t, 4.2, .3)) * b
    act('sniff_air', 3.6, [
        (0, {}), (.6, dict(neck=(-12, 7, 0), head=(-15, 4, 2), body=(-1.5, 0, 0), **ears(-6))),
        (1.6, dict(neck=(-13, 9, 0), head=(-17, 6, 3), body=(-1.8, 0, 0), **ears(-6))),
        (2.0, dict(neck=(-13, -7, 0), head=(-19, -6, -3), body=(-2, 0, 0), at=(.2, -.4, 0))),
        (2.9, dict(neck=(-11, -9, 0), head=(-15, -7, -2), body=(-1.6, 0, 0), at=(.1, -.3, 0))), (3.6, {})],
        STAND, over=whiff, note='nose up, reads the wind from two sides')

    on(('sit',), 'head_tilt', 3, [
        (0, {}), (.3, dict(neck=(-4, 6, 0), head=(5, 5, 23), at=(0, -.4, 0), **ears(13))),
        (1.25, dict(neck=(-4, 7, 0), head=(5, 6, 25), at=(0, -.5, 0), **ears(13))),
        (1.6, dict(neck=(-5, 3, 0), head=(4, 1, -19), at=(0, -.6, 0), **ears(14))),
        (2.45, dict(neck=(-5, 2, 0), head=(4, 0, -21), at=(0, -.6, 0), **ears(13))), (3, {})],
        note='puzzling something out')

    def gape(t, s):
        s['jaw'][0] += 1.6 * osc(t, 6) * bump(t, 1.05, 1.9)
        s['head'][2] += 9 * osc(t, 4.4) * bump(t, 2.25, 2.85)
    on(('sit', 'lie'), 'yawn', 3, [
        (0, {}), (.5, dict(neck=(4, 0, 0), head=(2, 0, 0), jaw=4, **ears(-5))),
        (1.15, dict(neck=(-10, 2, 0), head=(-17, 0, 5), jaw=45, body=(-1.5, 0, 0), **ears(-26, 6))),
        (1.75, dict(neck=(-12, 3, 0), head=(-19, 0, 7), jaw=49, body=(-1.8, 0, 0), **ears(-30, 8))),
        (2.15, dict(neck=(-2, 1, 0), head=(-3, 0, 2), jaw=3, **ears(-10))), (3, {})],
        over=gape, note='a full gape, jaws snapping shut, a small shake after')

    def quiver(t, s):
        s['at'][0] += .12 * osc(t, 8) * bump(t, 1, 2)
        s['khl'][4] += 10 * osc(t, 7) * bump(t, 3.4, 4, .3)
    act('stretch', 5.2, [
        (0, {}),
        (.55, dict(body=(5, 0, 0), at=(-2.4, 1.6, 0), hips=(-2, 0, 0), neck=(-4, 0, 0), head=(-2, 0, 0), fl=(-4.5, 1.6, .5, 8), fr=(0, 0, .4))),
        (.95, dict(body=(11, 0, 0), at=(-4, 2.4, 0), hips=(-4, 0, 0), neck=(-12, 0, 0), head=(-8, 0, 0), jaw=8, tx=(12, 8, 2, -4),
                   fl=(-7.5, 0, .9), fr=(-5, 1.7, .6, 8))),
        (1.4, dict(body=(15, 0, 0), at=(-5.1, 3, 0), hips=(-5, 0, 0), neck=(-22, 0, 0), head=(-14, 0, 0), jaw=24, tx=(18, 12, 2, -6),
                   fl=(-8, 0, 1), fr=(-8, 0, 1), **ears(-18))),
        (2.0, dict(body=(16, 0, 0), at=(-5.5, 3.2, 0), hips=(-5, 0, 0), neck=(-24, 0, 0), head=(-15, 0, 0), jaw=27, tx=(20, 13, 2, -6),
                   fl=(-8, 0, 1), fr=(-8, 0, 1), **ears(-20))),
        (2.7, dict(body=(1, 0, 0), at=(-1, -2.2, -.6), neck=(-8, 0, 0), head=(2, 0, 0), jaw=2, tx=(2, 2, 0, 0), fl=(-5, 0, .5),
                   fr=(-5, 0, .5), hl=(1, .8, 0, 10))),
        (3.3, dict(body=(-4, 0, -3), at=(-.6, -4, -1.2), hips=(4, 0, -2), neck=(-12, 0, 0), head=(5, 0, 0), tx=(-4, 0, 2, 4),
                   fl=(-5, 0, .5), fr=(-5, 0, .5), khl=(46, 4, 4, -6, 52, 1))),
        (3.95, dict(body=(-4, 0, -3), at=(-.5, -4.2, -1.2), hips=(4, 0, -2), neck=(-13, 0, 0), head=(6, 0, 0), tx=(-4, 0, 2, 4),
                    fl=(-5, 0, .5), fr=(-5, 0, .5), khl=(50, 4, 2, -10, 60, 1))),
        (4.55, dict(at=(-.7, -1.6, 0), neck=(-3, 0, 0), fl=(-2.4, 1.2, .2, 6), fr=(-4, 0, .4), hl=(.8, .8, 0, 8))),
        (4.85, dict(at=(-.4, -.6, 0), fr=(-1.6, 1.2, .2, 6))), (5.2, {})],
        STAND, over=quiver, note='bows over the forelegs, then trails a hind leg')

    def rattle(t, s):
        def run(lag, size):
            return size * osc(t - lag, 5.4) * bump(t - lag, .25, 1.35, .3)
        s['head'][2] += run(0, 26)
        s['head'][1] += run(.03, 8)
        s['neck'][2] += run(.05, 13)
        s['body'][2] += run(.11, 6.5)
        s['hips'][2] += run(.17, 6) - run(.11, 5)
        s['at'][2] += run(.12, .6)
        for i in range(4):
            s['ty'][i] += run(.2 + .04 * i, 7 + 3 * i)
    act('shake_coat', 1.9, [
        (0, {}), (.25, dict(neck=(9, 0, 0), head=(4, 0, 0), at=(-1, 0, 0), fl=(0, 0, .5), fr=(0, 0, .5), **ears(-10))),
        (1.3, dict(neck=(6, 0, 0), head=(2, 0, 0), at=(-.8, 0, 0), fl=(0, 0, .5), fr=(0, 0, .5), tx=(5, 3, 0, 0), **ears(-8))), (1.9, {})],
        STAND, over=rattle, trail=1.3, note='a shake that starts at the skull and leaves by the tail')

    def rake(t, s):
        for a, b in ((.75, 1.75), (2.05, 3.05)):
            g = bump(t, a, b, .2)
            s['khl'][0] += 5 * osc(t, 6.5) * g
            s['khl'][2] += 16 * osc(t, 6.5, .12) * g
            s['khl'][4] += 12 * osc(t, 6.5, .3) * g
            s['head'][2] += 2.5 * osc(t, 6.5, .2) * g
            s['body'][2] += .7 * osc(t, 6.5) * g
    act('scratch_sit', 4, [
        (0, {}),
        (.6, dict(body=(2, 6, 9), at=(.6, .4, -2.2), hips=(0, 4, 4), neck=(6, 22, 10), head=(6, 16, 26), jaw=3, ear_l=(-10, 0, 0),
                  khl=(-56, 50, -44, 40, 20, 1), hr=(0, 0, 1.2))),
        (1.8, dict(body=(2, 7, 10), at=(.6, .4, -2.4), hips=(0, 4, 4), neck=(8, 26, 12), head=(8, 18, 30), jaw=7, ear_l=(-14, 0, 0),
                   khl=(-61, 55, -60, 50, 20, 1), hr=(0, 0, 1.2))),
        (3.1, dict(body=(2, 7, 10), at=(.6, .4, -2.4), hips=(0, 4, 4), neck=(4, 24, 10), head=(4, 18, 26), jaw=5, ear_l=(-12, 0, 0),
                   khl=(-59, 55, -56, 48, 20, 1), hr=(0, 0, 1.2))),
        (3.5, dict(body=(0, 2, 3), at=(0, 0, -.8), neck=(0, 8, 3), head=(0, 6, 8), khl=(-50, 34, 10, -20, 30, .5))), (4, {})],
        SIT, over=rake, note='hind claws at the ribs behind the shoulder, in two bouts')

    act('shift_paws', 2.7, [
        (0, {}), (.4, dict(at=(-.2, 0, -1.2), body=(0, 0, -1.5), neck=(2, -3, 0), fl=(-.6, 2, 0, 16))),
        (.75, dict(at=(-.35, 0, -.4), body=(0, 0, -.5), neck=(3, -2, 0))),
        (1.1, dict(at=(-.2, .2, .5), hips=(0, 0, 2.4), neck=(1, 2, 0))),
        (1.5, dict(at=(-.2, .3, 1.2), hips=(0, 2, 3.6), neck=(0, 4, 0), hr=(.4, 1.6, 0, 20, 0, 6))),
        (1.9, dict(at=(-.4, .1, .5), hips=(0, 0, 1), neck=(2, 2, 0))), (2.7, {})],
        STAND, breaths=1, deep=.7, note='treads a forepaw, then the opposite hind')

    def lap(t, s):
        g = bump(t, .9, 3.7, .12)
        s['head'][0] += 5.5 * osc(t, 1.7) * g
        s['head'][2] += 3 * osc(t, 1.7, .2) * g
        s['jaw'][0] += (6 + 5 * osc(t, 1.7, .25)) * g
    act('lick_paw_lie', 4.4, [
        (0, {}),
        (.8, dict(body=(0, -2, 0), at=(.2, 0, .5), neck=(4, -13, 0), head=(12, -13, -7), fr=(4.6, 2.2, -1.4, -22), ear_l=(4, 0, 0), ear_r=(-6, 0, 0))),
        (2.2, dict(body=(0, -2, 0), at=(.2, 0, .5), neck=(5, -14, 0), head=(14, -15, -11), fr=(4.8, 2.7, -1.6, -26), ear_l=(6, 0, 0), ear_r=(-8, 0, 0))),
        (3.7, dict(body=(0, -2, 0), at=(.2, 0, .5), neck=(4, -13, 0), head=(12, -12, -5), fr=(4.4, 2.2, -1.4, -20), ear_l=(2, 0, 0), ear_r=(-6, 0, 0))),
        (4.4, {})], LIE, over=lap, note='cleans a forepaw, slow even strokes')

    act('paw_ground', 2.5, [
        (0, {}), (.35, dict(neck=(12, 4, 0), head=(-8, 0, 0), jaw=6, at=(-.8, .3, -1.1), fl=(-4.6, 2.8, .4, 10), **ears(-12))),
        (.5, dict(neck=(14, 4, 0), head=(-9, 0, 0), jaw=8, at=(-1, 0, -1), fl=(-5, 0, .4), **ears(-14))),
        (.85, dict(neck=(13, 3, 0), head=(-9, 0, 0), jaw=9, at=(-1.2, -.7, -1), fl=(3.4, .15, .4, 14), **ears(-14))),
        (1.15, dict(neck=(13, 4, 0), head=(-8, 0, 0), jaw=7, at=(-.8, .3, -1.1), fl=(-4.4, 2.6, .4, 10), **ears(-14))),
        (1.3, dict(neck=(15, 4, 0), head=(-9, 0, 0), jaw=8, at=(-1, 0, -1), fl=(-4.8, 0, .4), **ears(-14))),
        (1.7, dict(neck=(12, 2, 0), head=(-10, 0, 0), jaw=12, at=(-1.2, -.7, -1), fl=(3.4, .15, .4, 14), **ears(-16))),
        (2.05, dict(neck=(4, 0, 0), head=(-5, 0, 0), jaw=5, at=(-.4, 0, -.5), fl=(1, 1.4, .2, 12))), (2.5, {})],
        STAND, note='rakes the ground twice with a forepaw')

    act('head_toss', 1.5, [
        (0, {}), (.25, dict(neck=(12, 0, 0), head=(8, 0, -4), at=(-.8, 0, 0), jaw=2)),
        (.55, dict(neck=(-20, 5, 0), head=(-14, 4, 17), at=(.5, -.6, 0), body=(-2.5, 0, 0), jaw=12, **ears(-10))),
        (.82, dict(neck=(3, -3, 0), head=(4, -2, -11), jaw=5)), (1.08, dict(neck=(-6, 0, 0), head=(-3, 0, 5), jaw=2)), (1.5, {})],
        STAND, trail=1.5, note='throws its head, spare energy')


# ---------------------------------------------------------------- the young at play

def play():
    def wag(t, s):
        g = bump(t, .25, 2.2, .2)
        s['ty'] += np.array([13, 12, 13, 18]) * osc(t, 2.3) * g
        s['hips'][1] += 3 * osc(t, 2.3, .1) * g
    paws = dict(fl=(-6, 0, 1.6), fr=(-6, 0, 1.6))
    act('play_bow', 2.6, [
        (0, {}), (.3, dict(body=(13, 0, 0), at=(-5, 1.6, 0), hips=(-4, 0, 0), neck=(-20, 0, 0), head=(-5, 0, 0), jaw=9, tx=(26, 14, 4, 0), **paws, **ears(9))),
        (1.05, dict(body=(14, 2, 2), at=(-5.4, 1.8, .6), hips=(-4, 0, 0), neck=(-20, 9, 0), head=(-5, 6, 11), jaw=12, tx=(28, 14, 4, 0), **paws, **ears(10))),
        (1.75, dict(body=(13, -2, -2), at=(-5.2, 1.6, -.6), hips=(-4, 0, 0), neck=(-20, -10, 0), head=(-5, -6, -11), jaw=10, tx=(28, 14, 4, 0), **paws, **ears(10))),
        (2.1, dict(body=(-5, 0, 0), at=(-.3, 1, 0), hips=(3, 0, 0), neck=(-4, 0, 0), jaw=6, tx=(12, 6, 0, 0), fl=(-3.4, 2.4, .6, 14), fr=(-3, 2.8, .6, 14))),
        (2.6, {})], STAND, over=wag, note='chest down, rump up, daring somebody to play')

    def wiggle(t, s):
        g = bump(t, .35, .95, .2)
        s['hips'][1] += 8 * osc(t, 4) * g
        s['ty'] += np.array([10, 10, 12, 14]) * osc(t, 4, -.1) * g
    act('pounce', 2.3, [
        (0, {}), (.4, dict(body=(5, 0, 0), at=(-4.6, 1, 0), hips=(-2, 0, 0), neck=(5, 0, 0), head=(-9, 0, 0), tx=(8, 4, 0, 0), hl=(1, 0, .5), hr=(.4, 0, .5), **ears(12))),
        (.95, dict(body=(6, 0, 0), at=(-5.2, 1.4, 0), hips=(-2, 0, 0), neck=(6, 0, 0), head=(-10, 0, 0), tx=(8, 4, 0, 0), hl=(1, 0, .5), hr=(.4, 0, .5), **ears(13))),
        (1.18, dict(body=(-13, 0, 0), at=(2.6, -2, 0), hips=(-8, 0, 0), neck=(22, 0, 0), head=(6, 0, 0), jaw=8, tx=(18, 12, 4, 0), fl=(-5, 7, 0, 34), fr=(-5, 7, 0, 34), hl=(3, 2, .5, 34), hr=(3, 2, .5, 34))),
        (1.4, dict(body=(10, 0, 0), at=(-1, -3, 0), hips=(-10, 0, 0), neck=(28, 0, 0), head=(6, 0, 0), jaw=12, tx=(22, 14, 4, 0), fl=(-7, 1.6, -1.6, -6), fr=(-7, 1.6, -1.6, -6), hl=(1, 2.6, .5, 20), hr=(1, 2.6, .5, 20))),
        (1.55, dict(body=(11, 0, 0), at=(-4.6, -1.6, 0), hips=(-7, 0, 0), neck=(24, 0, 0), head=(2, 0, 0), jaw=3, tx=(16, 8, 0, 0), fl=(-7, 0, -1.6), fr=(-7, 0, -1.6))),
        (1.95, dict(body=(8, 0, 0), at=(-3.4, -.6, 0), hips=(-5, 0, 0), neck=(24, 5, 0), head=(4, 0, 12), tx=(10, 4, 0, 0), fl=(-5, 0, -1.4), fr=(-5, 0, -1.4), **ears(10))),
        (2.3, {})], STAND, over=wiggle, note='stalks nothing, springs on it, looks under its paws')


# ---------------------------------------------------------------- lying down, sleeping, getting up

def rest():
    act('sit_down', 1.35, [
        (0, {}, STAND), (.25, dict(neck=(5, 0, 0), head=(2, 0, 0), at=(-.5, .5, 0), hl=(-1, .9, .2, 8)), STAND),
        (.5, dict(body=(-7, 0, 1.5), at=(-2, 1.5, .5), hips=(4, 0, 0), neck=(3, 0, 0), hl=(-4.4, 0, 1.4, 0, 0, -24), hr=(-2, 1.1, .6, 8, 0, -8), tx=(4, 4, 0, 0)), STAND),
        (.82, dict(body=(5, 0, 1), at=(1.2, .3, 0), hips=(-5, 0, 0), neck=(5, 0, 0), head=(-4, 0, 0)), SIT),
        (1.02, dict(body=(-1, 0, 0), at=(-.45, .2, 0), hips=(1, 0, 0), neck=(-4, 0, 0), head=(2, 0, 0)), SIT), (1.35, {}, SIT)],
        STAND, note='hind feet step under, haunches drop and give')
    act('sit_rise', 1.15, [
        (0, {}, SIT), (.25, dict(body=(4, 0, 0), at=(-.3, -1.6, 0), hips=(-2, 0, 0), neck=(9, 0, 0), head=(-4, 0, 0)), SIT),
        (.6, dict(body=(3, 0, -1), at=(-.9, -1.9, -.4), hips=(-3, 0, 0), neck=(6, 0, 0), head=(-3, 0, 0), hl=(-3, 0, 1, 0, 0, -16), hr=(-2, 1, .6, 14, 0, -8), fr=(-2, 0, .6), fl=(-1, 0, .6)), STAND),
        (.86, dict(at=(-.3, -.7, .2), neck=(2, 0, 0), hl=(-.6, .9, .2, 12), fr=(-.8, 0, .2)), STAND), (1.15, {}, STAND)],
        STAND, note='leans into the forelegs, then the rump comes up')
    act('lie_down', 1.75, [
        (0, {}, SIT), (.35, dict(body=(5, 0, -1.5), at=(-.8, .6, -.8), hips=(-5, 0, 0), neck=(7, 0, 0), head=(2, 0, 0), fl=(-4, 1.7, .4, 8)), SIT),
        (.6, dict(body=(10, 0, 1), at=(-1.9, 1, .4), hips=(-10, 0, 0), neck=(9, 0, 0), fl=(-8, 0, .4), fr=(-2, 1, .4, 6)), SIT),
        (.9, dict(body=(-5, 0, .5), at=(2.6, .4, 0), hips=(5, 0, 0), neck=(-14, 0, 0), head=(8, 0, 0)), LIE),
        (1.18, dict(body=(1, 0, 0), at=(-.35, 0, 0), hips=(-1, 0, 0), neck=(-9, 0, 0), head=(7, 0, 0)), LIE),
        (1.75, {}, LIE)], SIT, note='forepaws walk out, the chest follows, a breath let go')
    act('lie_rise', 1.7, [
        (0, {}, LIE), (.3, dict(neck=(-20, 0, 0), head=(15, 0, 0), fl=(3, .8, 0, 8), **ears(16)), LIE),
        (.65, dict(body=(-11, 0, 1.5), at=(3.4, 1, .7), hips=(11, 0, 0), neck=(-12, 0, 0), head=(6, 0, 0), fl=(5.6, 0, -.6), fr=(5, 1.2, 0, 8), **ears(12)), LIE),
        (1.0, dict(body=(0, 0, -1), at=(-3.3, -.9, -.6), neck=(6, 0, 0), head=(-2, 0, 0), fl=(-3, 0, .6), fr=(-3, 0, .6), hl=(-3.4, 0, 1.2, 0, 0, -20), hr=(-3.8, 0, 1.2, 0, 0, -22)), STAND),
        (1.3, dict(body=(1, 0, 0), at=(-.6, -.8, .3), neck=(3, 0, 0), fl=(-1.4, 0, .3), fr=(-.8, .9, .2, 10), hl=(-1, .7, .3, 10), hr=(-2, 0, .6, 0, 0, -8)), STAND),
        (1.7, {}, STAND)], STAND, note='head first, then the forelegs, then the heavy end')

    def scan(t, s):
        s['ear_l'][1] += 26 * bump(t, 1.4, 2.4) - 12 * bump(t, 6.2, 6.9)
        s['ear_r'][1] -= 28 * bump(t, 4.6, 5.8)
        s['ty'][2:] += np.array([4, 9]) * osc(t, .25, -.2)
    act('lie_watch', 8, [
        (0, {}), (1.2, dict(neck=(-1, 12, 0), head=(0, 10, 2))), (3.1, dict(neck=(-1, 14, 0), head=(0, 11, 3))),
        (4.2, dict(neck=(2, -10, 0), head=(1, -9, -2))), (6.0, dict(neck=(1, -13, 0), head=(1, -10, -3))), (8, {})],
        WATCH, True, 3, .8, over=scan, note='on its belly, head up, keeping an eye on things')
    act('lie_chin', 7, [(0, {}), (2.6, dict(head=(0, 2, 2), ear_l=(5, 0, 0))), (4.4, dict(head=(0, -2, -1), ear_r=(7, 0, 0))), (7, {})],
        CHIN, True, 2, .9, note='chin on its paws, awake')
    act('doze_off', 4.2, [
        (0, {}, LIE), (.9, dict(neck=(3, 0, 0), head=(6, 1, 2), **ears(-3)), LIE),
        (1.5, dict(neck=(5, 1, 0), head=(9, 2, 4), **ears(-5, 3)), LIE),
        (1.75, dict(neck=(-5, 0, 0), head=(2, 0, 0), **ears(6)), LIE),
        (2.4, dict(neck=(-2, 0, 0), head=(3, 1, 2)), LIE), (3.3, dict(neck=(1.5, 0, 0)), CHIN), (3.6, dict(neck=(-.8, 0, 0)), CHIN),
        (4.2, {}, CHIN)], LIE, note='the head sinks, catches itself, and goes down')
    act('sleep_chin', 6.4, [(0, {}), (6.4, {})], stance(CHIN, neck=(.6, 0, 0), **ears(-5, 3)), True, 1, 2.3, note='asleep on its paws')

    def soft(t, s):
        s['neck'][2] += .8 * osc(t, 1 / 7, .1)
    act('sleep_side', 7, [(0, {}), (7, {})], SIDE, True, 1, 1.5, over=soft, note='flat out, flank rising and falling')
    act('sleep_curl', 6.6, [(0, {}), (6.6, {})], CURL, True, 1, 1.9, note='a ring of fur, breathing')
    act('wake', 2.9, [
        (0, {}, CHIN), (.35, dict(ear_l=(16, 12, 0), ear_r=(6, 0, 0)), CHIN), (.7, dict(ear_l=(10, 0, 0), ear_r=(18, -10, 0), neck=(-2, 0, 0)), CHIN),
        (1.25, dict(neck=(-19, 4, 0), head=(12, 2, 0), **ears(16)), LIE), (1.75, dict(neck=(-22, 8, 0), head=(8, 6, 4), jaw=2, **ears(17)), LIE),
        (2.15, dict(neck=(-20, -3, 0), head=(10, -4, -2), **ears(16)), LIE), (2.9, {}, LIE)],
        LIE, note='ears first, then the head comes up and finds its bearings')

    loose = exact(LIE, **FOLDED)
    half = between(loose, SIDE, .45, neck=(6, 0, 10), head=(-8, 0, 12), **GATHERED)
    act('roll_side', 2, [
        (0, {}, LIE), (.35, dict(body=(0, 0, 5), at=(.2, 0, -.6), neck=(-8, 4, 4), head=(4, 4, 4)), LIE), (.95, {}, half),
        (1.35, dict(at=(.2, 0, 0), neck=(-3, 0, 10), head=(0, 0, 8)), SIDE), (1.6, dict(body=(0, 0, -3), neck=(1, 0, -2), jaw=3), SIDE),
        (2, {}, SIDE)], LIE, note='tips over a hip and lets the rest go')
    act('side_rise', 1.9, [
        (0, {}, SIDE), (.4, dict(neck=(-6, 0, 24), head=(4, 0, 16), **ears(15)), SIDE), (.95, dict(neck=(-4, 0, 6), body=(0, 0, 4)), half),
        (1.35, dict(body=(0, 0, 4), neck=(-14, 0, 0), head=(10, 0, 0), at=(.3, 0, -.4)), LIE), (1.9, {}, LIE)],
        LIE, note='head up first, then gathers the legs and rolls upright')
    act('curl_up', 2.6, [
        (0, {}, LIE), (.4, dict(body=(-4, 0, 0), at=(1.1, 0, 0), hips=(4, -12, 0), neck=(-8, 16, 0), head=(8, 10, 0), hl=(-1, .6, 0)), LIE),
        (1.0, dict(at=(.9, 0, 0), neck=(-8, -10, 0), head=(0, -10, 6), tx=(8, 6, 2, 0), ty=(16, 18, 20, 16)), CURL),
        (1.7, dict(neck=(-5, 2, 0), head=(-3, 3, 0), tx=(2, 2, 1, 0), ty=(4, 6, 8, 8)), CURL), (2.0, dict(at=(-.2, 0, 0), neck=(1, 0, 0)), CURL),
        (2.6, {}, CURL)], LIE, note='turns in on itself, the tail comes round last')
    act('curl_rise', 1.8, [
        (0, {}, CURL), (.45, dict(neck=(-16, -8, 4), head=(0, -10, 8), **ears(17)), CURL),
        (1.1, dict(body=(-2, 0, 0), at=(.5, 0, 0), hips=(2, -10, 0), neck=(-20, 6, 0), head=(12, 4, 0), **ears(14)), LIE), (1.8, {}, LIE)],
        LIE, note='unwinds from the head back')

    def dream(t, s):
        g = bump(t, .3, 1.5, .2) + .7 * bump(t, 1.8, 2.6, .25)
        for i, k in enumerate(('kfl', 'kfr', 'khl', 'khr')):
            s[k][0] += 7 * osc(t, 3.1, .23 * i) * g
            s[k][4] += 13 * osc(t, 3.1, .23 * i + .2) * g
        s['jaw'][0] += 2.5 * max(0, osc(t, 2.2)) * g
        s['ear_r'][0] += 12 * osc(t, 2.7) * bump(t, .6, 1.4)
        s['ty'][2:] += np.array([5, 9]) * osc(t, 1.6) * g
    act('sleep_twitch', 3.4, [(0, {}), (3.4, {})], SIDE, over=dream, trail=0, note='running in its sleep')


# ---------------------------------------------------------------- appetite

def feeding():
    act('eat_reach', .4, [(0, {}, STAND), (.22, dict(neck=(-9, 0, 0), head=(-6, 0, 0), jaw=20, at=(.6, .3, 0)), FEED), (.4, {}, FEED)],
        STAND, trail=.6, note='down to the meat, jaws opening on the way')

    def tug(t, s):
        s['head'][2] += 15 * osc(t, 2 / 1.1)
        s['head'][1] += 9 * osc(t, 1 / 1.1)
        s['neck'][1] += 8 * osc(t, 1 / 1.1, -.06)
        s['body'][2] += 1.8 * osc(t, 1 / 1.1, -.1)
    act('eat', 1.1, [
        (0, {}), (.22, dict(neck=(-7, 0, 0), head=(-8, 0, 0), jaw=-4, at=(.3, 1.1, 0), body=(-1.5, 0, 0))), (.48, dict(neck=(1, 0, 0), jaw=9, at=(0, -.2, 0))),
        (.74, dict(neck=(-8, 0, 0), head=(-9, 0, 0), jaw=-4, at=(.4, 1.2, 0), body=(-1.6, 0, 0))), (1.1, {})],
        FEED, True, over=tug, note='holds it down and tears, pulling back with the whole neck')

    def grind(t, s):
        s['jaw'][0] += 6 * osc(t, 3 / 1.1)
        s['head'][2] += 5 * osc(t, 3 / 1.1, .2)
        s['head'][0] += 2 * osc(t, 3 / 1.1, .1)
    act('eat_chew', 1.1, [(0, {}), (.55, dict(neck=(1, 4, 0), head=(0, 3, 0))), (1.1, {})],
        stance(FEED, neck=(-9, 0, 0), head=(3, 0, 6), at=(.5, 0, 0)), True, over=grind, note='works a mouthful with the side teeth')

    def chew(t, s):
        g = bump(t, .25, 1.15, .15)
        s['jaw'][0] += (4.5 + 4.5 * osc(t, 3)) * g
        s['head'][2] += 4 * osc(t, 3, .2) * g
    act('eat_swallow', 2.1, [
        (0, {}, FEED), (.5, dict(neck=(6, 0, 0), head=(2, 0, 4), at=(-.6, 0, 0)), STAND), (1.1, dict(neck=(3, 2, 0), head=(0, 0, 5), at=(-.3, 0, 0)), STAND),
        (1.3, dict(neck=(-13, 0, 0), head=(-13, 0, 0), jaw=3, **ears(-10)), STAND), (1.48, dict(neck=(-4, 0, 0), head=(-15, 0, 0), jaw=-1, **ears(-10)), STAND),
        (1.66, dict(neck=(-11, 0, 0), head=(-5, 0, 0)), STAND), (2.1, {}, STAND)], STAND, over=chew, note='head up, a few chews, two gulps down the throat')

    def tongue(t, s):
        for a, side in ((.3, 1), (.85, -1)):
            g = bump(t, a, a + .5, .4)
            s['jaw'][0] += 11 * g
            s['head'] += np.array([-5, side * 6, side * 9]) * g
    on(('sit', 'lie'), 'lick_muzzle', 1.7, [
        (0, {}), (.3, dict(neck=(-2, 0, 0), **ears(-6))), (1.35, dict(neck=(-2, 0, 0), **ears(-6))), (1.7, {})],
        over=tongue, note='cleans one side of the muzzle, then the other')

    def munch(t, s):
        g = bump(t, .8, 1.75, .15)
        s['jaw'][0] += (5 + 5 * osc(t, 3)) * g
        s['head'][2] += 5 * osc(t, 3, .2) * g
    on(('sit', 'lie'), 'take_food', 2.5, [
        (0, {}), (.35, dict(neck=(-7, 0, 0), head=(-4, 0, 3), jaw=4, at=(0, -1.2, 0), **ears(9))),
        (.6, dict(neck=(-5, 0, 0), head=(-3, 0, 7), jaw=19, at=(-.2, -2, 0), **ears(7))), (.78, dict(neck=(-2, 0, 0), head=(0, 0, 4), jaw=2, at=(-.2, -1.5, 0))),
        (1.8, dict(neck=(0, 2, 0), head=(0, 0, 3), at=(0, -.3, 0))), (2.0, dict(neck=(-9, 0, 0), head=(-10, 0, 0), jaw=1, **ears(-8))), (2.5, {})],
        over=munch, note='takes it carefully from the hand, chews, swallows')
    act('take_food_wary', 2.3, [
        (0, {}), (.4, dict(neck=(6, 0, 0), head=(-8, 0, 0), jaw=3, at=(-1.4, 1.4, 0), tx=(-6, -3, 0, 0), **ears(-14))),
        (.72, dict(neck=(-3, 0, 0), head=(-5, 0, 9), jaw=24, at=(-1.2, -2, 0), tx=(-6, -3, 0, 0), **ears(-16))),
        (.86, dict(neck=(0, 3, 0), head=(0, 5, 4), jaw=1, at=(-1.4, -.8, 0), **ears(-14))),
        (1.1, dict(neck=(3, -15, 0), head=(0, -13, 0), at=(-1, 1.6, 0), **ears(-8))), (1.8, dict(neck=(2, -14, 0), head=(0, -12, 3), at=(-.6, 1, 0), **ears(-2))),
        (2.3, {})], STAND, over=munch, note='snatches it and turns away to chew')

    # At the edge of a pool, muzzle past its forepaws and a little below the ground they stand on.
    DRINK = stance(STAND, body=(13, 0, 0), at=(-3.7, -2.3, 0), hips=(-10, 0, 0), neck=(30, 0, 0), head=(-2, 0, 0), jaw=6,
                   tx=(8, 4, 2, 0), fl=(-2.8, 0, 1.6), fr=(-1.6, 0, 1.8), hl=(.8, 0, .5), hr=(-.6, 0, .5), **ears(-8, 5))
    act('drink_reach', 1.1, [
        (0, {}, STAND), (.4, dict(neck=(-8, 0, 0), head=(-7, 0, 0), at=(.9, .6, 0), **ears(10)), between(STAND, DRINK, .55)),
        (.72, dict(neck=(-7, 0, 0), head=(-4, 0, 0), jaw=-3, at=(.7, .5, 0), **ears(8)), DRINK), (1.1, {}, DRINK)],
        STAND, trail=.6, note='lowers itself to the edge and tests the surface before its muzzle goes in')

    def lap(t, s):
        beat = osc(t, 5 / 1.6)
        gulp = bump(t, 1.05, 1.45, .4)
        s['jaw'][0] += (4 + 4 * beat) * (1 - gulp) - 3 * gulp
        s['head'][0] += 1.8 * beat * (1 - gulp) - 4 * gulp
        s['neck'][0] += -.9 * beat - 3 * gulp
        s['at'][0] += .1 * beat
        s['ty'] += np.array([3, 4, 6, 8]) * osc(t, 1 / 1.6, -.1)
        s['ear_r'][0] += 12 * bump(t, .3, .7, .45)
    act('drink', 1.6, [(0, {}), (.8, dict(neck=(1, 2, 0), head=(0, 1, 3), at=(0, 0, .2))), (1.6, {})],
        DRINK, True, 1, .5, over=lap, note='laps fast, then one long swallow down the throat')

    def drip(t, s):
        g = bump(t, .62, 1.2, .3)
        s['head'][2] += 10 * osc(t, 4.5) * g
        s['neck'][2] += 3 * osc(t, 4.5, -.12) * g
        s['jaw'][0] += 3 * g + 9 * bump(t, 1.25, 1.6, .4)
        s['head'][0] -= 4 * bump(t, 1.25, 1.6, .4)
    act('drink_rise', 2, [
        (0, {}, DRINK), (.5, dict(neck=(11, 0, 0), head=(3, 0, 0), jaw=2, at=(-.5, -.3, 0), **ears(-10, 6)), STAND),
        (1.2, dict(neck=(6, 0, 0), head=(1, 0, 0), jaw=1, at=(-.3, -.1, 0), **ears(-6)), STAND), (1.65, dict(neck=(-3, 0, 0), **ears(4)), STAND),
        (2, {}, STAND)], STAND, over=drip, note='comes up dripping, shakes its muzzle off and licks it clean')

    def snort(t, s):
        # One hard breath out through the nose: the lips part and the head kicks with it.
        s['jaw'][0] += 6 * bump(t, .8, 1.02, .45)
        s['head'][0] += jolt(t, .84, 7, 6, 9)
        s['neck'][0] += jolt(t, .84, -3.5, 6, 9)
        s['at'][0] += jolt(t, .84, -.4, 6, 9)
    on(('sit', 'lie'), 'food_refuse', 2.6, [
        (0, {}), (.42, dict(neck=(5, 0, 0), head=(-7, 0, 0), at=(0, -.9, 0), **ears(9))),
        (.8, dict(neck=(-2, -3, 0), head=(-1, -2, 3), at=(-.2, .3, 0), **ears(-8))),
        (1.12, dict(neck=(-8, -20, 0), head=(-6, -19, -8), at=(-.5, .9, -.4), **ears(-19, 8))),
        (1.85, dict(neck=(-9, -24, 0), head=(-7, -22, -10), at=(-.5, 1, -.5), ear_l=(-20, 5, -8), ear_r=(6, 12, 8))),
        (2.6, {})], over=snort, note='smells it, snorts and turns its face away, one ear left on its owner')
    act('food_refuse_nudge', 2.4, [
        (0, {}), (.36, dict(neck=(11, 0, 0), head=(1, 0, 0), at=(-.7, -1, 0), **ears(-6))),
        (.6, dict(neck=(0, 11, 0), head=(-15, 10, -10), at=(-.1, -3.3, .6), tx=(5, 3, 0, 0), **ears(-13))),
        (.82, dict(neck=(-5, 16, 0), head=(-17, 13, -12), at=(.1, -2.7, .8), tx=(4, 2, 0, 0), **ears(-11))),
        (1.35, dict(neck=(-4, 2, 0), head=(-2, 0, 0), at=(0, -.4, 0), **ears(5))),
        (1.95, dict(neck=(-4, 0, 0), head=(-1, 0, 3), **ears(2))), (2.4, {})],
        STAND, note='gets its muzzle under the meat and shoves it back at the hand')


# ---------------------------------------------------------------- the owner's hand

def social():
    def rub(t, s):
        g = bump(t, .5, 2.4)
        s['head'][2] += 5 * osc(t, 1.2) * g
        s['neck'][1] += 4 * osc(t, 1.2, -.1) * g
        s['ty'] += np.array([5, 7, 9, 12]) * osc(t, 1.1) * g
    on(('sit', 'lie'), 'pet_lean', 2.9, [
        (0, {}), (.5, dict(neck=(-7, 8, 0), head=(-4, 5, -14), at=(0, -.5, .5), **ears(-16, 10))),
        (1.4, dict(neck=(-9, 11, 0), head=(-6, 7, -19), at=(0, -.8, .8), **ears(-20, 14))),
        (2.3, dict(neck=(-7, 8, 0), head=(-6, 5, -15), at=(0, -.6, .6), **ears(-18, 12))), (2.9, {})],
        over=rub, note='pushes its skull up into the hand, ears flat and easy')

    def rumble(t, s):
        g = bump(t, .5, 3)
        s['jaw'][0] += (2 + .7 * osc(t, 11)) * g
        s['ty'] += np.array([8, 9, 10, 13]) * osc(t, .9) * g
        s['head'][2] += 6 * osc(t, .75) * g
    act('pet_bask', 3.6, [
        (0, {}), (.6, dict(body=(1, 0, 3), at=(-1, -.8, 1.5), neck=(-12, 5, 0), head=(-13, 4, -10), tx=(9, 5, 0, 0), fr=(0, 0, .6), **ears(-22, 16))),
        (1.8, dict(body=(1.5, 0, 4), at=(-1.4, -1, 2), neck=(-16, 6, 0), head=(-17, 4, -14), tx=(10, 6, 0, 0), fr=(0, 0, .6), **ears(-26, 20))),
        (2.9, dict(body=(1, 0, 3), at=(-1.2, -.8, 1.6), neck=(-12, 5, 0), head=(-14, 4, -10), tx=(8, 5, 0, 0), fr=(0, 0, .6), **ears(-24, 18))), (3.6, {})],
        STAND, breaths=1, over=rumble, note='leans its whole weight in, throat up, a low rumble')
    act('pet_tolerate', 2, [
        (0, {}), (.25, dict(neck=(7, 0, 0), head=(-3, -3, 0), at=(-1, .5, 0), **ears(-16))),
        (.9, dict(neck=(5, 0, 0), head=(-4, -5, 0), at=(-.9, .4, 0), ear_l=(-8, 14, 0), ear_r=(-18, 0, 0))),
        (1.45, dict(neck=(4, -3, 0), head=(-3, -8, 0), at=(-.6, .3, 0), ear_l=(-12, 0, 0), ear_r=(-10, -16, 0))), (2, {})],
        STAND, note='stands it, stiff, ears back')

    def lip(t, s):
        s['jaw'][0] += (6 + 1.2 * osc(t, 13)) * bump(t, .35, 1.2)
    act('pet_refuse', 1.7, [
        (0, {}), (.2, dict(neck=(-4, -18, 0), head=(-8, -12, 12), at=(-1.2, 2, -1), body=(-2, 0, 0), **ears(-23))),
        (.55, dict(neck=(6, -6, 0), head=(-8, 4, 8), at=(-1.6, 1.8, -.8), jaw=5, tx=(-6, -4, 0, 0), **ears(-24))),
        (1.1, dict(neck=(7, -4, 0), head=(-8, 3, 5), at=(-1.4, 1.4, -.6), jaw=4, tx=(-6, -4, 0, 0), **ears(-20))), (1.7, {})],
        STAND, over=lip, note='pulls out of reach and shows its teeth')

    def stroke(t, s):
        g = bump(t, .5, 2.5)
        s['neck'][0] += 7 * osc(t, 1) * g
        s['head'][2] += 9 * osc(t, 1, -.15) * g
        s['ty'] += np.array([6, 8, 9, 12]) * osc(t, 1.2) * g
    act('nuzzle', 3, [
        (0, {}), (.5, dict(body=(0, 3, 0), at=(-.4, -2.2, .6), neck=(2, 12, 0), head=(6, 8, -16), fr=(-1.6, 0, 0), **ears(-17, 8))),
        (1.5, dict(body=(0, 4, 0), at=(-.6, -2.6, .9), neck=(0, 17, 0), head=(4, 10, -24), fr=(-1.6, 0, 0), **ears(-20, 9))),
        (2.4, dict(body=(0, 2, 0), at=(-.4, -2, .5), neck=(0, 8, 0), head=(4, 4, -12), fr=(-1.6, 0, 0), **ears(-17, 8))),
        (2.75, dict(at=(-.3, -.6, 0), fr=(-.6, 1, 0, 10))), (3, {})], STAND, over=stroke, note='drags cheek and brow along its owner')

    def glad(t, s):
        g = bump(t, .3, 2.1)
        s['ty'] += np.array([10, 11, 13, 17]) * osc(t, 1.7) * g
        s['hips'][1] += 2 * osc(t, 1.7, .1) * g
    act('greet', 2.5, [
        (0, {}), (.25, dict(neck=(-12, 0, 0), head=(2, 0, 0), body=(-2, 0, 0), tx=(10, 6, 0, 0), **ears(15))),
        (.65, dict(neck=(-13, 0, 0), head=(3, 0, 8), body=(-2.5, 0, 0), at=(.2, -.6, -.6), tx=(14, 8, 0, 0), fl=(-.8, 2.4, 0, 22), jaw=5, **ears(15))),
        (.95, dict(neck=(-7, 0, 0), head=(0, 0, 4), at=(-.5, -1, 0), tx=(14, 8, 0, 0), fl=(-1, 0, 0), jaw=8, **ears(4))),
        (1.35, dict(neck=(-2, 0, 0), head=(-3, 0, -9), at=(-.4, -.8, .6), tx=(12, 7, 0, 0), fl=(-1, 0, 0), fr=(-.8, 2, 0, 18), jaw=7, **ears(-12, 6))),
        (1.75, dict(neck=(-5, 0, 0), head=(-3, 0, 3), at=(-.4, -.6, 0), tx=(8, 5, 0, 0), fl=(-1, 0, 0), jaw=4, **ears(-12, 6))),
        (2.2, dict(at=(-.1, -.2, 0), fl=(-.4, .8, 0, 8))), (2.5, {})], STAND, over=glad, note='knows who that is: head up, treading, tail going')
    act('greet_sit', 2.2, [
        (0, {}), (.25, dict(neck=(-9, 0, 0), head=(-6, 0, 0), **ears(18))), (.9, dict(neck=(-8, 0, 0), head=(-4, 0, 9), at=(.3, -.7, 0), jaw=5, **ears(8))),
        (1.5, dict(neck=(-4, 0, 0), head=(-5, 0, -6), at=(.2, -.5, 0), jaw=5, **ears(-8, 6))), (2.2, {})], SIT, over=glad,
        note='the same, from where it sits')

    def snuff(t, s):
        g = bump(t, .7, 2, .25)
        s['head'][0] += 1.8 * osc(t, 4) * g
        s['jaw'][0] += (1 + osc(t, 4, .3)) * g
    act('curious_muzzle', 2.9, [
        (0, {}), (.35, dict(neck=(4, 0, 0), head=(-4, 0, 0), at=(-.8, .8, 0), **ears(12))),
        (.85, dict(neck=(4, 3, 0), head=(-9, 2, 4), at=(-1.2, -2.2, 0), fl=(-1.6, 0, 0), **ears(14))),
        (1.5, dict(neck=(3, -4, 0), head=(-9, -3, -5), at=(-1.3, -2.6, 0), fl=(-1.6, 0, 0), **ears(13))),
        (2.1, dict(neck=(1, 3, 0), head=(-6, 2, 9), at=(-1, -2, 0), fl=(-1.6, 0, 0), **ears(13))),
        (2.6, dict(at=(-.4, -.5, 0), fl=(-.6, 1, 0, 10))), (2.9, {})], STAND, over=snuff, note='stretches its muzzle out to smell, ready to take it back')


# ---------------------------------------------------------------- temper, injury, death

def temper():
    def shiver(t, s):
        g = bump(t, .3, 1.9)
        s['jaw'][0] += 1.4 * osc(t, 12) * g
        s['head'][2] += .8 * osc(t, 9) * g
    wide = dict(fl=(-1.6, 0, 1), fr=(0, 0, 1))
    act('snarl', 2.3, [
        (0, {}), (.3, dict(body=(3, 0, 0), at=(-2.2, .8, 0), neck=(16, -8, 0), head=(-16, -5, -6), jaw=15, tx=(8, 4, 0, 0), **wide, **ears(-22))),
        (1.1, dict(body=(3.5, 0, 0), at=(-2.7, .3, 0), neck=(17, 6, 0), head=(-17, 4, 6), jaw=20, tx=(9, 4, 0, 0), **wide, **ears(-24))),
        (1.8, dict(body=(3, 0, 0), at=(-2.3, .6, 0), neck=(14, 0, 0), head=(-14, 0, 0), jaw=14, tx=(8, 4, 0, 0), **wide, **ears(-20))), (2.3, {})],
        STAND, over=shiver, note='sinks and draws its lips back, swinging the head')
    act('snap', 1.15, [
        (0, {}), (.2, dict(neck=(-7, -8, 0), head=(-6, -4, -5), jaw=26, at=(-.8, 1.4, 0), **ears(-20))),
        (.36, dict(neck=(9, 7, 0), head=(-4, 4, 8), jaw=40, at=(-1.4, -2.2, 0), fl=(-1, 0, .5), **ears(-24))),
        (.46, dict(neck=(8, 9, 0), head=(2, 6, 11), jaw=0, at=(-1.5, -2.6, 0), fl=(-1, 0, .5), **ears(-22))),
        (.7, dict(neck=(4, 2, 0), head=(-5, 0, 3), jaw=13, at=(-1, .6, 0), **ears(-20))), (1.15, {})], STAND, note='bites the air: the last warning')

    # Every bite closes its jaws on the tick the blow lands (0.30 s), like the approved one.
    hook = [(0, {}), (.12, dict(body=(0, -4, 3), at=(-.8, 1.8, -1), neck=(-6, -20, 0), head=(-5, -12, -14), jaw=34, **ears(-18))),
            (.22, dict(body=(2, 3, -3), at=(-1.6, -2.4, .8), neck=(5, 14, 0), head=(0, 10, 12), jaw=43, **ears(-22))),
            (.30, dict(body=(3, 5, -4), at=(-1.8, -3, 1.2), neck=(8, 23, 0), head=(4, 14, 20), jaw=0, **ears(-20))),
            (.44, dict(body=(1, 2, -1), at=(-1.2, -1.4, .6), neck=(2, 12, 0), head=(-3, 6, -12), jaw=2, **ears(-14))), (.65, {})]
    act('bite_right', .65, hook, STAND, trail=.7, note='a hooking bite across to the right')
    act('bite_left', .65, hook, STAND, trail=.7, flip=True, note='a hooking bite across to the left')
    act('bite_lunge', .65, [
        (0, {}), (.12, dict(body=(-3, 0, 0), at=(-2.6, 3, 0), neck=(-4, 0, 0), head=(-6, 0, 0), jaw=30, hl=(1, 0, 0), hr=(1, 0, 0), **ears(-20))),
        (.22, dict(body=(3, 0, 0), at=(-2, -3.6, 0), neck=(6, 0, 0), head=(-6, 0, 0), jaw=46, fl=(-5, 1, .6, 4), fr=(-4, 1.4, .6, 4), hl=(2, 0, 0, 12), hr=(2, 0, 0, 12), **ears(-24))),
        (.30, dict(body=(8, 0, 0), at=(-2.8, -4.6, 0), hips=(-4, 0, 0), neck=(12, 0, 0), head=(2, 0, 0), jaw=0, fl=(-6, 0, .8), fr=(-5.4, 0, .8), hl=(2.4, 0, 0, 16), hr=(2.4, 0, 0, 16), **ears(-22))),
        (.45, dict(body=(2, 0, 0), at=(-2, -1.8, 0), neck=(-6, 4, 0), head=(-8, 0, 8), jaw=2, fl=(-4, 0, .5), fr=(-3, 1, .4, 8), **ears(-16))), (.65, {})],
        STAND, trail=.7, note='drives off the hind legs and tears upwards')

    flinch = [(0, {}), (.08, dict(body=(0, -4, 6), at=(-1.2, .4, -2), hips=(0, 4, -2), neck=(4, -13, 0), head=(-7, -10, -13), jaw=20, ear_l=(-26, 0, 0), ear_r=(-18, 0, 0), fr=(0, 0, .8))),
              (.2, dict(body=(0, -5, 7), at=(-1.8, .5, -2.6), hips=(0, 5, -3), neck=(8, -7, 0), head=(-8, 6, -4), jaw=14, fr=(0, 1.4, 1.8, 10), **ears(-24))),
              (.36, dict(body=(0, -2, 2), at=(-1.2, .2, -1), neck=(6, 12, 0), head=(-6, 10, 0), jaw=10, fr=(0, 0, 1.6), **ears(-20))), (.6, {})]
    act('hurt_right', .6, flinch, STAND, note='struck on the right: gives way, then turns on it')
    act('hurt_left', .6, flinch, STAND, flip=True, note='struck on the left')
    legs = dict(fl=(-1.4, 0, 2.4), fr=(-1, 0, 1.4), hl=(1.4, 0, 1), hr=(.6, 0, 1))
    act('hurt_heavy', .95, [
        (0, {}), (.1, dict(body=(-5, 0, 3), at=(-2, 2.4, -.8), neck=(-12, -6, 0), head=(-10, -4, -10), jaw=32, fl=(0, 1.4, 1, 10), **ears(-26))),
        (.3, dict(body=(8, 2, -5), at=(-5, 1.6, .8), hips=(-4, 0, 3), neck=(18, 4, 0), head=(-4, 2, 8), jaw=18, **legs, **ears(-28))),
        (.5, dict(body=(5, 1, 3), at=(-3.6, .8, -.6), hips=(-3, 0, -2), neck=(14, -6, 0), head=(-6, -4, -6), jaw=13, **legs, **ears(-24))),
        (.72, dict(at=(-1.2, .2, 0), neck=(6, 0, 0), head=(-3, 0, 0), jaw=8, fl=(-.6, 1.2, 1, 10), **ears(-18))), (.95, {})],
        STAND, trail=1.4, note='a blow that folds the forelegs')

    spent = exact(SIDE, neck=(20, 0, -7), head=(2, -2, -5), jaw=13, ear_l=(-18, 8, -14), ear_r=(-28, -12, 16))
    down = exact(LIE, at=(-9.6, .6, .8), body=(5, 0, -7), hips=(-4, 0, 2), neck=(14, 3, 0), head=(-8, 3, -6), jaw=22, fl=(-3, 0, 1.8),
                 fr=(-5, 0, 2.2), ear_l=(-24, 6, -8), ear_r=(-24, -6, 8), tx=(8, 4, -6, -4), ty=(-6, -8, -8, -8))
    tipping = between(exact(LIE, **FOLDED), SIDE, .5, neck=(0, 2, 10), head=(-8, 0, 12), jaw=18, ear_l=(-22, 6, -8), ear_r=(-24, -6, 10), **GATHERED)
    def last(t, s, hit, thud, sigh):
        s['head'][2] += jolt(t, thud, 4, 5, 9)
        s['body'][2] += jolt(t, hit, 2.2, 4.4, 8)
        s['at'][0] += .22 * bump(t, sigh, sigh + .65)
        s['jaw'][0] += 4 * bump(t, sigh, sigh + .65)
        s['kfr'][0] += 4 * osc(t, 5) * bump(t, thud + .08, thud + .55)
        s['khr'][4] += 7 * osc(t, 4) * bump(t, thud + .1, thud + .7)
    act('death', 2.6, [
        (0, {}, STAND), (.14, dict(body=(-6, 0, 3), at=(-.8, 1.6, -.6), neck=(-18, -6, 0), head=(-12, -4, -10), jaw=34, **ears(-24)), STAND),
        (.42, dict(body=(13, 2, -3), at=(-5.4, .6, .5), hips=(-9, 0, 2), neck=(14, 4, 0), head=(-12, 3, 4), jaw=26, fl=(-1.5, 0, 1.4), fr=(1.8, 0, 1.6), hl=(1, 0, .6), hr=(0, 0, .8), **ears(-24)), STAND),
        (.62, dict(at=(1.2, 0, 0), neck=(-16, 0, 0), jaw=4), down), (.8, {}, down), (1.04, {}, tipping),
        (1.22, dict(neck=(-12, 0, 12), head=(0, 0, 14), at=(-.1, 0, 0)), spent), (1.42, {}, spent), (2.6, {}, spent)],
        STAND, over=lambda t, s: last(t, s, 1.2, 1.42, 1.75), trail=.8, note='forelegs go, haunches follow, it tips and the head falls last')
    act('death_run', 2.2, [
        (0, dict(body=(2, 0, 0), at=(-1, 0, 0), jaw=10), STAND),
        (.2, dict(body=(17, 0, -4), at=(-4.6, -2, .5), hips=(-16, 0, 0), neck=(-12, 5, 0), head=(-14, 4, 0), jaw=30, tx=(20, 10, 0, 0), fl=(5, 0, 1.4, 20), fr=(8, 0, 1, 26), hl=(5, 1, .4, 24), hr=(3, 2, .4, 20)), STAND),
        (.42, dict(body=(6, 4, -8), at=(-.2, -1.6, 0), hips=(-6, 0, 0), neck=(-12, 8, 0), head=(-6, 6, 10), jaw=14, tx=(14, 8, 0, 0)), down),
        (.6, dict(neck=(4, 0, 6)), tipping), (.76, dict(neck=(-10, 0, 14), head=(0, 0, 14)), spent), (.95, {}, spent), (2.2, {}, spent)],
        STAND, over=lambda t, s: last(t, s, .74, .95, 1.35), note='cut down in stride: shoulder first, over and still')


# ---------------------------------------------------------------- effort

def effort():
    for w, name, note in ((.8, 'launch', 'loads the haunches and goes'), (1.35, 'launch_burst', 'digs in deep and explodes out of it')):
        act(name, .4, [
            (0, {}),
            (.12, dict(body=(-3 * w, 0, 0), at=(-3.2 * w, 2.4 * w, 0), hips=(4 * w, 0, 0), neck=(9 * w, 0, 0), head=(-8 * w, 0, 0), jaw=5, tx=(-5, -3, 0, 0), fl=(-1.5, 0, 0), hl=(-1.6 * w, 0, .3), hr=(-.6, 0, .3), **ears(-10))),
            (.27, dict(body=(-9 * w, 0, 0), at=(-.2, -3.4 * w, 0), hips=(w, 0, 0), neck=(8 * w, 0, 0), head=(2, 0, 0), jaw=10, tx=(10, 8, 4, 0), fl=(-5 * w, 4 * w, 0, 26), fr=(-3 * w, 5 * w, 0, 34), hl=(4.4 * w, 1.3, .2, 22), hr=(5 * w, 1.6, .2, 26), **ears(-18))),
            (.4, dict(body=(-3 * w, 0, 0), at=(.3, -1.6 * w, 0), neck=(5, 0, 0), jaw=10, tx=(14, 8, 0, -4), fl=(-7, 1.4, 0, 4), fr=(-4, 3, 0, 12), hl=(5.5, 3.6, 0, 42), hr=(3.4, 4.4, 0, 38), **ears(-14)))],
            STAND, trail=.6, note=note)

    def scrub(t, s):
        g = bump(t, .08, .5, .2)
        s['at'][0] += .22 * osc(t, 11) * g
        s['hl'][0] += .7 * osc(t, 9) * g
        s['hr'][0] += .7 * osc(t, 9, .4) * g
    act('brake_hard', .78, [
        (0, dict(body=(1, 0, 0), at=(-1, -1, 0), jaw=10)),
        (.12, dict(body=(-9, 0, 2), at=(-3.8, 4.4, 0), hips=(10, 3, 0), neck=(-6, 0, 0), head=(4, 0, 0), jaw=20, tx=(20, 12, 4, 0), fl=(-8, 0, 1.6, -8), fr=(-6.5, 0, 1.6, -8), hl=(-7, 0, 1.4, 0, 0, -34), hr=(-5.4, 0, 1.4, 0, 0, -28), **ears(8))),
        (.36, dict(body=(-7, 2, -2), at=(-4.4, 4, .3), hips=(9, 5, 0), neck=(6, 0, 0), head=(-4, 0, 0), jaw=16, tx=(24, 10, -4, -6), fl=(-7.4, 0, 1.6, -8), fr=(-6, 0, 1.6, -8), hl=(-6.8, 0, 1.4, 0, 0, -34), hr=(-5.2, 0, 1.4, 0, 0, -28), **ears(-4))),
        (.54, dict(body=(5, 0, 0), at=(-2, -.8, 0), hips=(-2, 0, 0), neck=(8, 0, 0), head=(-3, 0, 0), jaw=10, tx=(10, 6, 0, 0), fl=(-3.6, 0, .9), fr=(-3, 1.2, .6, 8), hl=(-3.4, .6, .5, 8, 0, -8), hr=(-2.6, 0, .6, 0, 0, -8))),
        (.78, {})], STAND, over=scrub, trail=1.2, note='sits back on its haunches and slides to a stop')
    act('stumble', .95, [
        (0, {}), (.14, dict(body=(10, 3, -5), at=(-3.4, -1, 1), hips=(-7, 0, 3), neck=(-10, 4, 0), head=(-12, 0, 0), jaw=12, tx=(12, 6, 0, 0), ty=(-10, -8, -6, -4), fl=(3, 0, .4, 28), fr=(-2, 0, .4), **ears(12))),
        (.32, dict(body=(7, 2, 5), at=(-3, -1.6, -.8), hips=(-5, 0, -3), neck=(-6, -5, 0), head=(-6, 0, -8), jaw=10, tx=(14, 8, 0, 0), ty=(14, 12, 10, 8), fl=(-5, 2.6, 2.2, 12), fr=(-2, 0, .4), **ears(4))),
        (.5, dict(body=(2, 0, -2), at=(-1.6, -.8, .4), neck=(-2, 2, 0), head=(-3, 0, 4), jaw=5, tx=(6, 4, 0, 0), ty=(-6, -6, -6, -4), fl=(-4, 0, 2), fr=(-2, 0, .4))),
        (.74, dict(at=(-.5, 0, 0), neck=(2, 0, 0), fl=(-1.6, 1.2, .8, 10), fr=(-.8, 0, .2))), (.95, {})], STAND, trail=1.5,
        note='a paw folds, the tail swings it back over its feet')


GROUPS = {'Stances': stances, 'Ambient': ambient, 'Play': play, 'Rest and sleep': rest, 'Feeding': feeding, 'Social': social,
          'Combat, injury and death': temper, 'Effort': effort, 'Strides and flight': life_gaits.build}


def build():
    """Every new clip, baked into rig.clips (GeckoLib) and rig.bb (Blockbench). Returns clip name to group."""
    from life_rig import CLIPS
    rig.clips.clear()
    rig.bb['animations'] = []
    CLIPS.clear()
    groups = {}
    for title, author in GROUPS.items():
        author()
        for name in CLIPS:
            groups.setdefault(name, title)
    return groups


if __name__ == '__main__':
    import life_project
    import life_rig
    cli = argparse.ArgumentParser()
    cli.add_argument('--publish', action='store_true')
    cli.add_argument('--draft', help='write only the named clips to this library, for life_review.py')
    cli.add_argument('clips', nargs='*')
    args = cli.parse_args()
    life_rig.ONLY.update(args.clips)
    groups = build()
    if args.draft:
        Path(args.draft).write_text(json.dumps(dict(animations=rig.clips)), encoding='utf8')
    else:
        life_project.write(groups, args.publish)
