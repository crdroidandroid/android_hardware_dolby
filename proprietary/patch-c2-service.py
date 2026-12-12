#!/usr/bin/env python3
#
# SPDX-License-Identifier: Apache-2.0
#
# vendor.dolby.media.c2@1.0-service allocates its
# hardware::media::c2::V1_0::utils::ComponentStore with operator new(0x108),
# the size it was built with. On Android 17 the class is 0x110 bytes (see the
# new() in front of the ComponentStore constructor in any service built in
# tree), so the constructor wrote 8 bytes past the allocation. Allocate 0x110.
# Same fix as Evolution-X hardware_dolby e47f408 (for their AIDL service).
#
# Usage: patch-c2-service.py proprietary/vendor/bin/hw/vendor.dolby.media.c2@1.0-service

import sys

OFF = 0x1104                          # vaddr 0x1104, text is mapped 1:1
OLD = bytes.fromhex('00218052')       # mov w0, #0x108
NEW = bytes.fromhex('00228052')       # mov w0, #0x110

path = sys.argv[1]
data = bytearray(open(path, 'rb').read())
if data[OFF:OFF + 4] == NEW:
    sys.exit(f'{path}: already patched')
assert data[OFF:OFF + 4] == OLD, f'{path}: unexpected bytes at {OFF:#x}'
data[OFF:OFF + 4] = NEW
open(path, 'wb').write(data)
