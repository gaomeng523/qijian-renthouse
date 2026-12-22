"""Offline checks on local jars. --mysql adds a disposable test instance."""
from pathlib import Path
from tempfile import TemporaryDirectory
from zipfile import ZipFile
import os
import subprocess
import sys

here = Path(__file__).resolve().parent
repo = here.parent / "backend"
java = Path(os.environ.get("JAVA_HOME", "E:/jdk")) / "bin/java.exe"
if not java.is_file():
    java = Path("E:/jdk/bin/java.exe")
with TemporaryDirectory(dir=here) as tmp:
    folder = Path(tmp)
    classes = folder / "classes"
    jars = folder / "lib"
    jars.mkdir()
    for name in ["order", "chat", "portal", "house"]:
        service = f"meng-{name}-service"
        with ZipFile(repo / f"meng-{name}" / service / "target" / (service + ".jar")) as z:
            for item in z.namelist():
                if item.startswith("BOOT-INF/lib/") and item.endswith(".jar"):
                    target = jars / Path(item).name
                elif item.startswith("BOOT-INF/classes/com/meng/") and item.endswith(".class"):
                    target = classes / item[len("BOOT-INF/classes/"):]
                else:
                    continue
                if not target.exists() and target.resolve().is_relative_to(folder.resolve()):
                    target.parent.mkdir(exist_ok=True, parents=True)
                    target.write_bytes(z.read(item))
    cp = str(classes) + os.pathsep + str(jars / "*")
    if "--mysql" in sys.argv:
        import mysql_check
        result = mysql_check.run(java, cp, tmp)
    else:
        result = subprocess.run([java, "-Dfile.encoding=UTF-8", "-cp", cp, here / "RentalCheck.java"], cwd=tmp)
raise SystemExit(result.returncode)
