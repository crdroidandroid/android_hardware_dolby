#
# Copyright (C) 2022 FlamingoOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Dolby engine DAX3_3.7.0.8_r1 (HIDL) and the app, for devices whose stock vendor
# has no engine. BoardConfigDolby.mk of this directory goes with it.
#
# TARGET_DOLBY_DAX_CONFIG: tuning file of the device, optional

# Dolby path
DOLBY_PATH := hardware/dolby/hidl
TARGET_DOLBY_DAX_CONFIG ?= $(DOLBY_PATH)/configs/dax-default.xml

# App
$(call inherit-product, hardware/dolby/dolby.mk)

# Soong Namespace
PRODUCT_SOONG_NAMESPACES += \
    $(DOLBY_PATH)

# AUDIO_FEATURE_ENABLED_DS2_DOLBY_DAP stays off: it makes the audio HAL drive
# the Dolby modules of the DSP firmware, but here the effect runs on the CPU.

# HIDL
PRODUCT_PACKAGES += \
    vendor.dolby.hardware.dms@2.0-service.xml \
    vendor.dolby.media.c2.xml

# Configs
PRODUCT_COPY_FILES += \
    $(TARGET_DOLBY_DAX_CONFIG):$(TARGET_COPY_OUT_VENDOR)/etc/dolby/dax-default.xml \
    $(DOLBY_PATH)/configs/media_codecs_dolby_audio.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_dolby_audio.xml \
    $(DOLBY_PATH)/proprietary/vendor/etc/init/vendor.dolby.hardware.dms@2.0-service.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/vendor.dolby.hardware.dms@2.0-service.rc \
    $(DOLBY_PATH)/proprietary/vendor/etc/init/vendor.dolby.media.c2@1.0-service.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/vendor.dolby.media.c2@1.0-service.rc

# Dolby VNDK libs
PRODUCT_PACKAGES += \
    libstagefright_foundation-v33

# Media (C2)
PRODUCT_PACKAGES += \
    android.hardware.media.c2@1.0.vendor \
    android.hardware.media.c2@1.1.vendor \
    android.hardware.media.c2@1.2.vendor \
    libavservices_minijail_vendor \
    libcodec2_hidl@1.0.vendor \
    libcodec2_hidl@1.1.vendor \
    libcodec2_hidl@1.2.vendor \
    libcodec2_soft_common.vendor \
    libsfplugin_ccodec_utils.vendor

# Dolby Props
PRODUCT_VENDOR_PROPERTIES += \
    ro.vendor.dolby.dax.version=DAX3_3.7.0.8_r1

# Dolby Proprietary blobs
PRODUCT_PACKAGES += \
    libcodec2_soft_ac4dec \
    libcodec2_soft_ddpdec \
    libcodec2_soft_dolby \
    libcodec2_store_dolby \
    libdapparamstorage \
    libdapparamstorage-dolby \
    libdeccfg \
    libdlbdsservice \
    libdlbpreg \
    libdlbvol \
    liboem_specific \
    libstagefright_foundation-dolby \
    libswdap \
    libswgamedap \
    libswvqe \
    vendor.dolby.hardware.dms@2.0 \
    vendor.dolby.hardware.dms@2.0-dolby \
    vendor.dolby.hardware.dms@2.0-impl \
    vendor.dolby.hardware.dms@2.0-service \
    vendor.dolby.media.c2@1.0-service
