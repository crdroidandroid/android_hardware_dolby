#!/usr/bin/env python3
#
# SPDX-License-Identifier: Apache-2.0
#
# No decoder-side Dolby processing in C2SoftAc4Dec (libcodec2_soft_ac4dec.so).
# The text segment is mapped 1:1 (LOAD 0x11d000 -> 0x11d000), so file offsets
# equal addresses.
#
# The AC-4 decoder applies its own DAP stage (intelligent EQ, dialogue
# enhancement, virtualizer) with the DMS profile's parameters while Dolby is
# on, and with the "off" parameters otherwise. The DSP DAP on the output is
# the only Dolby processing we want, so Ac4DynamicConfig's "use the off
# parameters" check (vtable +0xb0, at 0x11d2f4) always answers true:
#     0x11d2f8  mov w0, #1
#     0x11d2fc  autiasp
#     0x11d300  ret
# The decoder then runs with virtualization mode 0 and no dialogue
# enhancement, and renders the presentation to plain stereo (output channel
# config 0x200) itself; that rendering is part of AC-4 decoding.
#
# Usage: patch-ac4dec.py proprietary/vendor/lib64/libcodec2_soft_ac4dec.so

import hashlib
import struct
import sys

MD5_OLD = '026d0c8268cef33ba7f2bc24bf7d3fdc'
MD5_NEW = 'b0ed84b053f1da37b64c05ac3d060327'

# (address, old instruction words, new instruction words)
PATCHES = [
    (0x11d2f8, [0xa9be7bfd, 0xf9000bf3, 0x910003fd], [0x52800020, 0xd50323bf, 0xd65f03c0]),
]

path = sys.argv[1]
data = bytearray(open(path, 'rb').read())
md5 = hashlib.md5(data).hexdigest()
if md5 == MD5_NEW:
    sys.exit(f'{path}: already patched')
assert md5 == MD5_OLD, f'{path}: not the expected library (md5 {md5})'
for addr, old, new in PATCHES:
    fmt = f'<{len(old)}I'
    assert list(struct.unpack_from(fmt, data, addr)) == old, f'{path}: unexpected code at {addr:#x}'
    struct.pack_into(fmt, data, addr, *new)
md5 = hashlib.md5(data).hexdigest()
assert md5 == MD5_NEW, f'{path}: patched md5 {md5}, expected {MD5_NEW}'
open(path, 'wb').write(data)
print(f'{path}: patched, md5 {md5}')
