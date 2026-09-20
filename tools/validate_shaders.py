"""Compile/link pack GLSL with vanilla includes; requires glslang and the matching official client JAR.

Usage: py -3 tools/validate_shaders.py PACK.zip CLIENT.jar GLSLANG.exe
This checks syntax and stage interfaces, not GPU rendering in Minecraft.
"""
import pathlib
import re
import subprocess
import sys
import tempfile
import zipfile


def validate(pack_path, client_path, compiler):
    with zipfile.ZipFile(pack_path) as pack, zipfile.ZipFile(client_path) as vanilla:
        def read(name):
            archive = pack if name in pack.namelist() else vanilla
            return archive.read(name).decode("utf-8")

        def expand(source, included):
            def include(match):
                name = match.group(1)
                namespace, filename = name.split(":", 1) if ":" in name else ("minecraft", name)
                asset = f"assets/{namespace}/shaders/include/{filename}"
                if asset in included:
                    return ""
                included.add(asset)
                return expand(read(asset), included)
            return re.sub(r"#moj_import\s+<([^>]+)>", include, source)

        with tempfile.TemporaryDirectory(prefix="qchat-shaders-") as directory:
            for name in ("rendertype_text", "rendertype_text_see_through",
                         "rendertype_text_intensity", "rendertype_text_intensity_see_through"):
                stages = []
                for extension, stage in (("vsh", "vert"), ("fsh", "frag")):
                    source = expand(read(f"assets/minecraft/shaders/core/{name}.{extension}"), set())
                    # Mojang's preprocessor coalesces #version directives from imports.
                    versions = re.findall(r"^#version\s+(\d+).*$", source, flags=re.MULTILINE)
                    source = re.sub(r"^#version.*$", "", source, flags=re.MULTILINE)
                    source = f"#version {max(map(int, versions))}\n" + source
                    target = pathlib.Path(directory) / f"{name}.{stage}"
                    target.write_text(source, encoding="utf-8")
                    stages.append(str(target))
                subprocess.run([str(pathlib.Path(compiler).resolve()), "-l", *stages], check=True)
                print(f"PASS {pathlib.Path(pack_path).name}: {name}", flush=True)


if __name__ == "__main__":
    if len(sys.argv) != 4:
        raise SystemExit(__doc__)
    validate(*sys.argv[1:])
