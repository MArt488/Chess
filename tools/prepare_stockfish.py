#!/usr/bin/env python3
"""Get the exact official Stockfish 19 Android/ARM64 release and bundle it.
The ELF runs via ProcessBuilder from nativeLibraryDir; it is not JNI code.
Requires Python >=3.8; no third-party Python modules.
"""
from pathlib import Path
import io
import os
import tarfile
import tempfile
import urllib.request

ROOT = Path(__file__).resolve().parents[1]
DEST = ROOT / 'app/src/main/jniLibs/arm64-v8a/libstockfish.so'
URL = ('https://github.com/official-stockfish/Stockfish/releases/download/'
       'sf_19/stockfish-android-arm64-universal.tar.gz')


def main():
    if DEST.exists() and DEST.stat().st_size > 100_000:
        print('Stockfish already present:', DEST, f'({DEST.stat().st_size:,} bytes)')
        return
    DEST.parent.mkdir(parents=True, exist_ok=True)
    print('Downloading official Stockfish 19 ARM64 (may take time):', URL)
    with tempfile.TemporaryDirectory() as td:
        archive = Path(td) / 'stockfish.tar.gz'
        req = urllib.request.Request(URL, headers={'User-Agent': 'ChessStep/1.0'})
        with urllib.request.urlopen(req, timeout=180) as response, archive.open('wb') as f:
            while True:
                chunk = response.read(1024 * 1024)
                if not chunk:
                    break
                f.write(chunk)
        with tarfile.open(archive, 'r:gz') as tar:
            for member in tar.getmembers():
                if not member.isfile() or member.size < 100_000:
                    continue
                if 'stockfish' not in member.name.lower():
                    continue
                source = tar.extractfile(member)
                if source is None:
                    continue
                header = source.read(20)
                # ELF header: 64-bit, little-endian, machine 183 = AArch64.
                if (header[:4] == b'\x7fELF' and header[4] == 2 and
                        header[5] == 1 and int.from_bytes(header[18:20], 'little') == 183):
                    staging = DEST.with_suffix('.tmp')
                    with staging.open('wb') as out:
                        out.write(header)
                        while True:
                            chunk = source.read(1024 * 1024)
                            if not chunk:
                                break
                            out.write(chunk)
                    os.replace(staging, DEST)
                    print('Bundled Stockfish 19:', DEST, f'({DEST.stat().st_size:,} bytes)')
                    return
    raise RuntimeError('ARM64 Stockfish ELF not found in official archive; inspect release layout.')

if __name__ == '__main__':
    main()
