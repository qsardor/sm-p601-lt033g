LOCAL_PATH := $(call my-dir)

include $(CLEAR_VARS)
LOCAL_MODULE := spen_aircmd
LOCAL_MODULE_TAGS := optional
LOCAL_SRC_FILES := spen_aircmd.c
LOCAL_CFLAGS := -Wall -Wextra -O2
include $(BUILD_EXECUTABLE)
