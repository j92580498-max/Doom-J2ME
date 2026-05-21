#!/usr/bin/env python3
"""Generate a tiny 24x24 indexed PNG icon for the MIDlet (Doom-flavoured)."""
import struct
import zlib
from pathlib import Path

W = H = 24

# Palette: 0=transparent, 1=black, 2=red, 3=dark red, 4=highlight
palette = [
    (0, 0, 0),
    (10, 10, 10),
    (200, 20, 20),
    (110, 10, 10),
    (255, 200, 60),
]
alpha = [0, 255, 255, 255, 255]

# 24x24 pixel art: a stylised demon face / Doom "D"
ART = [
    "000000000000000000000000",
    "000001111111111111110000",
    "000011111111111111110000",
    "000011111111111111110000",
    "000011112222221111110000",
    "000011122222222111110000",
    "000011222244222111110000",
    "000012223344222211110000",
    "000012244334422211110000",
    "000012244334422221110000",
    "000012244334422222110000",
    "000012244334422222110000",
    "000012244222244222110000",
    "000012222222222222110000",
    "000011222222222221110000",
    "000011122222222211110000",
    "000011112222221111110000",
    "000011111111111111110000",
    "000011111111111111110000",
    "000011112222221111110000",
    "000011122222221111110000",
    "000011111111111111110000",
    "000001111111111111100000",
    "000000000000000000000000",
]


def png_chunk(tag: bytes, data: bytes) -> bytes:
    return struct.pack(">I", len(data)) + tag + data + struct.pack(
        ">I", zlib.crc32(tag + data) & 0xFFFFFFFF
    )


def main() -> None:
    raw = bytearray()
    for row in ART:
        raw.append(0)
        for ch in row:
            raw.append(int(ch))

    plte = bytearray()
    for r, g, b in palette:
        plte += bytes([r, g, b])

    trns = bytes(alpha)

    signature = b"\x89PNG\r\n\x1a\n"
    ihdr = struct.pack(">IIBBBBB", W, H, 8, 3, 0, 0, 0)
    idat = zlib.compress(bytes(raw), 9)

    png = (
        signature
        + png_chunk(b"IHDR", ihdr)
        + png_chunk(b"PLTE", plte)
        + png_chunk(b"tRNS", trns)
        + png_chunk(b"IDAT", idat)
        + png_chunk(b"IEND", b"")
    )

    out = Path(__file__).resolve().parent.parent / "res" / "icon.png"
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_bytes(png)
    print(f"wrote {out} ({len(png)} bytes)")


if __name__ == "__main__":
    main()
