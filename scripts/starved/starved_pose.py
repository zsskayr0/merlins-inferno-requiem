"""Stances for the Starved and how they become bone rotations.

A frame is a small dict of numbers (hips, spine, neck, head, jaw, tail, where each hand and foot is). solve() turns it
into GeckoLib bone values: trunk bones directly, limbs by IK so a planted hand or foot stays exactly where it was put.

Signs (animation-file convention): pitch + = the bone's front end goes down (nose down; for the tail, + raises it);
yaw + = turns towards the creature's left (GeckoLib); roll is the file's own z. Positions: x + = creature's left, y + = up,
z + = backwards. Limb groups are [out, lift, back, peel, free, ex, ey, ez, carried]:
  out/lift/back  where the contact point (knuckles, toes) is, from its rest place, in model space;
  peel           degrees the hand or foot rolls over its contact point (heel/wrist rising before lift-off);
  free           0 = sole kept flat on the ground, 1 = the end bone takes the local rotation ex/ey/ez instead;
  carried        0 = position fixed in model space, 1 = carried along by the torso (arms) or pelvis (legs).
"""
import math

import numpy as np

import starved_rig as rig

SIZES = {'hip_at': 3, 'hip': 3, 'spine': 3, 'neck': 3, 'head': 3, 'jaw': 1, 'tail': 3,
         'lf': 9, 'rf': 9, 'lh': 9, 'rh': 9, 'claw_l': 1, 'claw_r': 1, 'toe_l': 1, 'toe_r': 1, 'scap': 2}

LIMBS = {
    'lf': ('left_arm', 'left_forearm', 'left_hand', 'torso', 1),
    'rf': ('right_arm', 'right_forearm', 'right_hand', 'torso', -1),
    'lh': ('left_thigh', 'left_shin', 'left_foot', 'pelvis', 1),
    'rh': ('right_thigh', 'right_shin', 'right_foot', 'pelvis', -1),
}
# The jaw is modelled wide open (0). It rests just ajar, as if it cannot quite close for hunger; frames add to that.
JAW_REST = -31.
JAW_SHUT = -44.
TAIL = ['tail', 'tail_1', 'tail_2', 'tail_3', 'tail_4', 'tail_5', 'tail_6']

REST = rig.world({})
# Contact points, geo coordinates: the knuckles under the hand and the toe pads under the foot.
# Contact points, geo coordinates: the claw tips in front of the hand and the toe tips of the foot. A hand or foot
# peels by rolling over these, so the wrist or heel rises and the tips stay on the ground.
CONTACT = {'lf': np.array([11.2, .2, -21.6]), 'rf': np.array([-11.2, .2, -21.6]),
           'lh': np.array([5.5, 0., 8.2]), 'rh': np.array([-5.5, 0., 8.2])}


def blank():
    return {k: np.zeros(n) for k, n in SIZES.items()}


def stance(base=None, **over):
    """A frame from another with the given groups added (short tuples fill the leading numbers)."""
    s = {k: v.copy() for k, v in (base or blank()).items()}
    for key, value in over.items():
        value = np.atleast_1d(np.asarray(value, float))
        s[key][:len(value)] += value
    return s


def exact(base, **over):
    s = stance(base)
    for key, value in over.items():
        value = np.atleast_1d(np.asarray(value, float))
        s[key][:len(value)] = value
    return s


def mirror(s):
    m = {k: v.copy() for k, v in s.items()}
    for key in ('hip', 'spine', 'neck', 'head'):
        m[key][1:] *= -1
    m['hip_at'][0] *= -1
    m['tail'][1] *= -1
    for a, b in (('lf', 'rf'), ('lh', 'rh'), ('claw_l', 'claw_r'), ('toe_l', 'toe_r')):
        m[a], m[b] = s[b].copy(), s[a].copy()
    for key in ('lf', 'rf', 'lh', 'rh'):
        m[key][6:8] *= -1
    m['scap'] = s['scap'][::-1].copy()
    return m


# ------------------------------------------------------------------------------------------- IK

def _chain(parent, root, mid, root_rot, root_pos, mid_rot):
    a = parent @ rig.local(root, root_rot, root_pos)
    b = a @ rig.local(mid, mid_rot)
    return a, b


def _bb(p):
    return np.asarray(p, float) * [-1, 1, 1]


def ik(key, mats, target_geo, guess, scap=0.):
    """Upper and middle rotations (anim degrees) that put the end bone's pivot on target, plus the shoulder slide."""
    root, mid, end, _, side = LIMBS[key]
    parent = mats[rig.PARENT[root]]
    target = _bb(target_geo)
    fore = key[1] == 'f'
    # The shoulder blade: authored slide (forward -, back +) and, when the hand is out of reach, as much as needed.
    slide = np.array([0., 0., scap]) if fore else np.zeros(3)
    l1 = np.linalg.norm(rig.PIVOT[mid] - rig.PIVOT[root])
    l2 = np.linalg.norm(rig.PIVOT[end] - rig.PIVOT[mid])
    reach = l1 + l2 - (.6 if fore else .35)
    origin = (parent @ np.append(rig.PIVOT[root] + slide * [-1, 1, 1], 1))[:3]
    d = target - origin
    dist = np.linalg.norm(d)
    if dist > reach:
        extra = d / dist * min(dist - reach, 6.0 if fore else 1.2)
        local_extra = parent[:3, :3].T @ extra
        slide = slide + local_extra * [-1, 1, 1]
    theta = np.array(guess, float)
    pref = np.zeros(5)
    weight = np.array([.004, .03, .03, .004, .12]) if fore else np.array([.004, .15, .15, .004, .2])
    # Joint limits: [upper pitch, yaw, roll, middle pitch, middle roll]. A folding elbow or knee has one way to go.
    lo, hi = (np.array([-120., -45, -45, -160, -30]), np.array([85., 45, 45, 25, 30])) if fore else \
        (np.array([-95., -35, -35, -40, -25]), np.array([95., 35, 35, 150, 25]))
    theta = np.clip(theta, lo, hi)
    end_local = np.append(rig.PIVOT[end], 1)

    def where(t):
        _, b = _chain(parent, root, mid, t[:3], slide, (t[3], 0, t[4]))
        return (b @ end_local)[:3]

    # Find the natural branch with the preferences, then pin the target down with them almost off.
    for it in range(55):
        w = weight if it < 35 else weight * .02
        p = where(theta)
        r = np.concatenate([p - target, w * (theta - pref)])
        J = np.zeros((len(r), 5))
        for i in range(5):
            dt = np.zeros(5)
            dt[i] = .05
            J[:3, i] = (where(theta + dt) - p) / .05
            J[3 + i, i] = w[i]
        step = np.linalg.solve(J.T @ J + 1e-4 * np.eye(5), -J.T @ r)
        step = np.clip(step, -25, 25)
        theta = np.clip(theta + step, lo, hi)
        if np.abs(step).max() < 1e-4 and it >= 35:
            break
    miss = float(np.linalg.norm(where(theta) - target))
    return theta, slide, miss


# ------------------------------------------------------------------------------------------- solve

def _set(pose, bone, rot=None, pos=None):
    p = pose.setdefault(bone, {})
    if rot is not None:
        p['rotation'] = np.asarray(rot, float)
    if pos is not None:
        p['position'] = np.asarray(pos, float)


FINGERS = {'claw_l': ['left_finger_0', 'left_finger_1', 'left_finger_2'],
           'claw_r': ['right_finger_0', 'right_finger_1', 'right_finger_2']}


_FINGER_CUBES = {}


def _finger_low(hand, bone, rot):
    if bone not in _FINGER_CUBES:
        _FINGER_CUBES[bone] = np.concatenate([c for n, c, _ in rig.CUBES if n == bone])
    m = hand @ rig.local(bone, rot)
    return float((_FINGER_CUBES[bone] @ m[:3, :3].T + m[:3, 3])[:, 1].min())


def solve(s, memory=None):
    """Frame -> {bone: {'rotation', 'position'}} for the primary bones. memory carries IK guesses between frames."""
    memory = memory if memory is not None else {}
    pose = {}
    _set(pose, 'pelvis', s['hip'], s['hip_at'])
    _set(pose, 'torso', s['spine'])
    _set(pose, 'neck', s['neck'])
    _set(pose, 'head', s['head'])
    _set(pose, 'jaw', [max(JAW_SHUT, JAW_REST + s['jaw'][0]), 0, 0])
    pitch, yaw, curl = s['tail']
    n = len(TAIL)
    for i, bone in enumerate(TAIL):
        u = i / (n - 1)
        _set(pose, bone, [pitch * (1.4 - .8 * u) / 1.1 / n * 2 + curl * u * u, yaw * (1.2 - .4 * u) / n * 1.6, 0])
    for key, bones in FINGERS.items():
        for j, bone in enumerate(bones):
            _set(pose, bone, [s[key][0] * (1 + .15 * (j - 1)), 0, 0])
    mats = rig.world(pose)
    misses = {}
    for key, (root, mid, end, carrier, side) in LIMBS.items():
        g = s[key]
        out, lift, back, peel, free, ex, ey, ez, carried = g
        free = min(1., max(0., free))
        offset = np.array([side * out, lift, back])
        # Grounded: the sole keeps its rest orientation in the world, rolled over the contact point by peel.
        rest_end = REST[end][:3, :3]
        roll = rig.rx(math.radians(-peel))
        contact = CONTACT[key] + offset
        pivot_rest = rig.joint(REST, end)
        # It rolls over its contact point, planted or not (strides keep the roll small while it is high).
        anchor = 0.
        centre = _bb(contact) + anchor * (_bb(pivot_rest + offset) - _bb(contact))
        grounded_pivot = centre + roll @ (_bb(pivot_rest + offset) - centre)
        grounded_target = grounded_pivot * [-1, 1, 1]
        free_target = pivot_rest + offset
        target = grounded_target + free * (free_target - grounded_target)
        if carried:
            rest_c, now_c = REST[carrier], mats[carrier]
            carried_pt = (now_c @ np.linalg.inv(rest_c) @ np.append(_bb(target), 1))[:3] * [-1, 1, 1]
            target = target + carried * (carried_pt - target)
        # Never aim a hand or foot into the floor.
        target[1] = max(target[1], 2.9 if key[1] == 'f' else 4.6) if free > .01 else target[1]
        scap = s['scap'][0 if key == 'lf' else 1] if key[1] == 'f' else 0.
        theta, slide, miss = ik(key, mats, target, memory.get(key, np.zeros(5)), scap)
        memory[key] = theta
        misses[key] = miss
        _set(pose, root, theta[:3], slide if key[1] == 'f' else None)
        _set(pose, mid, [theta[3], 0, theta[4]])
        # The end bone: flat on the ground, or its own rotation when free.
        mats_root = mats[rig.PARENT[root]] @ rig.local(root, theta[:3], slide)
        mats_mid = mats_root @ rig.local(mid, (theta[3], 0, theta[4]))
        want = roll @ rest_end
        if carried and free < 1:
            want = (mats[carrier][:3, :3] @ rest_c[:3, :3].T) @ want if carried >= .999 else want
        grounded_rot = rig.euler(mats_mid[:3, :3].T @ want) - rig.REST[end]
        grounded_rot = (grounded_rot + 180) % 360 - 180
        end_rot = grounded_rot + free * (np.array([ex, ey, ez]) - grounded_rot)
        _set(pose, end, end_rot)
    # Claws curl, but not through the ground: back each finger off until its tip clears the floor.
    mats = rig.world(pose)
    for key, bones in FINGERS.items():
        hand = mats[rig.PARENT[bones[0]]]
        for bone in bones:
            rot = pose[bone]['rotation']
            for _ in range(24):
                if _finger_low(hand, bone, rot) >= -.3:
                    break
                rot = rot - [4., 0, 0]
            pose[bone]['rotation'] = rot
    pose['_miss'] = misses
    return pose
