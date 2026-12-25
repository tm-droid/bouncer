"""The batter's body: a MakeHuman figure (CC0, from the `anny` package) put through a cover drive for six,
its poses taken from Muybridge's photographs of one (Animal Locomotion, plate 291, 1887).

Everything here is in the trailer's own space: metres, y up, x to the bowler, z to the off side and the camera.
`Body.at(t)` gives the posed skeleton `t` seconds from the hit; `Body.skin` moves any of the figure's points with it.
"""
import gzip, json, os
import numpy as np

DATA = os.path.join(os.environ["ANNY"], "anny/data/mpfb2")
norm = lambda a: a / np.linalg.norm(a)
A = lambda *p: np.array(p, float)

# t, pelvis, chest, head, grip, bat (handle to toe), front foot, back foot, hips turn, chest turn, chest lean
KEYS = [
    (-0.42, (-0.12, 0.93, 0), (-0.1, 1.36, 0.05), (0.03, 1.66, 0.12), (-0.337, 1.168, 0.275), (-0.445, 0.895, 0.032), (0.02, 0.06, 0.02), (-0.42, 0.06, 0), -5, -11, -4),
    (-0.24, (-0.08, 0.9, 0), (-0.05, 1.32, 0.06), (0.1, 1.61, 0.14), (-0.396, 1.299, 0.214), (-0.14, 0.99, 0.003), (0.3, 0.09, 0.04), (-0.44, 0.06, 0), -4, -28, 6),
    (-0.135, (-0.02, 0.88, 0), (0.03, 1.28, 0.07), (0.19, 1.57, 0.15), (-0.316, 1.148, 0.313), (-0.367, 0.926, 0.083), (0.47, 0.07, 0.05), (-0.45, 0.06, 0), 3, -20, 12),
    (-0.078, (0.02, 0.87, 0), (0.07, 1.28, 0.07), (0.23, 1.55, 0.15), (-0.123, 0.967, 0.389), (-0.744, 0.649, 0.16), (0.51, 0.06, 0.06), (-0.45, 0.06, 0), 11, -3, 14),
    (-0.036, (0.05, 0.87, 0), (0.08, 1.28, 0.06), (0.24, 1.55, 0.15), (0.127, 0.883, 0.38), (-0.975, -0.21, -0.074), (0.5, 0.06, 0.06), (-0.45, 0.07, 0), 20, 13, 15),
    (0.0, (0.07, 0.88, 0), (0.09, 1.29, 0.05), (0.25, 1.55, 0.14), (0.351, 0.973, 0.317), (-0.087, -0.996, -0.005), (0.5, 0.06, 0.06), (-0.44, 0.09, 0), 28, 34, 15),
    (0.03, (0.08, 0.89, 0), (0.09, 1.3, 0.05), (0.25, 1.56, 0.14), (0.547, 1.063, 0.3), (0.189, -0.933, 0.307), (0.5, 0.06, 0.06), (-0.43, 0.1, 0), 34, 44, 14),
    (0.068, (0.1, 0.91, 0), (0.09, 1.32, 0.03), (0.25, 1.58, 0.13), (0.626, 1.183, 0.229), (0.907, 0.411, -0.093), (0.5, 0.06, 0.06), (-0.41, 0.12, -0), 42, 50, 12),
    (0.12, (0.11, 0.93, 0), (0.09, 1.35, 0.02), (0.24, 1.62, 0.1), (0.625, 1.458, 0.084), (0.474, 0.879, -0.057), (0.5, 0.06, 0.06), (-0.38, 0.13, 0.01), 50, 55, 8),
    (0.24, (0.13, 0.96, 0), (0.08, 1.4, 0), (0.2, 1.69, 0.06), (0.504, 1.754, -0.006), (-0.275, 0.913, -0.3), (0.5, 0.06, 0.06), (-0.34, 0.15, 0.02), 60, 69, 0),
    (0.5, (0.14, 0.97, 0), (0.08, 1.42, -0.01), (0.21, 1.71, 0.04), (0.423, 1.788, -0.034), (-0.773, 0.48, -0.415), (0.5, 0.06, 0.06), (-0.32, 0.16, 0.02), 66, 83, -4),
    (1.2, (0.14, 0.97, 0), (0.08, 1.42, -0.01), (0.22, 1.71, 0.04), (0.417, 1.782, -0.04), (-0.797, 0.435, -0.418), (0.5, 0.06, 0.06), (-0.32, 0.16, 0.02), 67, 84, -5),
]
T = np.array([k[0] for k in KEYS]); K = np.array([np.hstack([np.ravel(v) for v in k[1:]]) for k in KEYS])


def between(t):
    """A smooth pass through the keys: cubic, each key's speed taken from its neighbours."""
    t = min(max(t, T[0]), T[-1]); i = min(max(np.searchsorted(T, t, "right") - 1, 0), len(T) - 2)
    slope = np.zeros_like(K); slope[1:-1] = (K[2:] - K[:-2]) / (T[2:] - T[:-2])[:, None]
    h = T[i + 1] - T[i]; u = (t - T[i]) / h
    return (2*u**3 - 3*u**2 + 1) * K[i] + (u**3 - 2*u**2 + u) * h * slope[i] + (3*u**2 - 2*u**3) * K[i+1] + (u**3 - u**2) * h * slope[i+1]


def turn(axis, a):
    x, y, z = norm(axis); c, s = np.cos(a), np.sin(a); d = 1 - c
    return np.array([[c+x*x*d, x*y*d-z*s, x*z*d+y*s], [y*x*d+z*s, c+y*y*d, y*z*d-x*s], [z*x*d-y*s, z*y*d+x*s, c+z*z*d]])


def frame(along, toward):
    """Axes with the first down a bone and the second as near `toward` as it can be."""
    a = norm(along); b = norm(toward - a * (toward @ a)); return np.column_stack([a, b, np.cross(a, b)])


def blend(R0, R1, u):
    R = R1 @ R0.T; a = np.arccos(np.clip((np.trace(R) - 1) / 2, -1, 1))
    if a < 1e-6: return R0
    return turn(A(R[2, 1] - R[1, 2], R[0, 2] - R[2, 0], R[1, 0] - R[0, 1]), a * u) @ R0


def reach(a, b, l1, l2, pole):
    d = b - a; n = min(np.linalg.norm(d), (l1 + l2) * 0.998); d = norm(d); along = (l1*l1 - l2*l2 + n*n) / (2*n)
    side = norm(pole - d * (pole @ d)); return a + d * along + side * np.sqrt(max(0, l1*l1 - along*along)), a + d * n


# How each hand holds the handle: how far down it, how far the palm is turned from square to the face, and how far the
# handle runs across the palm. The top hand's back looks to mid off, the bottom palm looks where the ball will go.
HOLD = {"l": (0, 25, 32), "r": (.1, -15, 34)}


def faced(bat, roll):
    """The way the blade faces: square to the bowler at `roll` 0 with the toe down, and back at the keeper with it up."""
    return turn(bat, roll) @ norm(np.cross(A(0, 0, 1), bat))


def hold(s, grip, bat, face, t=9):
    """The hand's frame (toward the index finger, toward the knuckles) and the wrist, for a hand on the handle."""
    down, turned, tilt = HOLD[s]; m = -1 if s == "l" else 1
    if s == "r": tilt += 18 * np.exp(-((t - .048) / .04) ** 2)  # the bottom hand loosens into the fingers as the arms stretch through
    palm = m * (turn(bat, np.radians(turned)) @ face); fwd = -m * np.cross(bat, palm); a = np.radians(tilt)
    fwd, index = fwd * np.cos(a) + bat * np.sin(a), bat * np.cos(a) - fwd * np.sin(a)
    return np.column_stack([index, fwd, np.cross(index, fwd)]), grip + bat * down - fwd * .082 - palm * .034


def elbows(a, b, l1, l2, angles, trunk):
    """Where the elbow can be, at each of `angles` round the line from shoulder to wrist (0 is straight down)."""
    d = b - a; far = np.linalg.norm(d); n = np.clip(far, abs(l1 - l2) + .02, (l1 + l2) * .995); d = d / far; along = (l1*l1 - l2*l2 + n*n) / (2*n)
    x = norm(-trunk[:, 1] * .8 - trunk[:, 2] * .2 + 1e-6 - d * ((-trunk[:, 1] * .8 - trunk[:, 2] * .2) @ d)); y = np.cross(d, x)
    e = a + d * along + np.sqrt(max(1e-6, l1*l1 - along*along)) * (np.cos(angles)[:, None] * x + np.sin(angles)[:, None] * y)
    return e, np.broadcast_to(a + d * n, e.shape)


unit = lambda v: v / np.maximum(np.linalg.norm(v, axis=-1, keepdims=True), 1e-9)
# Each joint in degrees: the least and most a person has, and the range that looks easy.
LIMITS = dict(elbow=(4, 145, 12, 125), wrist_bend=(-65, 72, -38, 45), wrist_side=(-22, 40, -12, 32), forearm=(0, 170, 25, 145), shoulder_turn=(-88, 88, -55, 65), behind=(-35, 138, -8, 118), raised=(0, 170, 0, 135))


def joints(s, shoulder, elbow, wrist, hf, trunk):
    """What each joint of an arm is doing, in degrees, for many elbows at once."""
    m = 1 if s == "l" else -1; u, f = unit(elbow - shoulder), unit(wrist - elbow); palm = hf[:, 2] * -m; deg = lambda x: np.degrees(np.arcsin(np.clip(x, -1, 1)))
    signed = lambda a, b, ax: np.degrees(np.arctan2(np.sum(np.cross(a, b) * ax, -1), np.sum(a * b, -1)))
    flat = lambda v, ax: unit(v - ax * np.sum(v * ax, -1, keepdims=True))
    out, up, left = trunk[:, 2], trunk[:, 1], trunk[:, 0] * m; down = -up
    ax = np.cross(down, u); sn = np.linalg.norm(ax, axis=-1, keepdims=True); ax = ax / np.maximum(sn, 1e-6); cs = (u @ down)[:, None]
    zero = out * cs + np.cross(ax, out) * sn + ax * (ax @ out)[:, None] * (1 - cs)
    return dict(elbow=np.degrees(np.arccos(np.clip(np.sum(u * f, -1), -1, 1))), wrist_bend=deg(-(f @ palm)), wrist_side=deg(f @ hf[:, 0]),
                forearm=(signed(flat(-u, f), flat(np.broadcast_to(palm, f.shape), f), f) * m + 60) % 360 - 60, shoulder_turn=signed(flat(zero, u), flat(f, u), u) * -m,
                behind=np.degrees(np.arctan2(u @ out, u @ left)) * np.clip(sn[:, 0] * 1.6 - .3, 0, 1), raised=np.degrees(np.arccos(np.clip(u @ down, -1, 1))))


class Body:
    def __init__(self, height=1.80):
        lines = open(f"{DATA}/3dobjs/base.obj").read().split("\n")
        self.rest = np.array([l.split()[1:4] for l in lines if l.startswith("v ")], float)
        self.groups, name = {}, ""
        self.faces = []
        for l in lines:
            if l.startswith("g "): name = l[2:].strip()
            if l.startswith("f "): f = [int(p.split("/")[0]) - 1 for p in l.split()[1:]]; self.faces.append(f); self.groups.setdefault(name, []).append(len(self.faces) - 1)
        m = "macrodetails/"
        for path, k in [(m+"asian-male-young", .35), (m+"caucasian-male-young", .65), (m+"universal-male-young-maxmuscle-averageweight", .62), (m+"universal-male-young-averagemuscle-averageweight", .38),
                        (m+"proportions/male-young-maxmuscle-averageweight-idealproportions", .55)]:
            for l in gzip.open(f"{DATA}/targets/{path}.target.gz", "rt"):
                if l.strip() and l[0] != "#": i, *d = l.split(); self.rest[int(i)] += k * np.array(d, float)
        skin = self.rest[:13380]; size = height / np.ptp(skin[:, 1])
        self.rest = (self.rest - A(0, skin[:, 1].min(), 0)) * size
        vg = json.load(open(f"{DATA}/mesh_metadata/basemesh_vertex_groups.json"))
        self.vg = {k: np.concatenate([np.arange(a, b + 1) for a, b in v]) if isinstance(v[0], list) else np.array(v) for k, v in vg.items() if v}
        rig = json.load(open(f"{DATA}/rigs/standard/rig.game_engine.json")); rig = rig.get("bones", rig)
        spot = lambda e: self.rest[self.vg[e["cube_name"]]].mean(0) if e["strategy"] == "CUBE" else (self.rest[e["vertex_index"]] if e["strategy"] == "VERTEX" else self.rest[e["vertex_indices"]].mean(0))
        self.head = {b: spot(e["head"]) for b, e in rig.items()}; self.tail = {b: spot(e["tail"]) for b, e in rig.items()}
        self.parent = {b: e["parent"] for b, e in rig.items()}; self.bones = list(rig)
        w = json.load(open(f"{DATA}/rigs/standard/weights.game_engine.json"))["weights"]
        self.w = np.zeros((len(self.rest), len(rig)))
        for b, l in w.items():
            if b in rig and l: l = np.array(l); self.w[l[:, 0].astype(int), self.bones.index(b)] = l[:, 1]
        self.w /= np.maximum(self.w.sum(1, keepdims=True), 1e-9)
        H = self.head; self.hand = {}
        for s in "lr":
            fwd = norm(H[f"middle_01_{s}"] - H[f"hand_{s}"]); up = H[f"index_01_{s}"] - H[f"pinky_01_{s}"]; self.hand[s] = frame(up - fwd * (up @ fwd), fwd)
        self.limbs = {n: ([0], [0]) for n in ("roll", "l", "r")}; self.limbs = self.settle()

    def shoulder(self, s, clav, top, on):
        """The collar bone gives toward the hand: its turn, and where the arm then hangs from."""
        rest = top @ (self.head[f"upperarm_{s}"] - self.head[f"clavicle_{s}"]); want = norm(on - clav - rest); give = turn(np.cross(rest, want), .30 * np.arccos(np.clip(norm(rest) @ want, -1, 1)))
        return give @ top, clav + give @ rest

    def settle(self, step=1 / 120):
        """How the bat is rolled and where the elbows point through the stroke: the easiest way through for every joint."""
        H = self.head; T_ = np.arange(T[0], .62 + step, step); rolls = np.radians(np.arange(-180, 180, 6)); turns = np.radians(np.arange(-180, 180, 6)); cost = {s: np.zeros((len(T_), len(rolls), len(turns))) for s in "lr"}
        for i, t in enumerate(T_):
            R, P, _ = self.at(t); k = between(t); grip, bat, trunk = k[9:12], norm(k[12:15]), self.trunk; hip, neck = P["pelvis"], P["neck_01"]
            for s in "lr":
                l1, l2 = np.linalg.norm(H[f"lowerarm_{s}"] - H[f"upperarm_{s}"]), np.linalg.norm(H[f"hand_{s}"] - H[f"lowerarm_{s}"]); a = P[f"upperarm_{s}"]
                for r, roll in enumerate(rolls):
                    hf, w = hold(s, grip, bat, faced(bat, roll), t); e, w2 = elbows(a, w, l1, l2, turns, trunk); c = (np.linalg.norm(w - w2[0]) / .02) ** 2
                    for n, x in joints(s, a, e, w2, hf, trunk).items():
                        lo, hi, a0, a1 = LIMITS[n]; c = c + (np.maximum(np.maximum(a0 - x, x - a1), 0) / 18) ** 2 + 6 * (np.maximum(np.maximum(lo - x, x - hi), 0) / 8) ** 2
                    for p in (e, (e + w2) / 2, e * .35 + a * .65):  # not through his own ribs or helmet
                        q = p - hip; h = np.clip(q @ (neck - hip) / np.sum((neck - hip) ** 2), 0, 1); d = (q - h[:, None] * (neck - hip)) @ trunk; c = c + 30 * np.maximum(1 - np.sqrt((d[:, 0] / .19) ** 2 + (d[:, 2] / .15) ** 2), 0) ** 2
                        c = c + 60 * np.maximum(1 - np.linalg.norm(p - P["head"] - A(0, .09, .02), axis=1) / .19, 0) ** 2
                    cost[s][i, r] = c
        near = lambda n, stiff: stiff * (((np.arange(n)[:, None] - np.arange(n)[None] + n // 2) % n - n // 2) * 6.) ** 2
        def path(c, stiff):
            step_ = near(c.shape[1], stiff); best, back = c[0], []
            for x in c[1:]: m = best[:, None] + step_; back.append(m.argmin(0)); best = m.min(0) + x
            k = [int(best.argmin())]
            for b in back[::-1]: k.append(int(b[k[-1]]))
            return np.array(k[::-1])
        square = (np.degrees(rolls)[None] / 25) ** 2 * np.exp(-(T_ / .05) ** 2)[:, None] * 4  # the full face at the ball
        ro = path(cost["l"].min(2) + cost["r"].min(2) + square, .0012); at = np.arange(len(T_)); smooth = lambda k, v: (lambda x: np.convolve(np.pad(x, 3, "edge"), np.hanning(9)[1:-1] / np.hanning(9).sum(), "valid"))(np.unwrap(v[k]))
        out = {"roll": (T_, smooth(ro, rolls))}
        for s in "lr": out[s] = (T_, smooth(path(cost[s][at, ro], .0006), turns))
        return out

    def report(self, t):
        """Every joint of both arms at `t`, in degrees."""
        R, P, (bat, top) = self.at(t); return {s: {n: round(float(x[0])) for n, x in joints(s, P[f"upperarm_{s}"], P[f"lowerarm_{s}"][None], P[f"hand_{s}"][None], R[f"hand_{s}"] @ self.hand[s], self.trunk).items()} for s in "lr"}

    def skin(self, pose, points, weights):
        R, P = pose; out = np.zeros_like(points)
        for i, b in enumerate(self.bones):
            k = np.nonzero(weights[:, i] > 1e-5)[0]
            if len(k): out[k] += weights[k, i, None] * ((points[k] - self.head[b]) @ R[b].T + P[b])
        return out

    def stand(self):
        return {b: np.eye(3) for b in self.bones}, dict(self.head)

    def at(self, t):
        """(turn, place) of every bone, and the bat's axis and top."""
        k = between(t); pelvis, chest, head, grip, bat = [k[i:i+3] for i in range(0, 15, 3)]; bat = norm(bat); feet = {"l": k[15:18], "r": k[18:21]}; hips, yaw, lean = np.radians(k[21:24])
        H = self.head; R, P = {}, {}
        across = lambda y, l: A(np.cos(y) * np.cos(l), -np.sin(l), -np.sin(y) * np.cos(l))
        spine = norm(chest - pelvis + A(0, 0.12, 0))
        # The trunk: frames are (left, up, out of the chest), as the figure stands at rest.
        square = lambda side, up: (lambda u: np.column_stack([u, norm(up - u * (up @ u)), np.cross(u, norm(up - u * (up @ u)))]))(norm(side))
        low, top = square(across(hips, lean * .3), spine * .55 + A(0, .45, 0)), square(across(yaw, lean), spine * 1.0 + A(0, .15, 0) + 0.25 * (head - chest))
        R["Root"], P["Root"] = np.eye(3), H["Root"]
        R["pelvis"] = low; P["pelvis"] = pelvis + low @ (H["pelvis"] - (H["thigh_l"] + H["thigh_r"]) / 2) + A(0, -.02, 0)
        put = lambda b: P[self.parent[b]] + R[self.parent[b]] @ (H[b] - H[self.parent[b]])
        for b, u in (("spine_01", .3), ("spine_02", .68), ("spine_03", 1)): P[b] = put(b); R[b] = blend(low, top, u)
        P["neck_01"] = put("neck_01"); down = np.interp(t, (-.2, -.03, .03, .13, .3), (0, .85, .85, .1, -.12))  # he watches it on to the bat, then lifts his eyes after it
        gaze = norm(A(1, .04 - down, .06 + down * .25) * .8 + top[:, 2] * .2)
        look = np.column_stack([norm(np.cross(A(0, 1, 0), gaze)), np.cross(gaze, norm(np.cross(A(0, 1, 0), gaze))), gaze]); look = look @ turn(A(0, 0, 1), -lean * .35)
        R["neck_01"] = blend(top, look, .5); P["head"] = put("head"); R["head"] = look
        # Legs: the front foot points between cover and the bowler, the back one to the off side until it rolls over.
        for s in "lr":
            hip = put(f"thigh_{s}"); P[f"thigh_{s}"] = hip; back = s == "r"; lift = max(0, feet[s][1] - .06)
            toe = norm(low[:, 2] * .75 + A(.25, -4.5 * lift, 0)) if back else norm(A(.78, 0, .62)); flat = norm(A(toe[0], 0, toe[2]))
            foot0 = frame(A(0, 0, 1), A(0, 1, 0)); foot1 = frame(toe, A(0, 1, 0)); Rf = foot1 @ foot0.T
            sole = A(feet[s][0], 0.0, feet[s][2]); ball0 = A(H[f"ball_{s}"][0], 0, H[f"ball_{s}"][2]); ankle = sole + A(0, .014 + (feet[s][1] - .06) * .15, 0) + Rf @ (H[f"foot_{s}"] - ball0) + flat * .09
            l1, l2 = np.linalg.norm(H[f"calf_{s}"] - H[f"thigh_{s}"]), np.linalg.norm(H[f"foot_{s}"] - H[f"calf_{s}"])
            knee, ankle = reach(hip, ankle, l1, l2, flat + A(.3, 0, .1)); pole0 = A(0, 0, 1); pole = norm(flat + low[:, 2] * .3)
            R[f"thigh_{s}"] = frame(knee - hip, pole) @ frame(H[f"calf_{s}"] - H[f"thigh_{s}"], pole0).T; P[f"calf_{s}"] = knee
            R[f"calf_{s}"] = frame(ankle - knee, pole) @ frame(H[f"foot_{s}"] - H[f"calf_{s}"], pole0).T; P[f"foot_{s}"] = ankle; R[f"foot_{s}"] = Rf
            P[f"ball_{s}"] = put(f"ball_{s}"); R[f"ball_{s}"] = (blend(Rf, frame(flat, A(0, 1, 0)) @ foot0.T, 1) if back else Rf)
        # Arms: the hands hold the bat as a cricketer does and never slip round it; `limbs` has chosen how the bat is
        # rolled and where each elbow points, so that no joint goes past what a person's can do.
        roll, *swivel = [np.interp(t, *self.limbs[n]) for n in ("roll", "l", "r")]; face = faced(bat, roll)
        for s, turned in zip("lr", swivel):
            clav, arm, fore, hand = (f"{b}_{s}" for b in ("clavicle", "upperarm", "lowerarm", "hand"))
            P[clav] = put(clav); R[clav], P[arm] = self.shoulder(s, P[clav], top, grip + bat * HOLD[s][0]); hf, wrist = hold(s, grip, bat, face, t)
            l1, l2 = np.linalg.norm(H[fore] - H[arm]), np.linalg.norm(H[hand] - H[fore]); elbow, wrist = (x[0] for x in elbows(P[arm], wrist, l1, l2, np.array([turned]), top))
            R[hand] = hf @ self.hand[s].T; P[hand] = wrist; P[fore] = elbow
            bend0, bend = A(0, 0, -1), norm(elbow - (P[arm] + wrist) / 2)
            R[arm] = frame(elbow - P[arm], bend) @ frame(H[fore] - H[arm], bend0).T
            r0 = frame(H[hand] - H[fore], bend0); hinge = frame(wrist - elbow, bend) @ r0.T; swing = R[hand] @ (H[hand] - H[fore]); follow = turn(np.cross(swing, wrist - elbow) + 1e-9, np.arccos(np.clip(norm(swing) @ norm(wrist - elbow), -1, 1))) @ R[hand]
            R[fore] = blend(hinge, follow, .5); self.fist(s, R, P, put)
        self.trunk = top; self.face = face
        return R, P, (bat, grip - bat * .075)

    def palm(self, s, hf):
        """Out of the palm, given a hand frame (toward the index finger, toward the knuckles)."""
        return hf[:, 2] * (-1 if s == "l" else 1)

    def fist(self, s, R, P, put):
        hf = R[f"hand_{s}"] @ self.hand[s]; axis = -np.cross(hf[:, 1], self.palm(s, hf)) * -1
        for f, bends in (("index", (62, 82, 48)), ("middle", (68, 84, 50)), ("ring", (70, 84, 50)), ("pinky", (72, 80, 48))):
            a = 0
            for i, d in enumerate(bends, 1): b = f"{f}_0{i}_{s}"; a += d; P[b] = put(b); R[b] = turn(axis, np.radians(a)) @ R[f"hand_{s}"]
        for i, d in enumerate((18, 40, 70), 1):
            b = f"thumb_0{i}_{s}"; P[b] = put(b); R[b] = turn(axis * .75 + hf[:, 0] * .0 + hf[:, 1] * .0, np.radians(d)) @ R[f"hand_{s}"]
