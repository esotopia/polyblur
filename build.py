#!/usr/bin/env python3
"""Builds the mod into dist/. Needs Python 3 and JDK 21 or newer on PATH."""
import hashlib, json, pathlib, shutil, subprocess, tempfile, zipfile

ROOT = pathlib.Path(__file__).resolve().parent
BASE = ROOT / "base" / "polyblur-2.2.13-steadyblur-1.8.9.jar"
BASE_SHA256 = "ac8c8454ab4b9e07a9e40f105a0de81b3799c8756252ce74cdbb8402e792a74a"
VERSION = "2.3.0"
OUT = ROOT / "dist" / f"polyblur-{VERSION}-1.8.9.jar"
ASM = ["--add-exports=java.base/jdk.internal.org.objectweb.asm" + p + "=ALL-UNNAMED"
       for p in ("", ".tree", ".tree.analysis")]


def run(*command):
    subprocess.run([str(c) for c in command], check=True)


def main():
    if hashlib.sha256(BASE.read_bytes()).hexdigest() != BASE_SHA256:
        raise SystemExit("base jar does not match the one this build expects")
    with tempfile.TemporaryDirectory() as tmp:
        tmp = pathlib.Path(tmp)
        jar, classes, tool = tmp / "jar", tmp / "classes", tmp / "tool"
        with zipfile.ZipFile(BASE) as source:
            source.extractall(jar)

        run("javac", *ASM, "-d", tool, ROOT / "tools" / "Patch.java")
        run("java", *ASM, "-cp", tool, "Patch", jar)

        # Stubs stand in for Minecraft and the libraries at compile time; they are not packaged.
        stubs = sorted((ROOT / "src" / "stubs").rglob("*.java"))
        sources = sorted((ROOT / "src" / "java").rglob("*.java"))
        run("javac", "--release", "21", "-d", classes, *stubs, *sources)
        for source in sources:
            relative = source.relative_to(ROOT / "src" / "java").with_suffix("")
            target = jar / relative.parent
            for built in (classes / relative.parent).glob("*.class"):
                if built.stem == relative.name or built.stem.startswith(relative.name + "$"):
                    target.mkdir(parents=True, exist_ok=True)
                    shutil.copy(built, target / built.name)

        # the old Kotlin config's helper classes are replaced by the Java config
        for leftover in (jar / "org/polyfrost/polyblur/client").glob("PolyBlurConfig$*.class"):
            leftover.unlink()

        shutil.copytree(ROOT / "src" / "resources", jar, dirs_exist_ok=True)

        mixins = jar / "mixins.polyblur.json"
        data = json.loads(mixins.read_text())
        data["mixins"] += ["client.Mixin_Nametags", "client.Mixin_TagPass"]
        mixins.write_text(json.dumps(data, indent=2))
        mod = jar / "fabric.mod.json"
        data = json.loads(mod.read_text())
        data["version"] = VERSION
        mod.write_text(json.dumps(data, indent=2))

        OUT.parent.mkdir(exist_ok=True)
        with zipfile.ZipFile(OUT, "w", zipfile.ZIP_DEFLATED) as out:
            # the manifest goes first, as Java tools expect
            files = sorted((p for p in jar.rglob("*") if p.is_file()),
                           key=lambda p: (p.name != "MANIFEST.MF", p.as_posix()))
            for path in files:
                out.write(path, path.relative_to(jar).as_posix())
    print(OUT)


if __name__ == "__main__":
    main()
