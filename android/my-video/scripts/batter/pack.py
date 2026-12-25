"""Packs the dressed batter for three.js: public/film/batter.json (what is where) and batter.bin (the numbers).
Moving pieces carry every point at RATE frames a second as 16 bit steps; the rest ride on a bone."""
import json, os, sys
import bpy
import numpy as np
from scipy.ndimage import map_coordinates
sys.path.insert(0, os.path.dirname(__file__))
import gear
from body import A, Body, norm

OUT, TO, RATE, FPS, START, END = os.environ["OUT"], sys.argv[1], 120, 240, -0.42, 0.62
B = Body(); H = B.head; TIMES = np.arange(START, END + 1e-6, 1 / RATE); POSES = [(*B.at(t), B.face) for t in TIMES]
blob, pieces, size = [], [], 0


def put(a):
    global size
    a = np.ascontiguousarray(a); at = size; b = a.tobytes(); b += b"\0" * (-len(b) % 4); blob.append(b); size += len(b); return [at, int(a.size)]


def triangles(faces):
    out = []
    for f in faces:
        f = list(dict.fromkeys(int(i) for i in f))
        for k in range(1, len(f) - 1): out.append((f[0], f[k], f[k + 1]))
    return np.array(out, np.uint32)


def piece(name, finish, rest, faces, colour, frames=None, bone=None):
    d = dict(name=name, finish=finish, points=len(rest), index=put(triangles(faces)), rest=put(rest.astype("<f4")), colour=put(np.clip(np.sqrt(np.clip(colour, 0, 1)) * 255 + .5, 0, 255).astype(np.uint8)))
    if frames is None: d["bone"] = bone
    else: lo, hi = float(frames.min()), float(frames.max()); d.update(lo=lo, hi=hi, move=put(np.round((frames - lo) / (hi - lo) * 65535).astype("<u2")))
    pieces.append(d); print(f"{name:14} {len(rest):6} points")


def refine(v, faces, levels, *carry):
    m = bpy.data.meshes.new("r"); m.from_pydata(v.tolist(), [], faces); o = bpy.data.objects.new("r", m); bpy.context.scene.collection.objects.link(o)
    names = []
    for i, c in enumerate(carry):
        for j in range(0, c.shape[1], 3): a = m.attributes.new(f"c{i}_{j}", "FLOAT_VECTOR", "POINT"); a.data.foreach_set("vector", np.pad(c[:, j:j+3], ((0, 0), (0, 3 - c[:, j:j+3].shape[1]))).ravel()); names.append((i, j))
    s = o.modifiers.new("s", "SUBSURF"); s.levels = levels; e = o.evaluated_get(bpy.context.evaluated_depsgraph_get()).data; p = np.zeros(len(e.vertices) * 3); e.vertices.foreach_get("co", p)
    out = [np.zeros((len(e.vertices), c.shape[1] + 3)) for c in carry]
    for i, j in names: x = np.zeros(len(e.vertices) * 3); e.attributes[f"c{i}_{j}"].data.foreach_get("vector", x); out[i][:, j:j+3] = x.reshape(-1, 3)
    f = [list(q.vertices) for q in e.polygons]; bpy.data.objects.remove(o); return p.reshape(-1, 3), f, [x[:, :c.shape[1]] for x, c in zip(out, carry)]


def noise(p, scale, seed):
    g = np.random.default_rng(seed).random((24, 24, 24)); return map_coordinates(g, (p * scale).T % 24, order=1, mode="wrap")


bpy.ops.wm.read_factory_settings(use_empty=True)
# Skin: head and neck, arms from well inside the sleeve (it rides up in the swing), and the hands, which are the gloves' leather.
w = B.w[:13380]; bone = B.bones.index; hand = sum(w[:, [i for i, b in enumerate(B.bones) if b.endswith(s) and b.split("_")[0] in ("hand", "index", "middle", "ring", "pinky", "thumb")]].sum(1) for s in "lr")
near = lambda s: (B.rest[:13380] - H[f"upperarm_{s}"]) @ norm(H[f"lowerarm_{s}"] - H[f"upperarm_{s}"]) / np.linalg.norm(H[f"lowerarm_{s}"] - H[f"upperarm_{s}"])
sleeve = np.where(B.rest[:13380, 0] > 0, near("l"), near("r")); arm = (np.abs(B.rest[:13380, 0]) > .20) & (sleeve > .30) & (w[:, [bone(f"{b}_{s}") for b in ("thigh", "calf", "foot", "ball") for s in "lr"]].sum(1) < .01)
show = arm | (hand > .3) | (B.rest[:13380, 1] > H["neck_01"][1] - .055) & (np.abs(B.rest[:13380, 0]) < .13)
F = [B.faces[i] for i in B.groups["body"] if all(show[j] for j in B.faces[i])]; ids = np.array(sorted({i for f in F for i in f})); at = {i: k for k, i in enumerate(ids)}
v, f, (ww, hd) = refine(B.rest[ids], [[at[i] for i in q] for q in F], 1, w[ids], hand[ids][:, None]); ww /= ww.sum(1, keepdims=True); hd = hd[:, 0]
skin = np.array([.215, .115, .070]); col = np.tile(skin, (len(v), 1)); blot = noise(v, 70, 1) * .5 + noise(v, 190, 2) * .5; col *= (.86 + .28 * blot)[:, None]
eye = {s: B.rest[B.vg[f"helper-{s}-eye"]].mean(0) for s in "lr"}; E = eye["l"]; x = np.abs(v[:, 0]); front = v[:, 2] > E[2] - .06; head_ = v[:, 1] > H["head"][1] - .02
redder = np.exp(-(((x - .034) / .02) ** 2 + ((v[:, 1] - E[1] + .035) / .02) ** 2)) * front * .5 + np.exp(-((x / .016) ** 2 + ((v[:, 1] - E[1] + .038) / .016) ** 2)) * front * .5; col *= 1 + redder[:, None] * np.array([.30, -.06, -.10])
mouth = E[1] - .0685; beard = head_ * np.clip((E[1] - .040 - v[:, 1] + np.clip(x - .036, 0, .03) * 1.3) / .014, 0, 1) * np.clip((v[:, 1] - E[1] + .135) / .02, 0, 1) * (v[:, 2] > E[2] - .085) * (1 - np.exp(-((x / .024) ** 2 + ((v[:, 1] - mouth) / .0085) ** 2) ** 2))
col *= (1 - .74 * np.clip(beard * (.75 + .5 * noise(v, 420, 3)), 0, 1))[:, None]
brow = np.exp(-(((v[:, 1] - E[1] - .0205 + ((x - .036) / .024) ** 2 * .005) / .0042) ** 2)) * np.clip((x - .012) / .005, 0, 1) * np.clip((.058 - x) / .012, 0, 1) * front; col *= (1 - .86 * np.clip(brow, 0, 1))[:, None]
hair = head_ * np.clip((v[:, 1] - E[1] - .062) / .01, 0, 1) + head_ * np.clip((E[2] - .062 - v[:, 2]) / .012, 0, 1) * np.clip((v[:, 1] - E[1] + .062) / .012, 0, 1) * (x < .078); col = col * (1 - np.clip(hair, 0, 1))[:, None] + np.array([.012, .009, .008]) * np.clip(hair, 0, 1)[:, None]
lips = np.exp(-((x / .022) ** 2 + ((v[:, 1] - mouth) / .0065) ** 2) ** 2) * front; col = col * (1 - .5 * lips[:, None]) + np.array([.20, .072, .055]) * .5 * lips[:, None]
g = np.clip((hd - .55) / .25, 0, 1)[:, None]; col = col * (1 - g) + np.array(gear.OFF) * g
piece("skin", "skin", v, f, col, np.stack([B.skin(p[:2], v, ww) for p in POSES]))
for s in "lr":
    ids = B.vg[f"helper-{s}-eye"]; m = {i: k for k, i in enumerate(ids)}; v, f, _ = refine(B.rest[ids], [[m[i] for i in B.faces[q]] for q in B.groups[f"helper-{s}-eye"]], 1); c = v.mean(0); r = np.linalg.norm(v - c, axis=1).max(); d = np.arccos(np.clip(((v - c) / np.linalg.norm(v - c, axis=1, keepdims=True)) @ A(0, 0, 1), -1, 1))
    piece(f"eye_{s}", "eye", v - H["head"], f, np.where((d < .5)[:, None], np.array([.035, .015, .008]), np.array([.55, .52, .49])) * np.where(d < .2, .1, 1)[:, None], bone="head")
    p, f, c, w_ = gear.shoe(B, s); piece(f"shoe_{s}", "leather", p, f, c, np.stack([B.skin(q[:2], p, w_) for q in POSES]))
for n, c, trim in (("shirt", (.0125, .0145, .022), True), ("trousers", (.0125, .0145, .022), False)):
    z = np.load(f"{OUT}/{n}.npz"); v = z["rest"]; col = np.tile(np.array(c), (len(v), 1))
    if trim:
        q = np.maximum(*[((v - H[f"upperarm_{s}"]) @ norm(H[f"lowerarm_{s}"] - H[f"upperarm_{s}"]) / np.linalg.norm(H[f"lowerarm_{s}"] - H[f"upperarm_{s}"])) * ((v[:, 0] > .16) if s == "l" else (v[:, 0] < -.16)) for s in "lr"])
        col[(q > .725) & (np.abs(v[:, 0]) > .2)] = gear.GOLD; r = np.linalg.norm((v - H["neck_01"])[:, [0, 2]], axis=1); col[(v[:, 1] > H["neck_01"][1] + .008) & (r < .09)] = gear.GOLD
    else: s_ = np.abs(v[:, 2] - (H["thigh_l"][2] * .5 + H["calf_l"][2] * .5)) < .011; col[s_ & (np.abs(v[:, 0]) > .13)] = gear.GOLD
    fr = z["frames"][::FPS // RATE][:len(TIMES)]; piece(n, "cloth", v, z["faces"], col, fr)
for b, fin, v, f, c in gear.make(B).merged(): piece(f"{b}", ["leather", "shell", "steel", "band"][fin], v - H[b], f, c, bone=b)
used = sorted({p["bone"] for p in pieces if "bone" in p}); m = np.zeros((len(TIMES), len(used) + 1, 12))
for i, (R, P, (bat, top), face) in enumerate(POSES):
    for j, b in enumerate(used): m[i, j] = np.column_stack([R[b], P[b]]).T.ravel()
    m[i, -1, :9] = np.hstack([bat, top, face])
bones = put(m.astype("<f4")); json.dump(dict(rate=RATE, start=START, frames=len(TIMES), used=used, bones=bones, heads={b: H[b].tolist() for b in used}, pieces=pieces), open(f"{TO}/batter.json", "w")); open(f"{TO}/batter.bin", "wb").write(b"".join(blob)); print(round(size / 2**20, 1), "MB")
