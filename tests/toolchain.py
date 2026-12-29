"""Resolve test executables from explicit overrides or PATH."""
import os
from pathlib import Path
from shutil import which


def executable(name, *, home=None, override=None):
    binary = name + ('.exe' if os.name == 'nt' else '')
    if override and os.getenv(override):
        candidate = Path(os.environ[override])
    elif home and os.getenv(home):
        candidate = Path(os.environ[home]) / 'bin' / binary
    else:
        found = which(binary)
        if not found:
            raise SystemExit(f'{binary} missing: set {override or home} or add it to PATH')
        candidate = Path(found)
    if not candidate.is_file():
        raise SystemExit(f'Executable missing: {candidate}')
    return candidate.absolute()


def mysql_home():
    server = executable('mysqld', home='MYSQL_TEST_HOME')
    return server.parent.parent, server
