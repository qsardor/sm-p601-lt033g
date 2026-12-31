# Copyright (C) 2010 The Android Open Source Project
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#      http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

#
# This file is the build configuration for a full Android
# build for grouper hardware. This cleanly combines a set of
# device-specific aspects (drivers) with a device-agnostic
# product configuration (apps).
#

# Necessary to mount a PC
$(call inherit-product, build/target/product/embedded.mk)

PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/init.recovery.universal5420.rc:root/init.recovery.universal5420.rc

# Discard inherited values and use our own instead.
PRODUCT_NAME := omni_n1axx
PRODUCT_DEVICE := n1axx
PRODUCT_BRAND := Samsung
PRODUCT_MODEL := SM-P601
PRODUCT_MANUFACTURER := Samsung

# Embed GitHub repository & build ID in recovery default.prop for humans & AI agents
PRODUCT_PROPERTY_OVERRIDES += \
    ro.twrp.maintainer=qsardor \
    ro.twrp.build_id=NJH47F.P601XXUFZL1 \
    ro.twrp.source_url=https://github.com/qsardor/sm-p601-lt033g \
    ro.twrp.issues_url=https://github.com/qsardor/sm-p601-lt033g/issues
