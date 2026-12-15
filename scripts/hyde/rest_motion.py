"""Append resting loops to the current Hyde animation asset, from the repository root."""
import json
from motion_04 import asset, rig, cycle, ground, plant, pos, pose, rot, tail, wave


def rest(t, lying):
    p = pose()
    breath = wave(2*t)
    pitch = (1 if lying else -22) + .45*breath
    rot(p, 'body', pitch)
    pos(p, 'body', (-10.3 if lying else -5.6) + .14*breath, 0 if lying else 1.8)
    rot(p, 'pelvis', -pitch)
    for s, k in rig.sides:
        ground(p, k, True, (-10 if lying else -2) + s, offset=1.4*s)
        ground(p, k, False, -6 + .55*s, offset=2.2*s, ankle=-53)
        plant(p, k, True)
        plant(p, k, False)
        twitch = max(0, wave(t+.23*s))**40
        rot(p, 'ear'+k, (-20 if lying else -4) + 10*twitch, s*(9+7*twitch), -4*s)
    rot(p, 'neck', (23 if lying else 7) + wave(2*t-.1), 3*wave(t), 0)
    rot(p, 'head', (-19 if lying else 13) + 1.5*wave(2*t-.17),
        (5 if lying else 10)*wave(t-.08), 3*wave(t+.15))
    tail(p, [14, 10, -13, -6], [-18, -24, -19+4*wave(t), -9+8*wave(t-.18)])
    return p


def scrape(t):
    # Both forepaws stay extended up the wall, shuddering under load rather than stepping.
    p = pose()
    shake = wave(3*t)
    rot(p, 'body', 3 + shake, wave(t), 2*wave(2*t))
    pos(p, 'body', -3.6 + .22*shake, 1.1 + .3*wave(2*t), .36*wave(t))
    rot(p, 'pelvis', -5, -2*wave(t), -2*wave(2*t))
    rot(p, 'neck', 8 + 3*wave(2*t-.2))
    rot(p, 'head', 6 + 2*wave(3*t-.2), 3*wave(t))
    rot(p, 'jaw', 14 + 2*shake)
    for s, k in rig.sides:
        rot(p, 'ear'+k, -24 + 3*shake, 9*s)
        for fore in (True, False):
            drag = wave(2*t+s*.12)
            z = (-8 if fore else -2) + .65*drag
            ground(p, k, fore, z, offset=s*(2.7 if fore else 2), blade=-2 if fore else 0)
            plant(p, k, fore, -8 + 3*drag)
    tail(p, [14, 8, -12, -5], [a*wave(t-i*.14) for i,a in enumerate((4,6,9,14))])
    return p


if __name__ == '__main__':
    rig.clips.clear()
    cycle('sit', 6, 96, lambda t: rest(t, False))
    cycle('lie', 8, 128, lambda t: rest(t, True))
    cycle('climb_slide', .65, 48, scrape)
    data = json.loads(asset.read_bytes())
    data['animations'].update(rig.clips)
    asset.write_text(json.dumps(data, indent=2), encoding='utf8')
