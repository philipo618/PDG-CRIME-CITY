#!/usr/bin/env python3
"""
Builds verified Phase 2 GLB & PBR Texture assets under app/src/main/assets/game/.../phase2/
while keeping all 14 baseline GLBs strictly read-only and byte-identical.
"""
import copy
import json
import math
import os
import struct
import subprocess
import zipfile

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
TEX_DIR = os.path.join(ROOT, "app/src/main/assets/game/textures/phase2")
MOD_DIR = os.path.join(ROOT, "app/src/main/assets/game/models/phase2")
SRC_MAN = os.path.join(ROOT, "app/src/main/assets/game/models/02_CHARACTERS/casual-man.glb")
PACK_C2 = os.path.join(ROOT, "docs/asset-source-packs/PDG_Pack_C2_Roads_and_Props.zip")


def read_glb(path):
    with open(path, "rb") as f:
        data = f.read()
    magic, ver, length = struct.unpack("<III", data[:12])
    assert magic == 0x46546C67 and ver == 2
    c0_len, c0_type = struct.unpack("<II", data[12:20])
    assert c0_type == 0x4E4F534A
    gltf = json.loads(data[20 : 20 + c0_len].decode("utf-8"))
    c1_hdr = 20 + c0_len
    c1_len, c1_type = struct.unpack("<II", data[c1_hdr : c1_hdr + 8])
    assert c1_type == 0x004E4942
    bin_blob = data[c1_hdr + 8 : c1_hdr + 8 + c1_len]
    return gltf, bin_blob


def write_glb(path, gltf, bin_bytes):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    # Pad binary to 4 bytes
    bin_pad = (-len(bin_bytes)) % 4
    bin_chunk = bin_bytes + b"\x00" * bin_pad
    gltf["buffers"] = [{"byteLength": len(bin_chunk)}]
    json_bytes = json.dumps(gltf, separators=(",", ":")).encode("utf-8")
    json_pad = (-len(json_bytes)) % 4
    json_chunk = json_bytes + b" " * json_pad
    total_len = 12 + 8 + len(json_chunk) + 8 + len(bin_chunk)
    with open(path, "wb") as f:
        f.write(struct.pack("<III", 0x46546C67, 2, total_len))
        f.write(struct.pack("<II", len(json_chunk), 0x4E4F534A))
        f.write(json_chunk)
        f.write(struct.pack("<II", len(bin_chunk), 0x004E4942))
        f.write(bin_chunk)


def q_mul(a, b):
    x1, y1, z1, w1 = a
    x2, y2, z2, w2 = b
    return (
        w1 * x2 + x1 * w2 + y1 * z2 - z1 * y2,
        w1 * y2 - x1 * z2 + y1 * w2 + z1 * x2,
        w1 * z2 + x1 * y2 - y1 * x2 + z1 * w2,
        w1 * w2 - x1 * x2 - y1 * y2 - z1 * z2,
    )


def q_axis_angle(ax, ay, az, deg):
    ln = math.sqrt(ax * ax + ay * ay + az * az) or 1.0
    ax /= ln; ay /= ln; az /= ln
    half = math.radians(deg) * 0.5
    s = math.sin(half)
    return (ax * s, ay * s, az * s, math.cos(half))


def q_euler_xyz(rx_deg, ry_deg, rz_deg):
    qx = q_axis_angle(1, 0, 0, rx_deg)
    qy = q_axis_angle(0, 1, 0, ry_deg)
    qz = q_axis_angle(0, 0, 1, rz_deg)
    # ZYX standard intrinsic / XYZ extrinsic: qz * qy * qx
    return q_norm(q_mul(qz, q_mul(qy, qx)))


def q_norm(q):
    ln = math.sqrt(sum(c * c for c in q)) or 1.0
    return tuple(c / ln for c in q)


def q_arm_l_swing(swing_deg, abduct_z_deg=-41.5):
    # Arm pitch forward/back plus natural shoulder drop toward torso (-Z is inward on L)
    q_drop = q_axis_angle(0, 0, 1, abduct_z_deg)
    q_sw = q_axis_angle(1, 0, 0, swing_deg)
    return q_norm(q_mul(q_sw, q_drop))


def q_arm_r_swing(swing_deg, abduct_z_deg=41.5):
    q_drop = q_axis_angle(0, 0, 1, abduct_z_deg)
    q_sw = q_axis_angle(1, 0, 0, swing_deg)
    return q_norm(q_mul(q_sw, q_drop))


def q_elbow_l(bend_deg):
    # LowerArm_L bends forward along calibrated local elbow axis
    return q_axis_angle(-0.805, -0.495, 0.326, bend_deg)


def q_elbow_r(bend_deg):
    return q_axis_angle(-0.805, 0.495, -0.326, bend_deg)


class BinBuilder:
    def __init__(self, initial_bytes=b""):
        self.buf = bytearray(initial_bytes)
        self._pad4()

    def _pad4(self):
        pad = (-len(self.buf)) % 4
        if pad:
            self.buf.extend(b"\x00" * pad)

    def add_bytes(self, gltf, raw_bytes, target=None):
        self._pad4()
        offset = len(self.buf)
        self.buf.extend(raw_bytes)
        bv = {"buffer": 0, "byteOffset": offset, "byteLength": len(raw_bytes)}
        if target is not None:
            bv["target"] = target
        idx = len(gltf["bufferViews"])
        gltf["bufferViews"].append(bv)
        self._pad4()
        return idx

    def add_floats(self, gltf, seq, acc_type, target=None, include_minmax=False):
        raw = b"".join(struct.pack("<" + "f" * len(v), *v) if isinstance(v, (tuple, list)) else struct.pack("<f", v) for v in seq)
        bv_idx = self.add_bytes(gltf, raw, target=target)
        acc = {
            "bufferView": bv_idx,
            "componentType": 5126,
            "count": len(seq),
            "type": acc_type,
        }
        if include_minmax and seq:
            if acc_type == "SCALAR":
                acc["min"] = [float(min(seq))]
                acc["max"] = [float(max(seq))]
            else:
                dims = len(seq[0])
                acc["min"] = [float(min(v[d] for v in seq)) for d in range(dims)]
                acc["max"] = [float(max(v[d] for v in seq)) for d in range(dims)]
        idx = len(gltf["accessors"])
        gltf["accessors"].append(acc)
        return idx


def read_accessor_vec(gltf, blob, acc_idx, dims):
    acc = gltf["accessors"][acc_idx]
    bv = gltf["bufferViews"][acc["bufferView"]]
    off = bv["byteOffset"] + acc.get("byteOffset", 0)
    stride = bv.get("byteStride", dims * 4)
    fmt = "<" + "f" * dims
    return [struct.unpack(fmt, blob[off + i * stride : off + i * stride + dims * 4]) for i in range(acc["count"])]


def append_animation(gltf, bb, node_map, name, duration, keyframes_fn, steps=24, loop=True):
    times = [duration * (i / steps) for i in range(steps + 1)]
    t_acc = bb.add_floats(gltf, times, "SCALAR", include_minmax=True)
    channels = []
    samplers = []

    sample_frames = [keyframes_fn(i / steps) for i in range(steps)]
    if loop:
        sample_frames.append(sample_frames[0])
    else:
        sample_frames.append(keyframes_fn(1.0))

    # Gather all animated (node_name, path) pairs
    keys = list(sample_frames[0].keys())
    for node_name, path in keys:
        node_idx = node_map[node_name]
        vals = [frame[(node_name, path)] for frame in sample_frames]
        acc_type = "VEC3" if path == "translation" else "VEC4"
        out_acc = bb.add_floats(gltf, vals, acc_type)
        s_idx = len(samplers)
        samplers.append({"input": t_acc, "interpolation": "LINEAR", "output": out_acc})
        channels.append({"sampler": s_idx, "target": {"node": node_idx, "path": path}})

    gltf["animations"].append({"name": name, "channels": channels, "samplers": samplers})


def build_phase2_animations(gltf, bb, node_map):
    gltf["animations"] = []

    # 1. Idle (relaxed arms with natural 12° elbow bend, chest breathing, subtle head look)
    def anim_idle(u):
        p = u * 2.0 * math.pi
        breathe = math.sin(p * 2.0) * 1.4
        look = math.sin(p) * 5.0
        arm_sway = math.sin(p) * 1.2
        return {
            ("Hips", "translation"): (0.0, 0.964 + math.sin(p * 2.0) * 0.004, 0.0),
            ("Hips", "rotation"): q_euler_xyz(0.0, math.sin(p) * 1.2, math.sin(p) * 0.8),
            ("Spine", "rotation"): q_euler_xyz(1.5 + breathe * 0.3, -math.sin(p) * 0.8, 0.0),
            ("Chest", "rotation"): q_euler_xyz(breathe, -math.sin(p) * 1.2, 0.0),
            ("Neck", "rotation"): q_euler_xyz(-1.5, look * 0.35, 0.0),
            ("Head", "rotation"): q_euler_xyz(math.sin(p * 2.0) * 1.2, look, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(2.0 + arm_sway, -42.5),
            ("LowerArm_L", "rotation"): q_elbow_l(14.0 + breathe),
            ("UpperArm_R", "rotation"): q_arm_r_swing(2.0 - arm_sway, 42.5),
            ("LowerArm_R", "rotation"): q_elbow_r(14.0 + breathe),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-1.5, 0.0, -1.5),
            ("LowerLeg_L", "rotation"): q_euler_xyz(4.0, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-2.5, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(1.0, 0.0, 1.5),
            ("LowerLeg_R", "rotation"): q_euler_xyz(3.0, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-2.5, 0.0, 0.0),
        }

    # 2. Walk (natural confident stride)
    def anim_walk(u):
        p = u * 2.0 * math.pi
        leg_l = -26.0 * math.sin(p) - 2.0
        leg_r = 26.0 * math.sin(p) - 2.0
        knee_l = max(4.0, 48.0 * math.sin(p + 1.35))
        knee_r = max(4.0, -48.0 * math.sin(p + 1.35))
        arm_l = 18.0 * math.sin(p)
        arm_r = -18.0 * math.sin(p)
        return {
            ("Hips", "translation"): (0.0, 0.952 + abs(math.cos(p)) * 0.024, 0.0),
            ("Hips", "rotation"): q_euler_xyz(0.0, 5.5 * math.cos(p), 1.4 * math.sin(p)),
            ("Spine", "rotation"): q_euler_xyz(3.0, -3.5 * math.cos(p), 0.0),
            ("Chest", "rotation"): q_euler_xyz(1.5, -3.0 * math.cos(p), 0.0),
            ("Neck", "rotation"): q_euler_xyz(-2.5, 1.0 * math.cos(p), 0.0),
            ("Head", "rotation"): q_euler_xyz(0.0, 1.8 * math.cos(p), 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(arm_l, -41.0),
            ("LowerArm_L", "rotation"): q_elbow_l(18.0 + 10.0 * max(0.0, math.sin(p))),
            ("UpperArm_R", "rotation"): q_arm_r_swing(arm_r, 41.0),
            ("LowerArm_R", "rotation"): q_elbow_r(18.0 + 10.0 * max(0.0, -math.sin(p))),
            ("UpperLeg_L", "rotation"): q_euler_xyz(leg_l, 0.0, 0.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(knee_l, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-6.0 * math.sin(p), 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(leg_r, 0.0, 0.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(knee_r, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(6.0 * math.sin(p), 0.0, 0.0),
        }

    # 3. Run
    def anim_run(u):
        p = u * 2.0 * math.pi
        leg_l = -42.0 * math.sin(p) - 6.0
        leg_r = 42.0 * math.sin(p) - 6.0
        knee_l = max(12.0, 88.0 * math.sin(p + 1.15))
        knee_r = max(12.0, -88.0 * math.sin(p + 1.15))
        return {
            ("Hips", "translation"): (0.0, 0.915 + abs(math.cos(p)) * 0.055, 0.0),
            ("Hips", "rotation"): q_euler_xyz(4.0, 7.0 * math.cos(p), 0.0),
            ("Spine", "rotation"): q_euler_xyz(10.0, -5.0 * math.cos(p), 0.0),
            ("Chest", "rotation"): q_euler_xyz(3.0, -4.0 * math.cos(p), 0.0),
            ("Neck", "rotation"): q_euler_xyz(-8.0, 2.0 * math.cos(p), 0.0),
            ("Head", "rotation"): q_euler_xyz(-3.0, 3.0 * math.cos(p), 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(36.0 * math.sin(p) - 4.0, -39.0),
            ("LowerArm_L", "rotation"): q_elbow_l(78.0 + 16.0 * math.sin(p)),
            ("UpperArm_R", "rotation"): q_arm_r_swing(-36.0 * math.sin(p) - 4.0, 39.0),
            ("LowerArm_R", "rotation"): q_elbow_r(78.0 - 16.0 * math.sin(p)),
            ("UpperLeg_L", "rotation"): q_euler_xyz(leg_l, 0.0, 0.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(knee_l, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-16.0 * math.sin(p), 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(leg_r, 0.0, 0.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(knee_r, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(16.0 * math.sin(p), 0.0, 0.0),
        }

    # 4. Sprint
    def anim_sprint(u):
        p = u * 2.0 * math.pi
        leg_l = -56.0 * math.sin(p) - 10.0
        leg_r = 56.0 * math.sin(p) - 10.0
        knee_l = max(14.0, 104.0 * math.sin(p + 1.1))
        knee_r = max(14.0, -104.0 * math.sin(p + 1.1))
        return {
            ("Hips", "translation"): (0.0, 0.895 + abs(math.cos(p)) * 0.068, 0.0),
            ("Hips", "rotation"): q_euler_xyz(8.0, 9.0 * math.cos(p), 0.0),
            ("Spine", "rotation"): q_euler_xyz(16.0, -7.0 * math.cos(p), 0.0),
            ("Chest", "rotation"): q_euler_xyz(5.0, -5.0 * math.cos(p), 0.0),
            ("Neck", "rotation"): q_euler_xyz(-14.0, 3.0 * math.cos(p), 0.0),
            ("Head", "rotation"): q_euler_xyz(-5.0, 3.0 * math.cos(p), 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(52.0 * math.sin(p) - 8.0, -38.0),
            ("LowerArm_L", "rotation"): q_elbow_l(92.0 + 18.0 * math.sin(p)),
            ("UpperArm_R", "rotation"): q_arm_r_swing(-52.0 * math.sin(p) - 8.0, 38.0),
            ("LowerArm_R", "rotation"): q_elbow_r(92.0 - 18.0 * math.sin(p)),
            ("UpperLeg_L", "rotation"): q_euler_xyz(leg_l, 0.0, 0.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(knee_l, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-20.0 * math.sin(p), 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(leg_r, 0.0, 0.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(knee_r, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(20.0 * math.sin(p), 0.0, 0.0),
        }

    # 5. Jump (airborne athletic tuck)
    def anim_jump(u):
        p = u * 2.0 * math.pi
        hover = math.sin(p) * 3.0
        return {
            ("Hips", "translation"): (0.0, 0.90, 0.0),
            ("Hips", "rotation"): q_euler_xyz(6.0, 0.0, 0.0),
            ("Spine", "rotation"): q_euler_xyz(8.0, 0.0, 0.0),
            ("Chest", "rotation"): q_euler_xyz(4.0, 0.0, 0.0),
            ("Neck", "rotation"): q_euler_xyz(-8.0, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(-4.0, 0.0, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(32.0 + hover, -26.0),
            ("LowerArm_L", "rotation"): q_elbow_l(68.0),
            ("UpperArm_R", "rotation"): q_arm_r_swing(20.0 - hover, 26.0),
            ("LowerArm_R", "rotation"): q_elbow_r(62.0),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-52.0, 0.0, 0.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(78.0, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(14.0, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(-34.0, 0.0, 0.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(58.0, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(10.0, 0.0, 0.0),
        }

    # 6. Crouch_Idle (real skeletal crouch — knees flexed, hips dropped cleanly to ground)
    def anim_crouch_idle(u):
        p = u * 2.0 * math.pi
        br = math.sin(p) * 1.6
        return {
            ("Hips", "translation"): (0.0, 0.61 + br * 0.004, 0.0),
            ("Hips", "rotation"): q_euler_xyz(6.0, -4.0, 0.0),
            ("Spine", "rotation"): q_euler_xyz(16.0 + br, 2.0, 0.0),
            ("Chest", "rotation"): q_euler_xyz(10.0, 4.0, 0.0),
            ("Neck", "rotation"): q_euler_xyz(-18.0, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(-10.0, math.sin(p * 0.5) * 4.0, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(22.0, -34.0),
            ("LowerArm_L", "rotation"): q_elbow_l(54.0),
            ("UpperArm_R", "rotation"): q_arm_r_swing(24.0, 34.0),
            ("LowerArm_R", "rotation"): q_elbow_r(56.0),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-66.0, -4.0, -3.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(86.0, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-22.0, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(-54.0, 4.0, 3.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(74.0, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-18.0, 0.0, 0.0),
        }

    # 7. Crouch_Walk (low stealth movement)
    def anim_crouch_walk(u):
        p = u * 2.0 * math.pi
        return {
            ("Hips", "translation"): (0.0, 0.59 + abs(math.cos(p)) * 0.025, 0.0),
            ("Hips", "rotation"): q_euler_xyz(8.0, 6.0 * math.cos(p), 0.0),
            ("Spine", "rotation"): q_euler_xyz(18.0, -4.0 * math.cos(p), 0.0),
            ("Chest", "rotation"): q_euler_xyz(8.0, -3.0 * math.cos(p), 0.0),
            ("Neck", "rotation"): q_euler_xyz(-18.0, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(-10.0, 0.0, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(20.0 + 18.0 * math.sin(p), -34.0),
            ("LowerArm_L", "rotation"): q_elbow_l(62.0),
            ("UpperArm_R", "rotation"): q_arm_r_swing(20.0 - 18.0 * math.sin(p), 34.0),
            ("LowerArm_R", "rotation"): q_elbow_r(62.0),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-62.0 - 22.0 * math.sin(p), 0.0, -2.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(82.0 + 18.0 * math.sin(p + 1.0), 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-20.0, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(-62.0 + 22.0 * math.sin(p), 0.0, 2.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(82.0 - 18.0 * math.sin(p + 1.0), 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-20.0, 0.0, 0.0),
        }

    # 8. Interact / Action reach & talk gesture
    def anim_interact(u):
        arc = math.sin(u * math.pi)
        return {
            ("Hips", "translation"): (0.0, 0.955 - 0.03 * arc, 0.0),
            ("Hips", "rotation"): q_euler_xyz(0.0, -8.0 * arc, 0.0),
            ("Spine", "rotation"): q_euler_xyz(10.0 * arc, 6.0 * arc, 0.0),
            ("Chest", "rotation"): q_euler_xyz(6.0 * arc, 8.0 * arc, 0.0),
            ("Neck", "rotation"): q_euler_xyz(-4.0 * arc, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(6.0 * math.sin(u * 2.0 * math.pi), 4.0 * arc, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(6.0 * arc, -41.0),
            ("LowerArm_L", "rotation"): q_elbow_l(22.0),
            ("UpperArm_R", "rotation"): q_arm_r_swing(68.0 * arc, 35.0),
            ("LowerArm_R", "rotation"): q_elbow_r(36.0 + 28.0 * arc),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-4.0 * arc, 0.0, -1.5),
            ("LowerLeg_L", "rotation"): q_euler_xyz(8.0 * arc, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-4.0 * arc, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(4.0 * arc, 0.0, 1.5),
            ("LowerLeg_R", "rotation"): q_euler_xyz(6.0 * arc, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-3.0 * arc, 0.0, 0.0),
        }

    # 9. Enter_Vehicle (step-in & duck hip drop)
    def anim_enter_vehicle(u):
        k = math.sin(u * math.pi * 0.5)
        return {
            ("Hips", "translation"): (0.0, 0.96 - 0.38 * k, 0.0),
            ("Hips", "rotation"): q_euler_xyz(8.0 * k, 32.0 * k, 0.0),
            ("Spine", "rotation"): q_euler_xyz(14.0 * k, -14.0 * k, 0.0),
            ("Chest", "rotation"): q_euler_xyz(6.0 * k, 0.0, 0.0),
            ("Neck", "rotation"): q_euler_xyz(-10.0 * k, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(-6.0 * k, -15.0 * k, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(45.0 * k, -36.0),
            ("LowerArm_L", "rotation"): q_elbow_l(25.0 + 40.0 * k),
            ("UpperArm_R", "rotation"): q_arm_r_swing(35.0 * k, 36.0),
            ("LowerArm_R", "rotation"): q_elbow_r(25.0 + 35.0 * k),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-55.0 * k, 0.0, 0.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(72.0 * k, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-12.0 * k, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(-42.0 * k, 0.0, 0.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(58.0 * k, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-10.0 * k, 0.0, 0.0),
        }

    # 10. Drive_Seated (hands gripping steering wheel, thighs & knees seated cleanly!)
    def anim_drive_seated(u):
        p = u * 2.0 * math.pi
        micro = math.sin(p) * 1.2
        return {
            ("Hips", "translation"): (0.0, 0.56, 0.0),
            ("Hips", "rotation"): q_euler_xyz(-12.0, 0.0, 0.0),
            ("Spine", "rotation"): q_euler_xyz(4.0, 0.0, 0.0),
            ("Chest", "rotation"): q_euler_xyz(4.0, micro, 0.0),
            ("Neck", "rotation"): q_euler_xyz(4.0, 0.0, 0.0),
            ("Head", "rotation"): q_euler_xyz(2.0, math.sin(p) * 3.0, 0.0),
            ("UpperArm_L", "rotation"): q_arm_l_swing(52.0 + micro, -34.0),
            ("LowerArm_L", "rotation"): q_elbow_l(52.0),
            ("UpperArm_R", "rotation"): q_arm_r_swing(52.0 - micro, 34.0),
            ("LowerArm_R", "rotation"): q_elbow_r(52.0),
            ("UpperLeg_L", "rotation"): q_euler_xyz(-78.0, 0.0, -3.0),
            ("LowerLeg_L", "rotation"): q_euler_xyz(76.0, 0.0, 0.0),
            ("Foot_L", "rotation"): q_euler_xyz(-6.0, 0.0, 0.0),
            ("UpperLeg_R", "rotation"): q_euler_xyz(-78.0, 0.0, 3.0),
            ("LowerLeg_R", "rotation"): q_euler_xyz(76.0, 0.0, 0.0),
            ("Foot_R", "rotation"): q_euler_xyz(-6.0, 0.0, 0.0),
        }

    append_animation(gltf, bb, node_map, "Idle", 4.0, anim_idle, steps=32)
    append_animation(gltf, bb, node_map, "Walk", 1.05, anim_walk, steps=24)
    append_animation(gltf, bb, node_map, "Run", 0.72, anim_run, steps=20)
    append_animation(gltf, bb, node_map, "Sprint", 0.54, anim_sprint, steps=18)
    append_animation(gltf, bb, node_map, "Jump", 0.80, anim_jump, steps=16)
    append_animation(gltf, bb, node_map, "Crouch_Idle", 2.4, anim_crouch_idle, steps=20)
    append_animation(gltf, bb, node_map, "Crouch_Walk", 0.95, anim_crouch_walk, steps=20)
    append_animation(gltf, bb, node_map, "Interact", 1.15, anim_interact, steps=20, loop=False)
    append_animation(gltf, bb, node_map, "Enter_Vehicle", 0.65, anim_enter_vehicle, steps=14, loop=False)
    append_animation(gltf, bb, node_map, "Drive_Seated", 2.2, anim_drive_seated, steps=18)


def add_texture_from_file(gltf, bb, tex_path, name):
    with open(tex_path, "rb") as f:
        img_bytes = f.read()
    bv_idx = bb.add_bytes(gltf, img_bytes)
    img_idx = len(gltf["images"])
    gltf["images"].append({"name": name, "mimeType": "image/jpeg", "bufferView": bv_idx})
    tex_idx = len(gltf["textures"])
    gltf["textures"].append({"name": name, "sampler": 0, "source": img_idx})
    return tex_idx


def add_skin3_uvs(gltf, blob, bb):
    # Primitive 0 (Skin_3) lacks TEXCOORD_0; synthesize cylindrical-arm/torso UVs from POSITION
    prim0 = gltf["meshes"][0]["primitives"][0]
    pos_acc = prim0["attributes"]["POSITION"]
    pts = read_accessor_vec(gltf, blob, pos_acc, 3)
    uvs = []
    for (x, y, z) in pts:
        u = ((math.atan2(x, z) / (2.0 * math.pi)) + 0.5) * 2.0
        v = ((y - 0.05) / 1.65) * 2.0
        uvs.append((u, v))
    uv_acc = bb.add_floats(gltf, uvs, "VEC2", target=34962)
    prim0["attributes"]["TEXCOORD_0"] = uv_acc


def reshape_female_silhouette(gltf, blob, bb):
    """Subtly refines mesh vertices on cloned pedestrian GLBs for genuine male/female silhouette variety."""
    new_blob = bytearray(blob)
    for p_idx, prim in enumerate(gltf["meshes"][0]["primitives"]):
        pos_acc_idx = prim["attributes"]["POSITION"]
        acc = gltf["accessors"][pos_acc_idx]
        bv = gltf["bufferViews"][acc["bufferView"]]
        off = bv["byteOffset"] + acc.get("byteOffset", 0)
        stride = bv.get("byteStride", 12)
        pts = read_accessor_vec(gltf, blob, pos_acc_idx, 3)
        mins = [1e9, 1e9, 1e9]
        maxs = [-1e9, -1e9, -1e9]
        for k, (x, y, z) in enumerate(pts):
            # Narrow shoulders/chest slightly (y in 1.25..1.52), taper waist (y~1.08), widen hips slightly (y~0.92), soften hair volume (prim 2)
            nx, ny, nz = x, y, z
            if 1.28 <= y <= 1.54 and p_idx in (0, 4):
                nx *= 0.87
                if z > 0.02 and 1.24 <= y <= 1.38:
                    nz *= 1.12
            elif 1.00 <= y <= 1.18 and p_idx in (3, 4):
                nx *= 0.84
                nz *= 0.90
            elif 0.82 <= y <= 1.00 and p_idx == 3:
                nx *= 1.07
                nz *= 1.06
            elif p_idx == 2:
                # Slightly fuller rounded hair crown for female variants
                nx *= 1.04
                ny = 1.60 + (y - 1.60) * 1.12
                nz *= 1.04
            struct.pack_into("<fff", new_blob, off + k * stride, nx, ny, nz)
            mins[0] = min(mins[0], nx); mins[1] = min(mins[1], ny); mins[2] = min(mins[2], nz)
            maxs[0] = max(maxs[0], nx); maxs[1] = max(maxs[1], ny); maxs[2] = max(maxs[2], nz)
        acc["min"] = mins
        acc["max"] = maxs
    return bytes(new_blob)


def build_character_glb(
    out_name,
    face_prefix,
    skin_prefix,
    shirt_tex_name,
    shirt_factor,
    pants_tex_name,
    pants_factor,
    sneaker_factor,
    female_shape=False,
    full_hero_anims=False,
):
    gltf, blob = read_glb(SRC_MAN)
    if female_shape:
        blob = reshape_female_silhouette(gltf, blob, None)
    bb = BinBuilder(blob)
    add_skin3_uvs(gltf, blob, bb)

    # Clear legacy small images & textures cleanly (note: keeps bufferViews in binary chunk intact without breaking offsets)
    gltf["images"] = []
    gltf["textures"] = []
    gltf["samplers"] = [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}]

    face_col = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{face_prefix}_albedo.jpg"), "face_col")
    face_norm = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{face_prefix}_normal.jpg"), "face_norm")
    face_rough = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{face_prefix}_rough.jpg"), "face_rough")

    skin_col = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{skin_prefix}_albedo.jpg"), "skin_col")
    skin_norm = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{skin_prefix}_normal.jpg"), "skin_norm")
    skin_rough = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, f"{skin_prefix}_rough.jpg"), "skin_rough")

    cloth_col = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, shirt_tex_name), "shirt_col")
    cloth_norm = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, "cloth_weave_normal.jpg"), "shirt_norm")

    denim_col = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, pants_tex_name), "pants_col")
    denim_norm = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, "denim_twill_normal.jpg"), "pants_norm")

    sneaker_col = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, "sneaker_mesh_albedo.jpg"), "sneaker_col")
    sneaker_norm = add_texture_from_file(gltf, bb, os.path.join(TEX_DIR, "sneaker_mesh_normal.jpg"), "sneaker_norm")

    mats = gltf["materials"]
    # 0: Skin_3
    mats[0] = {
        "name": "Skin_3",
        "pbrMetallicRoughness": {
            "baseColorFactor": [1.0, 1.0, 1.0, 1.0],
            "baseColorTexture": {"index": skin_col},
            "metallicFactor": 0.0,
            "roughnessFactor": 0.62,
            "metallicRoughnessTexture": {"index": skin_rough},
        },
        "normalTexture": {"index": skin_norm, "scale": 0.75},
    }
    # 1: Face_Casual_Man
    mats[1] = {
        "name": "Face_Casual_Man",
        "pbrMetallicRoughness": {
            "baseColorFactor": [1.0, 1.0, 1.0, 1.0],
            "baseColorTexture": {"index": face_col},
            "metallicFactor": 0.0,
            "roughnessFactor": 0.62,
            "metallicRoughnessTexture": {"index": face_rough},
        },
        "normalTexture": {"index": face_norm, "scale": 0.85},
    }
    # 2: Hair_Black
    mats[2] = {
        "name": "Hair_Black",
        "pbrMetallicRoughness": {
            "baseColorFactor": [0.032, 0.028, 0.026, 1.0],
            "metallicFactor": 0.0,
            "roughnessFactor": 0.78,
        },
    }
    # 3: Denim / Pants
    mats[3] = {
        "name": "Denim",
        "pbrMetallicRoughness": {
            "baseColorFactor": list(pants_factor) + [1.0],
            "baseColorTexture": {"index": denim_col},
            "metallicFactor": 0.0,
            "roughnessFactor": 0.86,
        },
        "normalTexture": {"index": denim_norm, "scale": 0.70},
    }
    # 4: Tee_Navy / Shirt
    mats[4] = {
        "name": "Tee_Navy",
        "pbrMetallicRoughness": {
            "baseColorFactor": list(shirt_factor) + [1.0],
            "baseColorTexture": {"index": cloth_col},
            "metallicFactor": 0.0,
            "roughnessFactor": 0.78,
        },
        "normalTexture": {"index": cloth_norm, "scale": 0.75},
    }
    # 5: Sneaker_White
    mats[5] = {
        "name": "Sneaker_White",
        "pbrMetallicRoughness": {
            "baseColorFactor": list(sneaker_factor) + [1.0],
            "baseColorTexture": {"index": sneaker_col},
            "metallicFactor": 0.04,
            "roughnessFactor": 0.46,
        },
        "normalTexture": {"index": sneaker_norm, "scale": 0.65},
    }

    node_map = {n.get("name", f"n{i}"): i for i, n in enumerate(gltf["nodes"])}
    build_phase2_animations(gltf, bb, node_map)
    if not full_hero_anims:
        # Keep lean pedestrian animation set: Idle, Walk, Run, Interact (Wave/Talk)
        keep_names = {"Idle", "Walk", "Run", "Interact"}
        gltf["animations"] = [a for a in gltf["animations"] if a["name"] in keep_names]

    out_path = os.path.join(MOD_DIR, out_name)
    write_glb(out_path, gltf, bytes(bb.buf))
    print(f"Built {out_path} ({os.path.getsize(out_path):,} bytes, anims={[a['name'] for a in gltf['animations']]})")


def convert_c2_prop_to_glb(zip_gltf_name, zip_bin_name, out_glb_name, scale_factor=1.0):
    with zipfile.ZipFile(PACK_C2) as z:
        gltf = json.loads(z.read(zip_gltf_name))
        raw_bin = z.read(zip_bin_name)

    bb = BinBuilder(raw_bin)
    # Fix node/mesh external image URIs -> embedded compressed 512px JPEGs from /tmp/c2_tex
    new_images = []
    for img in gltf.get("images", []):
        uri = img["uri"]
        jpg_name = uri.replace(".png", ".jpg")
        jpg_path = os.path.join("/tmp/c2_tex", jpg_name)
        with open(jpg_path, "rb") as f:
            jbytes = f.read()
        bv_idx = bb.add_bytes(gltf, jbytes)
        new_images.append({"name": img.get("name", jpg_name), "mimeType": "image/jpeg", "bufferView": bv_idx})
    gltf["images"] = new_images
    if "samplers" not in gltf:
        gltf["samplers"] = [{"magFilter": 9729, "minFilter": 9987, "wrapS": 10497, "wrapT": 10497}]
    for tex in gltf.get("textures", []):
        tex["sampler"] = 0
    if scale_factor != 1.0 and gltf.get("nodes"):
        for root_idx in gltf["scenes"][gltf.get("scene", 0)]["nodes"]:
            gltf["nodes"][root_idx]["scale"] = [scale_factor, scale_factor, scale_factor]

    out_path = os.path.join(MOD_DIR, out_glb_name)
    write_glb(out_path, gltf, bytes(bb.buf))
    print(f"Converted C2 prop -> {out_path} ({os.path.getsize(out_path):,} bytes)")


def main():
    os.makedirs(TEX_DIR, exist_ok=True)
    os.makedirs(MOD_DIR, exist_ok=True)
    c2_tmp = "/tmp/c2_tex"
    os.makedirs(c2_tmp, exist_ok=True)

    # Extract only needed C2 PNG textures for Prop_ACUnit and Prop_Bollard
    with zipfile.ZipFile(PACK_C2) as z:
        for fn in [
            "T_Ornaments_BaseColor.png", "T_Ornaments_Normal.png", "T_Ornaments_ORM.png",
            "T_MetalConcrete_BaseColor.png", "T_MetalConcrete_Normal.png", "T_MetalConcrete_ORM.png",
        ]:
            with open(os.path.join(c2_tmp, fn), "wb") as out:
                out.write(z.read(f"Exports/glTF (Godot)/{fn}"))

    # Run Java2D PBR texture generator
    subprocess.check_call(["java", os.path.join(ROOT, "tools/TexGen.java"), TEX_DIR])

    # Hero Protagonist (10 skeletal animations + realistic East African face & skin PBR + weave cloth)
    build_character_glb(
        out_name="player_protagonist.glb",
        face_prefix="player_face",
        skin_prefix="player_skin",
        shirt_tex_name="cloth_weave_albedo.jpg",
        shirt_factor=(0.28, 0.30, 0.35),
        pants_tex_name="denim_twill_albedo.jpg",
        pants_factor=(0.24, 0.32, 0.46),
        sneaker_factor=(0.94, 0.95, 0.96),
        female_shape=False,
        full_hero_anims=True,
    )

    # Diverse Dar es Salaam Pedestrians (men & women, varied skin tones & colorful local clothing)
    build_character_glb(
        out_name="ped_male_urban.glb",
        face_prefix="ped_face_male_deep",
        skin_prefix="ped_skin_male_deep",
        shirt_tex_name="cloth_weave_albedo.jpg",
        shirt_factor=(0.86, 0.62, 0.14),
        pants_tex_name="denim_twill_albedo.jpg",
        pants_factor=(0.18, 0.22, 0.28),
        sneaker_factor=(0.88, 0.88, 0.90),
    )
    build_character_glb(
        out_name="ped_male_coastal.glb",
        face_prefix="player_face",
        skin_prefix="player_skin",
        shirt_tex_name="cloth_weave_albedo.jpg",
        shirt_factor=(0.12, 0.56, 0.72),
        pants_tex_name="denim_twill_albedo.jpg",
        pants_factor=(0.74, 0.66, 0.52),
        sneaker_factor=(0.45, 0.32, 0.22),
    )
    build_character_glb(
        out_name="ped_female_kitenge.glb",
        face_prefix="ped_face_female_warm",
        skin_prefix="ped_skin_female_warm",
        shirt_tex_name="ped_kitenge_a.jpg",
        shirt_factor=(1.0, 1.0, 1.0),
        pants_tex_name="ped_kitenge_a.jpg",
        pants_factor=(0.95, 0.92, 0.90),
        sneaker_factor=(0.92, 0.84, 0.72),
        female_shape=True,
    )
    build_character_glb(
        out_name="ped_female_office.glb",
        face_prefix="ped_face_bronze",
        skin_prefix="ped_skin_bronze",
        shirt_tex_name="ped_kitenge_b.jpg",
        shirt_factor=(0.98, 0.98, 0.98),
        pants_tex_name="cloth_weave_albedo.jpg",
        pants_factor=(0.16, 0.18, 0.24),
        sneaker_factor=(0.24, 0.20, 0.22),
        female_shape=True,
    )

    # Convert Quaternius CC0 C2 props into compact self-contained GLBs
    convert_c2_prop_to_glb(
        "Exports/glTF (Godot)/Prop_ACUnit.gltf",
        "Exports/glTF (Godot)/Prop_ACUnit.bin",
        "prop_ac_unit.glb",
        scale_factor=1.35,
    )
    convert_c2_prop_to_glb(
        "Exports/glTF (Godot)/Prop_Bollard.gltf",
        "Exports/glTF (Godot)/Prop_Bollard.bin",
        "prop_bollard.glb",
        scale_factor=1.1,
    )


if __name__ == "__main__":
    main()
