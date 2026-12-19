#!/usr/bin/env python3
"""Live disposable-maid regression for the soul ledger via TermBridge Agent API.

Runs against an already loaded singleplayer world. It creates a temporary sky
arena + a tamed, unnamed default-model disposable maid, exercises REAL server
user entry points (use_item/use_block through AgentBridge), asserts archive and
runtime outcomes, and removes runtime test artifacts in finally.

It cannot safely stop the game: after the run, stop normally and prune the
disposable maid's TLM automatic backup directory/index entry before deleting
the polluted maidata archive for a final clean launch. Those offline steps are
intentionally separate so this script never mass-deletes backups.

Requires only Python stdlib + tools/agent_client.py from TermBridge.
"""
from __future__ import annotations
import argparse
import gzip
import json
import re
from pathlib import Path
import struct
import sys
import time
import uuid

sys.path.insert(0, str(Path(__file__).resolve().parent))
from agent_client import request  # noqa: E402


def read_nbt(path: Path):
    b = gzip.open(path, "rb").read()
    pos = 0

    def rd(fmt):
        nonlocal pos
        v = struct.unpack_from(fmt, b, pos)
        pos += struct.calcsize(fmt)
        return v[0] if len(v) == 1 else v

    def s():
        nonlocal pos
        n = rd(">H")
        v = b[pos:pos + n].decode("utf8")
        pos += n
        return v

    def payload(t):
        nonlocal pos
        if t == 1: return rd(">b")
        if t == 2: return rd(">h")
        if t == 3: return rd(">i")
        if t == 4: return rd(">q")
        if t == 5: return rd(">f")
        if t == 6: return rd(">d")
        if t == 7:
            n = rd(">i"); v = b[pos:pos + n]; pos += n; return list(v)
        if t == 8: return s()
        if t == 9:
            et = rd(">b"); n = rd(">i"); return [payload(et) for _ in range(n)]
        if t == 10:
            d = {}
            while True:
                tt = rd(">b")
                if tt == 0: return d
                k = s(); d[k] = payload(tt)
        if t == 11:
            n = rd(">i"); v = struct.unpack_from(f">{n}i", b, pos); pos += 4 * n; return list(v)
        if t == 12:
            n = rd(">i"); v = struct.unpack_from(f">{n}q", b, pos); pos += 8 * n; return list(v)
        raise ValueError(t)

    t = rd(">b"); s(); wrapper = payload(t)
    return wrapper["data"]


def ustr(a):
    if not a: return None
    return str(uuid.UUID(bytes=b"".join(struct.pack(">i", x) for x in a)))


def int_array(text: str) -> str:
    u = uuid.UUID(text)
    return "[I;" + ",".join(str(x) for x in struct.unpack(">4i", u.bytes)) + "]"


class Regression:
    def __init__(self, args):
        self.tb = Path(args.termbridge_dir)
        self.archive = Path(args.archive)
        self.log = Path(args.log)
        self.agent = lambda p: request(p, str(self.tb), timeout=15.0)
        self.tag = "mt_agent_reg"
        self.x, self.y, self.z = 248, 121, 305  # bed foot

    def cmd(self, command: str, wait: float = 2.0, timeout: float = 15.0):
        status = self.tb / "status.log"
        before = len(status.read_text(encoding="utf-8", errors="replace").splitlines()) if status.exists() else 0
        tmp = self.tb / "command.txt.tmp"
        tmp.write_text("cmd " + command, encoding="ascii")
        tmp.replace(self.tb / "command.txt")
        deadline = time.monotonic() + timeout
        while time.monotonic() < deadline:
            time.sleep(0.15)
            lines = status.read_text(encoding="utf-8", errors="replace").splitlines()
            for line in lines[before:]:
                if "cmd result" in line or "cmd error" in line:
                    time.sleep(wait)
                    return line
        raise TimeoutError("no termbridge cmd result for " + command)

    def vanilla_tag_count(self):
        """Authoritative server selector count; Agent list is not the oracle."""
        r = self.cmd(f'execute if entity @e[type=touhou_little_maid:maid,tag={self.tag}]')
        if "ok=false result=0" in r:
            return 0
        m = re.search(r"result=(\d+)", r)
        if not m:
            raise AssertionError("cannot parse vanilla selector count: " + r)
        return int(m.group(1))

    def save(self):
        r = self.agent({"action": "save"})
        assert r["ok"] and r["data"]["saved"], r
        time.sleep(0.4)

    def rec(self, maid_id):
        return read_nbt(self.archive)["Maids"]
    
    def archive_records(self):
        data = read_nbt(self.archive)
        return {ustr(r["Maid"]): r for r in data.get("Maids", [])}

    def state(self, **kw):
        r = self.agent({"action": "state", **kw})
        assert r["ok"], r
        return r["data"]

    def log_has(self, needle):
        return needle in self.log.read_text(encoding="utf-8", errors="replace")

    def check(self, cond, message, report):
        report.append((bool(cond), message))
        print(("PASS " if cond else "FAIL ") + message)
        if not cond:
            raise AssertionError(message)

    def extract_film_to_slot(self, x, y, z, radius, slot):
        self.cmd(f'summon minecraft:item {x} {y + 1} {z} {{Item:{{id:"minecraft:stone",count:1}},PickupDelay:32767,Ages:-32768,Invulnerable:1b,Tags:["mt_capsule"]}}')
        r = self.cmd(f'data modify entity @e[type=minecraft:item,tag=mt_capsule,limit=1] Item set from entity @e[type=touhou_little_maid:tombstone,x={x},y={y},z={z},distance=..{radius},limit=1] TombstoneItems.Items[0]')
        assert "ok=true" in r, r
        r = self.cmd(f'item replace entity @a hotbar.{slot} from entity @e[type=minecraft:item,tag=mt_capsule,limit=1] contents')
        assert "ok=true" in r, r
        self.cmd('kill @e[type=minecraft:item,tag=mt_capsule]')

    def run(self, report):
        before = self.state(radius=4)
        original = (before["x"], before["y"], before["z"], before["yaw"], before["pitch"])
        assert before["hotbar"][7]["empty"] and before["hotbar"][8]["empty"], "test requires empty hotbar slots 8 and 9"
        owner = before["uuid"]
        owner_arr = int_array(owner)
        self.cmd('fill 244 121 303 252 124 312 minecraft:air replace')
        self.cmd('fill 244 120 303 252 120 312 minecraft:stone replace')
        self.cmd('setblock 248 121 305 minecraft:red_bed[part=foot,facing=south]')
        self.cmd('setblock 248 121 306 minecraft:red_bed[part=head,facing=south]')
        self.cmd('tp @a[limit=1] 248.5 121 308.5 180 24')
        r = self.cmd(f'summon touhou_little_maid:maid 251.0 121.0 308.0 {{Owner:{owner_arr},NoAI:1b,Silent:1b,PersistenceRequired:1b,Tags:["{self.tag}"],Health:20.0f}}')
        assert "ok=true" in r, r
        for slot, item in [("weapon.mainhand", "minecraft:diamond_sword"), ("armor.head", "minecraft:diamond_helmet"), ("armor.chest", "minecraft:iron_chestplate")]:
            self.cmd(f'item replace entity @e[type=touhou_little_maid:maid,tag={self.tag},limit=1] {slot} with {item} 1')
        time.sleep(1.5)
        found = self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]
        self.check(len(found) == 1, "generated exactly one tagged disposable maid", report)
        self.check(self.vanilla_tag_count() == 1, "vanilla selector confirms exactly one disposable before recall", report)
        ent = found[0]
        mid = ent["uuid"]
        self.check(ent.get("owner") == owner and ent["mainHand"].get("item") == "minecraft:diamond_sword" and ent["health"] == 20.0, "tamed owned default maid with marker gear", report)
        self.save()
        rec = self.archive_records().get(mid)
        self.check(rec and rec["State"] == 0 and rec["Gen"] == 1, "archive auto-enrolled ACTIVE Gen1 with hidden account", report)
        self.check(ustr(rec["Snapshot"].get("UUID")) == mid, "archive snapshot UUID matches entity", report)
        # Put a temporarily bound bell in empty hotbar slot 8 (index 7).
        bell_item = f'touhou_little_maid:servant_bell[touhou_little_maid:sakuya_bell_uuid={int_array(mid)}]'
        r = self.cmd(f'item replace entity @a hotbar.7 with {bell_item} 1')
        self.check("ok=true" in r, "gave test-bound bell to empty slot 8", report)
        sel = self.agent({"action": "select_slot", "slot": 7})
        self.check(sel["ok"] and sel["data"]["mainHand"].get("item") == "touhou_little_maid:servant_bell", "Agent select_slot selects bound bell", report)
        # Loaded recall.
        u = self.agent({"action": "use_item", "hand": "main"})
        self.check(u["ok"] and u["data"]["consumesAction"] and u["data"]["result"] == "SUCCESS", "Agent use_item bell loaded recall returned SUCCESS", report)
        time.sleep(0.8)
        found = self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]
        self.check(len(found) == 1 and found[0]["uuid"] == mid and abs(found[0]["x"] - 248.5) < 4 and found[0]["health"] == 20.0, "loaded recall kept same UUID, health and came near owner", report)
        self.check(self.vanilla_tag_count() == 1, "loaded recall vanilla count stays one (no extra stored copy)", report)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["State"] == 0 and rec["Gen"] == 2, "loaded recall advanced Gen1→2", report)
        # Unloaded recall.
        self.cmd(f'tp @e[type=touhou_little_maid:maid,tag={self.tag},limit=1] 4200 121 4200')
        time.sleep(31)
        self.check(len(self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]) == 0, "remote maid is out of loaded player radius", report)
        self.save()
        u = self.agent({"action": "use_item", "hand": "main"})
        self.check(u["ok"] and u["data"]["consumesAction"], "Agent use_item bell unloaded recall handled", report)
        time.sleep(0.8)
        found = self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]
        self.check(len(found) == 1 and found[0]["uuid"] == mid, "unloaded recall recreated same UUID near owner", report)
        self.check(self.vanilla_tag_count() == 1, "unloaded recall vanilla count stays one (no extra stored copy)", report)
        # Force a fresh server-side load of the old remote chunk while still
        # alive. A copy left in that saved chunk would reuse the same tag.
        self.cmd('forceload add 4200 4200')
        time.sleep(3)
        self.check(self.vanilla_tag_count() == 1, "reloading old remote chunk does not resurrect a duplicate tagged maid", report)
        self.cmd('forceload remove 4200 4200')
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["Gen"] == 3 and ustr(rec["Snapshot"].get("UUID")) == mid, "unloaded recall advanced to Gen3 with same identity", report)
        # Cross-dimension recall.
        self.cmd(f'execute as @e[type=touhou_little_maid:maid,tag={self.tag},limit=1] in minecraft:the_nether run tp @s 100 120 100')
        time.sleep(2)
        u = self.agent({"action": "use_item", "hand": "main"})
        self.check(u["ok"] and u["data"]["consumesAction"], "Agent use_item bell cross-dim recall handled", report)
        time.sleep(0.8)
        found = self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]
        self.check(len(found) == 1 and found[0]["uuid"] == mid, "cross-dim recall returned same UUID to overworld owner", report)
        self.check(self.vanilla_tag_count() == 1, "cross-dim recall vanilla count stays one", report)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["Gen"] == 4, "cross-dim recall advanced to Gen4", report)
        # Death snapshot.
        self.cmd(f'damage @e[type=touhou_little_maid:maid,tag={self.tag},limit=1] 1000 minecraft:generic', wait=3)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["State"] == 1 and rec["Gen"] == 4 and len(rec.get("Periodic", [])) >= 1, "death wrote DEAD Gen4 and retained periodic history", report)
        self.check([x.get("id") for x in rec["Snapshot"].get("HandItems", [])][:1] == ["minecraft:diamond_sword"], "DEAD snapshot carries marker sword", report)
        self.check(self.log_has(f"soul archive stored death rollback snapshot for {mid}"), "server log recorded death snapshot", report)
        self.check(self.log_has("keepInventory embedded 9 owned data group(s) into film"), "film embedding used archive data", report)
        # Dead bell refusal.
        ring_dead = self.agent({"action": "use_item", "hand": "main"})
        self.check(ring_dead["ok"] and ring_dead["data"]["consumesAction"], "dead bell use is handled by mod without falling back", report)
        time.sleep(0.6)
        self.check(len(self.state(radius=8, type="touhou_little_maid:maid", tag=self.tag)["entities"]) == 0, "dead bell did not spawn an entity", report)
        self.check(self.log_has(f"bell refused: maid {mid} is DEAD"), "dead bell logged refusal/hint path", report)
        self.save(); self.check(self.archive_records()[mid]["State"] == 1, "archive remains DEAD after ringing bell", report)
        # Extract film to empty hotbar slot 9 (index 8) and revive at bed via real Agent use_block.
        self.extract_film_to_slot(248, 121, 310, 8, 8)
        sel = self.agent({"action": "select_slot", "slot": 8})
        self.check(sel["ok"] and sel["data"]["mainHand"].get("item") == "touhou_little_maid:film" and sel["data"]["mainHand"].get("count") == 1, "test film count1 held in hotbar 9", report)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["State"] == 1, "preflight before use sees DEAD Gen4", report)
        ub = self.agent({"action": "use_block", "x": self.x, "y": self.y, "z": self.z, "hand": "main", "face": "up"})
        self.check(ub["ok"] and ub["data"]["consumesAction"] and ub["data"]["result"] == "SUCCESS", "Agent use_block bed with film returned SUCCESS", report)
        time.sleep(1.0)
        st = self.state(radius=8, type="touhou_little_maid:maid")
        mine = [e for e in st["entities"] if e["uuid"] == mid]
        self.check(len(mine) == 1 and mine[0]["health"] == 20.0, "film bed revival restored same UUID/health", report)
        self.check(mine[0]["mainHand"].get("item") == "minecraft:diamond_sword" and [a.get("item") for a in mine[0]["armor"]][-2:] == ["minecraft:iron_chestplate", "minecraft:diamond_helmet"], "revived maid has sword/chestplate/helmet restored", report)
        self.check(st["mainHand"]["empty"], "film consumed to empty hand", report)
        self.check(self.log_has(f"bed revive player={owner} maid={mid}"), "bed revive log shows same player/UUID", report)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["State"] == 0 and rec["Gen"] == 5 and len(rec.get("Periodic", [])) >= 1, "archive DEAD Gen4→ACTIVE Gen5 with periodic kept", report)
        self.check([x.get("id") for x in rec["Snapshot"].get("ArmorItems", [])][-2:] == ["minecraft:iron_chestplate", "minecraft:diamond_helmet"], "post-revive archive snapshot carries restored armor", report)
        # Bell responds again after revival (slot7 still has bound bell).
        sel = self.agent({"action": "select_slot", "slot": 7})
        self.check(sel["ok"] and sel["data"]["mainHand"].get("item") == "touhou_little_maid:servant_bell", "bound bell still in slot8 after revival", report)
        self.agent({"action": "use_item", "hand": "main"})
        time.sleep(0.8)
        st = self.state(radius=8, type="touhou_little_maid:maid")
        mine = [e for e in st["entities"] if e["uuid"] == mid]
        self.check(len(mine) == 1 and abs(mine[0]["x"] - st["x"]) < 4 and abs(mine[0]["z"] - st["z"]) < 4, "bell works again after resurrection", report)
        self.save(); rec = self.archive_records()[mid]
        self.check(rec["State"] == 0 and rec["Gen"] == 6, "post-revive ring advanced Gen5→6", report)
        # Duplicate/active-film guard: original tombstone remains with a film. Extract another copy and try bed while ACTIVE; guard must refuse and NOT consume it.
        if len(self.state(radius=8, type="touhou_little_maid:tombstone")["entities"]) >= 1:
            self.extract_film_to_slot(248, 121, 310, 10, 8)
            self.agent({"action": "select_slot", "slot": 8})
            before_ring = self.state(radius=2)["mainHand"]
            self.check(before_ring.get("item") == "touhou_little_maid:film", "second film held for duplicate guard test", report)
            ub2 = self.agent({"action": "use_block", "x": self.x, "y": self.y, "z": self.z, "hand": "main", "face": "up"})
            time.sleep(0.6)
            after_ring = self.state(radius=2)["mainHand"]
            self.check(after_ring.get("item") == "touhou_little_maid:film" and after_ring.get("count") == 1, "duplicate film is NOT consumed while maid authoritative ACTIVE", report)
            self.check(self.log_has(f"film revival refused: maid={mid} reason=already_alive"), "preflight guard logged already_alive refusal", report)
            self.save(); self.check(self.archive_records()[mid]["Gen"] == 6, "refused duplicate film leaves archive generation unchanged", report)
            # Stale-generation guard: kill the revived Gen6 incarnation again so
            # archive is DEAD Gen6, while the still-held film came from the older
            # Gen4 death tombstone. It must be refused as stale and not consumed.
            self.cmd('damage @e[type=touhou_little_maid:maid,x=240,y=120,z=300,distance=..20,tag=!hina,limit=1] 1000 minecraft:generic', wait=3)
            self.save(); rec = self.archive_records()[mid]
            self.check(rec["State"] == 1 and rec["Gen"] == 6, "second death records DEAD Gen6 while old Gen4 film remains", report)
            held = self.state(radius=2)["mainHand"]
            self.check(held.get("item") == "touhou_little_maid:film" and held.get("count") == 1, "old-generation film still held after second death", report)
            ub3 = self.agent({"action": "use_block", "x": self.x, "y": self.y, "z": self.z, "hand": "main", "face": "up"})
            time.sleep(0.8)
            self.check(ub3["ok"], "stale film bed interaction handled without crash", report)
            after_stale = self.state(radius=2)["mainHand"]
            self.check(after_stale.get("item") == "touhou_little_maid:film" and after_stale.get("count") == 1, "stale Gen4 film is NOT consumed when archive DEAD Gen6", report)
            self.check(self.log_has(f"film revival refused: maid={mid} reason=stale_film_gen=4 authority=6"), "preflight guard logged stale generation refusal", report)
            st_after = self.state(radius=8, type="touhou_little_maid:maid")
            self.check(len([e for e in st_after["entities"] if e["uuid"] == mid]) == 0, "stale film did not resurrect old-generation body", report)
            self.save(); rec = self.archive_records()[mid]
            self.check(rec["State"] == 1 and rec["Gen"] == 6, "archive stays DEAD Gen6 after stale film refused", report)
        else:
            report.append((False, "duplicate film guard test skipped: source tombstone not found"))
            print("SKIP duplicate film guard: no tombstone")
        return original, mid

    def cleanup(self, original, mid, report):
        print("CLEANUP runtime artifacts")
        # Remove only disposable test objects around arena; never touch real hina maids.
        self.cmd('kill @e[type=touhou_little_maid:maid,x=240,y=120,z=300,distance=..20,tag=!hina]', wait=2)
        self.cmd(f'kill @e[type=touhou_little_maid:tombstone,x=240,y=100,z=300,distance=..40]', wait=2)
        self.cmd('kill @e[type=minecraft:item,tag=mt_capsule]', wait=1)
        self.cmd('item replace entity @a hotbar.7 with minecraft:air', wait=1)
        self.cmd('item replace entity @a hotbar.8 with minecraft:air', wait=1)
        ox, oy, oz, oyaw, opitch = original
        self.cmd(f'tp @a[limit=1] {ox} {oy} {oz} {oyaw} {opitch}', wait=2)
        # Return any real follower that followed us to the sky arena; wait before deleting floor.
        time.sleep(1)
        self.cmd(f'tp @e[type=touhou_little_maid:maid,tag=hina,x=240,y=120,z=300,distance=..20,limit=1] @a[limit=1]', wait=2)
        time.sleep(4)
        self.cmd('fill 244 120 303 252 124 312 minecraft:air replace', wait=2)
        self.cmd(f'tp @a[limit=1] {ox} {oy} {oz} {oyaw} {opitch}', wait=2)
        try:
            self.save()
        except Exception as e:
            print("final save warning", e)
        st = self.state(radius=80)
        left = [e for e in st["entities"] if e["type"] in ("touhou_little_maid:maid", "touhou_little_maid:tombstone") and e["uuid"] == mid]
        report.append((len(left) == 0, "runtime cleanup removed disposable test maid/tombstone"))
        print(("PASS " if not left else "WARN ") + "runtime cleanup test maid remnants=" + str(len(left)))
        print("RUNTIME CLEAN. Offline follow-up: stop game normally, move this test maid's TLM backup dir to artifacts/remove index entry, delete polluted archive for clean re-enrollment.")


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--termbridge-dir", default=str(Path.home() / "AppData/Roaming/.minecraft/config/termbridge"))
    ap.add_argument("--archive", required=True)
    ap.add_argument("--log", required=True)
    ns = ap.parse_args()
    t = Regression(ns)
    report = []
    original = None
    mid = None
    ok = False
    try:
        original, mid = t.run(report)
        ok = all(x[0] for x in report)
    finally:
        try:
            if original is not None:
                t.cleanup(original, mid, report)
            else:
                # spawned may have failed before original set; still restore hotbar
                pass
        except Exception as e:
            print("CLEANUP ERROR", repr(e))
    print(f"RESULT {sum(1 for ok,_ in report if ok)}/{len(report)} checks passed; maid={mid}; runtime cleanup executed")
    return 0 if ok and mid else 1


if __name__ == "__main__":
    raise SystemExit(main())
