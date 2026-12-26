#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# The Dolby app, for every device. A device whose stock vendor has no Dolby
# engine inherits hidl/hidl.mk instead, which includes this file.

# Soong namespaces
PRODUCT_SOONG_NAMESPACES += \
    hardware/dolby

# App
PRODUCT_PACKAGES += \
    LunarisDolby
