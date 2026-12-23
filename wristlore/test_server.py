import base64
import io
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch

from PIL import Image
from cmfwatch import watchface
from tools import sun_template
import server


class AgentTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.folder = Path(tmp.name)
        self.enterContext(patch.object(server, "ROOT", self.folder))
        self.adb = self.enterContext(patch.object(server, "adb"))
        self.args = {"filename": "test.png"}
        image = Image.new("RGB", (100, 50), "red")
        image.paste("blue", (50, 0, 100, 50))
        image.save(self.folder / "test.png")

    def test_stdio_discovery(self):
        messages = [{"jsonrpc": "2.0", "method": method, "id": n, "params": params}
                    for n, (method, params) in enumerate([
                        ("initialize", {}), ("tools/list", {}), ("tools/call", {"name": "pairing_guide"})])]
        proc = subprocess.run([sys.executable, server.__file__], check=True, capture_output=True,
                              text=True, input="".join(json.dumps(m)+"\n" for m in messages))
        init, tools, guide = map(json.loads, proc.stdout.splitlines())
        self.assertIn("tools", init["result"]["capabilities"])
        self.assertEqual({t["name"] for t in tools["result"]["tools"]}, set(server.TOOLS))
        self.assertIn("adb pair", guide["result"]["content"][0]["text"])
        self.assertEqual(proc.stderr, "")

    def test_invalid_requests(self):
        for name, args in [
            ("shell", {}), ("phone_status", {"serial": "abc; reboot"}),
            ("connect_phone", {"endpoint": "8.8.8.8:5555"}),
            ("connect_phone", {"endpoint": "192.168.1.1:65536"}),
            ("pairing_guide", {"code": "123456"}),
            ("wallpaper_result", {"serial": "ok", "request": "../x"}),
            ("send_wallpaper", {**self.args, "serial": "ok", "confirm": True}),
            ("preview_wallpaper", {**self.args, "x": -1}),
            ("preview_wallpaper", {**self.args, "zoom": True}),
        ]:
            msg = {"jsonrpc":"2.0","id":1,"method":"tools/call","params":{"name":name,"arguments":args}}
            reply = server.respond(msg)
            self.assertTrue(reply["result"]["isError"])
            self.assertNotIn("123456", str(reply))
        self.adb.assert_not_called()

    def test_files(self):
        (self.folder / "link.png").symlink_to(self.folder / "test.png")
        (self.folder / "bad.png").write_bytes(b"invalid")
        with (self.folder / "large.jpg").open("wb") as stream:
            stream.truncate(server.LIMIT+1)
        Image.new("RGB",(4,4)).save(self.folder / "anim.png", save_all=True,
                                    append_images=[Image.new("RGB",(4,4),"red")])
        for name in ("../test.png","link.png","bad.png","large.jpg","anim.png","face.bin"):
            with self.assertRaises((ValueError,OSError)):
                server.photo(name)
        self.assertEqual(server.call("validate_image",self.args), {"width":100,"height":50})
        self.adb.assert_not_called()

    def test_preview(self):
        value = server.call("preview_wallpaper", {**self.args, "x":1})
        image = Image.open(io.BytesIO(base64.b64decode(value["data"])))
        self.assertEqual(image.size, (466,466))
        self.assertEqual(image.getpixel((0,0))[3], 0)
        self.assertEqual(image.getpixel((233,100)), (0,0,255,255))
        self.adb.assert_not_called()

    def test_fixed_commands(self):
        self.adb.side_effect = ["List of devices attached\nphone\tdevice\n", "connected to phone",
                                "Bundle[{wristlore=connected}]", "", "Bundle[{wristlore=pending}]",
                                "Bundle[{wristlore=installed}]"]
        self.assertEqual(server.call("list_phones", {}), [("phone","device")])
        server.call("connect_phone", {"endpoint":"192.168.1.2:34567"})
        value = server.call("send_wallpaper", {**self.args,"serial":"phone","x":0})
        self.assertEqual(value["state"], "pending")
        write = self.adb.call_args_list[3]
        self.assertEqual(write.args, ("-s","phone","shell","-T","content","write","--uri",
                                      server.URI+"/"+value["request"]))
        self.assertEqual(write.kwargs["data"], bytes([255,0,0])*466*466)
        self.assertEqual(server.call("wallpaper_result", {"serial":"phone","request":value["request"]}),
                         "installed")

    def test_variant(self):
        orig = sun_template.original()
        self.assertEqual(orig.name, "Claude Sun 6")
        (self.folder / "test.png").unlink()
        key = "day-character-00.png"
        i = sun_template.SLOTS[key]
        image = orig.resources[i].image()
        image.save(self.folder/key)
        with self.assertRaisesRegex(ValueError, "No changed pixels"):
            sun_template.build(self.folder)
        image.putpixel((0,0),(255,0,0,255))
        image.save(self.folder/key)
        new = watchface.parse(sun_template.build(self.folder))
        self.assertNotEqual(watchface.dial_id(orig.name),watchface.dial_id(new.name))
        self.assertEqual(new.tree[0].children[0].value.rstrip(b"\0").decode(),new.name)
        self.assertEqual(new.resources[i].image().getpixel((0,0)),(255,0,0,255))
        self.assertTrue(all(a.data == b.data for j,(a,b) in enumerate(zip(orig.resources,new.resources)) if j != i))

    @unittest.skipUnless(os.getenv("WALLPAPER_FIXTURE"), "Supply Kotlin red test fixture")
    def test_android_package(self):
        face = watchface.parse(Path(os.environ["WALLPAPER_FIXTURE"]).read_bytes())
        self.assertEqual(len(face.tree),1)
        self.assertEqual([n.tag for n in face.tree[0].children],[0x86,0x28,0x30,0x68])
        self.assertEqual([n.ref[2] for n in face.tree[0].walk() if n.ref],
                         [[0],[1],list(range(2,12)),[12],list(range(2,12))])
        self.assertEqual(face.resources[1].image().getpixel((0,0)), (255,0,0,255))
        for r in face.resources:
            r.image()
        self.assertEqual(face.build(),Path(os.environ["WALLPAPER_FIXTURE"]).read_bytes())
