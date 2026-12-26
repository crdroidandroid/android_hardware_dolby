#
# SPDX-FileCopyrightText: The LineageOS Project
# SPDX-License-Identifier: Apache-2.0
#

# For devices whose stock vendor has the AIDL engine (vendor.dolby.dms). The
# engine itself stays in the vendor tree of the device.
# Include this after DEVICE_FRAMEWORK_COMPATIBILITY_MATRIX_FILE is set.

DEVICE_FRAMEWORK_COMPATIBILITY_MATRIX_FILE += hardware/dolby/aidl/dolby_framework_matrix.xml
BOARD_VENDOR_SEPOLICY_DIRS += hardware/dolby/aidl/sepolicy/vendor
