#!/usr/bin/env python3
#
# SPDX-License-Identifier: Apache-2.0
#
# Two fixes to C2SoftDdpDec (libcodec2_soft_ddpdec.so), so the ac3/eac3
# decoders pass CTS CodecDecoderTest, CodecDecoderValidationTest and
# CodecDecoderPauseTest. The text segment is mapped 1:1 (LOAD 0x15c000 ->
# 0x15c000), so file offsets equal addresses.
#
# 1. Output timestamps. process() stamps each output with the work's input
#    timestamp minus the decoder + in-decoder processing latency, and clamps
#    negative results to 0:
#        0x163118  ldr x9, [x20, #0x178]   // input timestamp
#        0x163120  sub x9, x9, x26         // - latency
#        0x163128  str x9, [x8, #0x40]     // output ordinal timestamp
#    The first works then all come out at 0, so output timestamps are not
#    strictly increasing. Keep the input timestamp, like the platform
#    decoders do: replace the sub with mov x9, x9.
#
# 2. Decoder state across stop/start. onReset() is onStop() (same vtable
#    slot) and only reset puts the component back through onInit(), so only
#    reset reopens the decoder and recreates the in-decoder AProcessor. After
#    stop/start the decoder keeps its one-frame delay line and the AProcessor
#    its filter state: the next stream gains a frame and its samples differ.
#    Make onStop() close the decoder, delete the AProcessor and continue in
#    initDecoder() just after its entry log. Both functions use the same
#    frame (x29/x30 at sp, x20/x19 at sp+0x10), so initDecoder()'s epilogue
#    returns for onStop():
#        0x161314  stp x20, x19, [sp, #0x10]
#        0x161318  mov x29, sp
#        0x16131c  mov x19, x0
#        0x161320  ldp x0, x1, [x19, #0x140]  // config, decoder handle
#        0x161324  bl  ddpdec_close
#        0x161328  ldr x20, [x19, #0x130]     // AProcessor
#        0x16132c  cbz x20, 0x161340
#        0x161330  mov x0, x20
#        0x161334  bl  dolby::AProcessor::~AProcessor()
#        0x161338  mov x0, x20
#        0x16133c  bl  operator delete(void*)
#        0x161340  strb wzr, [x19, #0x16f]   // opened flag, as after release
#        0x161344  b   0x160eb8               // initDecoder() + 0x44
#    The opened flag must be clear, or setMultiChannelPCMOutDownmix() returns
#    early and the AProcessor gets no output channel configuration.
#
# Usage: patch-ddpdec.py proprietary/vendor/lib64/libcodec2_soft_ddpdec.so

import hashlib
import struct
import sys

MD5_OLD = 'd64bd5f577b335ad547c8b899b162a03'
MD5_NEW = '3e76841f5aabb5b8cf2e8ca7a16b3d2a'

# (address, old instruction words, new instruction words)
PATCHES = [
    (0x163120, [0xcb1a0129], [0xaa0903e9]),
    (0x161314,
     [0xf9000bf3, 0x910003fd, 0xaa0003f3, 0xf9409800, 0xb9419a61, 0xf900ae7f,
      0x9405b7fd, 0x7902727f, 0xf9400bf3, 0x2a1f03e0, 0xa8c27bfd, 0xd50323bf,
      0xd65f03c0],
     [0xa9014ff4, 0x910003fd, 0xaa0003f3, 0xa9540660, 0x9405b717, 0xf9409a74,
      0xb40000b4, 0xaa1403e0, 0x9405b7ff, 0xaa1403e0, 0x9405b6c5, 0x3905be7f,
      0x17fffedd]),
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
