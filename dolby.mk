#
# Copyright (C) 2022 FlamingoOS Project
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
#

# Dolby path
DOLBY_PATH := hardware/dolby

# Soong Namespace
PRODUCT_SOONG_NAMESPACES += \
   $(DOLBY_PATH)

# Codecs only: devices with their own Dolby stack (DMS, DAP effect and
# LunarisDolby, e.g. a hardware DAP on the ADSP) set
# TARGET_DOLBY_CODECS_ONLY := true and take only the Dolby Codec2 decoders
# and the spatializer from here. The decoders then use the device's
# vendor.dolby.hardware.dms@2.0 and libdapparamstorage (libshim_dolby covers
# the older libdapparamstorage symbol name), and the device's DMS sepolicy
# (the hal_dms attribute and hal_dms_hwservice).
ifeq ($(TARGET_DOLBY_CODECS_ONLY),true)
$(call soong_config_set,dolby,codecs_only,true)
endif

# TARGET_DOLBY_OSS_DECCFG := true: the device ships its own libdeccfg (e.g.
# libdeccfg-oss from dolby-oss) in place of the prebuilt. The decoders link no
# DMS library themselves, so the DMS libs can then go.
ifeq ($(TARGET_DOLBY_OSS_DECCFG),true)
$(call soong_config_set,dolby,oss_deccfg,true)
endif

ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
# Enable codec support
AUDIO_FEATURE_ENABLED_DS2_DOLBY_DAP := true

# SEPolicy
BOARD_VENDOR_SEPOLICY_DIRS += $(DOLBY_PATH)/sepolicy/vendor
else
BOARD_VENDOR_SEPOLICY_DIRS += $(DOLBY_PATH)/sepolicy/codecs
endif

# HIDL
# The matrix lists the DMS too (optional), for devices whose DMS manifest
# fragment comes from their own blobs.
DEVICE_FRAMEWORK_COMPATIBILITY_MATRIX_FILE += $(DOLBY_PATH)/dolby_framework_matrix.xml
ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
DEVICE_MANIFEST_FILE += $(DOLBY_PATH)/vendor.dolby.hardware.dms@2.0-service.xml
endif
DEVICE_MANIFEST_FILE += $(DOLBY_PATH)/vendor.dolby.media.c2.xml

# Configs
ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/configs/dax-default.xml:$(TARGET_COPY_OUT_VENDOR)/etc/dolby/dax-default.xml
endif
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/configs/media_codecs_dolby_audio.xml:$(TARGET_COPY_OUT_VENDOR)/etc/media_codecs_dolby_audio.xml

# Dolby VNDK libs, for the Dolby effect and DMS blobs
ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
PRODUCT_PACKAGES += \
    libstagefright_foundation-v33
endif

ifneq ($(TARGET_DOLBY_OSS_DECCFG),true)
PRODUCT_PACKAGES += \
    libshim_dolby
endif

ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
# Init
PRODUCT_PACKAGES += \
    init.dolby.rc

# Permissions
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/configs/permissions/privapp-permissions-dolby.xml:$(TARGET_COPY_OUT_SYSTEM_EXT)/etc/permissions/privapp-permissions-dolby.xml
endif # TARGET_DOLBY_CODECS_ONLY

# Overlays (head tracking on by default for new audio devices)
ifneq ($(TARGET_DOLBY_HEAD_TRACKING),false)
PRODUCT_PACKAGES += \
    DolbyFrameworksResCommon
endif

# Spatial Audio
# Needs a spatializer output (AUDIO_OUTPUT_FLAG_SPATIALIZER) in the device's
# audio policy and the spatializer effect in its audio_effects.xml. Devices
# without them set TARGET_DOLBY_SPATIAL_AUDIO := false, which also keeps the
# head tracker feature from being declared.
ifneq ($(TARGET_DOLBY_SPATIAL_AUDIO),false)
# Head tracking needs a head tracker sensor. Devices without one set
# TARGET_DOLBY_HEAD_TRACKING := false: spatial audio stays, without the head
# tracker feature and with head tracking off.
ifneq ($(TARGET_DOLBY_HEAD_TRACKING),false)
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/configs/android.hardware.sensor.dynamic.head_tracker.xml:$(TARGET_COPY_OUT_VENDOR)/etc/permissions/android.hardware.sensor.dynamic.head_tracker.xml
PRODUCT_PROPERTY_OVERRIDES += \
       ro.audio.headtracking_enabled=true
else
PRODUCT_PROPERTY_OVERRIDES += \
       ro.audio.headtracking_enabled=false

# libspatialaudio reports head tracking as supported, and the framework
# offers HEAD_TRACKING_MODE_RELATIVE_WORLD for it. Load the spatializer
# through libspatialaudio_noht in audio_effects.xml instead: same effect,
# head tracking reported as unsupported.
PRODUCT_PACKAGES += \
    libspatialaudio_noht
endif

# Spatial Audio: optimize spatializer effect
PRODUCT_PROPERTY_OVERRIDES += \
       audio.spatializer.effect.util_clamp_min=300

# Spatial Audio: declare use of spatial audio
PRODUCT_PROPERTY_OVERRIDES += \
       ro.audio.spatializer_enabled=true \
       ro.audio.spatializer_transaural_enabled_default=false \
       persist.vendor.audio.spatializer.speaker_enabled=true

# Spatial Audio Proprietary blobs
PRODUCT_PACKAGES += \
    libspatialaudio
endif

# Media (C2)
PRODUCT_PACKAGES += \
    android.hardware.media.c2@1.0.vendor \
    android.hardware.media.c2@1.1.vendor \
    android.hardware.media.c2@1.2.vendor \
    libcodec2_hidl@1.2.vendor \
    libsfplugin_ccodec_utils.vendor \
    libcodec2_soft_common.vendor

# Codec2 Props
# Platform-wide Codec2 settings (dmabuf heaps for every Codec2 store, QTI
# Codec2 audio). Devices with their own Codec2 setup opt out with
# TARGET_DOLBY_CODEC2_PROPS := false; the Dolby decoders don't need them.
ifneq ($(TARGET_DOLBY_CODEC2_PROPS),false)
PRODUCT_VENDOR_PROPERTIES += \
    vendor.audio.c2.preferred=true \
    debug.c2.use_dmabufheaps=1 \
    vendor.qc2audio.suspend.enabled=true \
    vendor.qc2audio.per_frame.flac.dec.enabled=true
endif

ifneq ($(TARGET_DOLBY_CODECS_ONLY),true)
# Dolby Props
PRODUCT_VENDOR_PROPERTIES += \
    ro.vendor.dolby.dax.version=DAX3_3.7.0.8_r1 \
    vendor.audio.dolby.ds2.hardbypass=false \
    vendor.audio.dolby.ds2.enabled=false

# Remove Packages for Dolby Support
PRODUCT_PACKAGES += \
    RemovePackagesDolby

# LunarisDolby
PRODUCT_PACKAGES += \
    LunarisDolby

# Dolby Proprietary blobs
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/proprietary/vendor/etc/init/vendor.dolby.hardware.dms@2.0-service.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/vendor.dolby.hardware.dms@2.0-service.rc

PRODUCT_PACKAGES += \
    libdapparamstorage \
    libdlbpreg \
    vendor.dolby.hardware.dms@2.0 \
    libdlbdsservice \
    liboem_specific \
    vendor.dolby.hardware.dms@2.0-impl \
    vendor.dolby.hardware.dms@2.0-service \
    libdlbvol \
    libswdap \
    libswgamedap \
    libswvqe
endif # TARGET_DOLBY_CODECS_ONLY

# Codec2 (Dolby)
PRODUCT_COPY_FILES += \
    $(DOLBY_PATH)/proprietary/vendor/etc/init/vendor.dolby.media.c2@1.0-service.rc:$(TARGET_COPY_OUT_VENDOR)/etc/init/vendor.dolby.media.c2@1.0-service.rc \

PRODUCT_PACKAGES += \
    libcodec2_soft_ac4dec \
    libcodec2_soft_ddpdec \
    libcodec2_soft_dolby \
    libcodec2_store_dolby \
    vendor.dolby.media.c2@1.0-service

# The prebuilt libdeccfg is disabled when the device ships its own.
ifneq ($(TARGET_DOLBY_OSS_DECCFG),true)
PRODUCT_PACKAGES += \
    libdeccfg
endif
