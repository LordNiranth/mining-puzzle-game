#!/usr/bin/env python3
"""Gives the game folder its next version. Run after every change to game/, before the commit.

The app reads game/files.txt from the main branch, and downloads what changed.
"""
import hashlib, pathlib, re

root = pathlib.Path(__file__).resolve().parent.parent
game = root / 'game'
listing = game / 'files.txt'
manifest = (root / 'android/AndroidManifest.xml').read_text()

old = listing.read_text() if listing.exists() else 'version 0\n'
files = ''.join(
    f'file {hashlib.sha256(p.read_bytes()).hexdigest()} {p.relative_to(game).as_posix()}\n'
    for p in sorted(game.rglob('*')) if p.is_file() and p != listing)
app = re.search(r'versionCode="(\d+)"', manifest)[1]
body = f'app {app}\n{files}'
version = int(re.match(r'version (\d+)', old)[1])
if old.partition('\n')[2] == body:
    print('nothing changed, still version', version)
else:
    listing.write_text(f'version {version + 1}\n{body}')
    print('game version', version + 1)
