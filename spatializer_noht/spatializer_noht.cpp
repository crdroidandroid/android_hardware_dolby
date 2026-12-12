/*
 * SPDX-License-Identifier: Apache-2.0
 *
 * Wraps the spatializer effect from libspatialaudio. Every call goes to the
 * real effect; only the reply to EFFECT_CMD_GET_PARAM for
 * SPATIALIZER_PARAM_HEADTRACKING_SUPPORTED is forced to false, for devices
 * that have no head tracker.
 */

#define LOG_TAG "spatializer_noht"

#include <dlfcn.h>
#include <errno.h>
#include <stdlib.h>
#include <string.h>

#include <hardware/audio_effect.h>
#include <log/log.h>
#include <system/audio_effects/effect_spatializer.h>

namespace {

#ifdef __LP64__
constexpr const char* kRealLib = "/vendor/lib64/soundfx/libspatialaudio.so";
#else
constexpr const char* kRealLib = "/vendor/lib/soundfx/libspatialaudio.so";
#endif

struct WrappedEffect {
    const struct effect_interface_s* itfe;  // must be first: effect_handle_t points here
    effect_handle_t real;
};

audio_effect_library_t* gReal = nullptr;

audio_effect_library_t* realLib() {
    if (gReal) return gReal;
    void* h = dlopen(kRealLib, RTLD_NOW);
    if (!h) {
        ALOGE("dlopen %s: %s", kRealLib, dlerror());
        return nullptr;
    }
    gReal = reinterpret_cast<audio_effect_library_t*>(dlsym(h, AUDIO_EFFECT_LIBRARY_INFO_SYM_AS_STR));
    if (!gReal) ALOGE("no %s in %s", AUDIO_EFFECT_LIBRARY_INFO_SYM_AS_STR, kRealLib);
    return gReal;
}

WrappedEffect* wrapped(effect_handle_t self) {
    return reinterpret_cast<WrappedEffect*>(self);
}

int32_t wProcess(effect_handle_t self, audio_buffer_t* in, audio_buffer_t* out) {
    effect_handle_t r = wrapped(self)->real;
    return (*r)->process(r, in, out);
}

int32_t wCommand(effect_handle_t self, uint32_t cmdCode, uint32_t cmdSize, void* pCmdData,
                 uint32_t* replySize, void* pReplyData) {
    effect_handle_t r = wrapped(self)->real;
    int32_t ret = (*r)->command(r, cmdCode, cmdSize, pCmdData, replySize, pReplyData);
    if (ret != 0 || cmdCode != EFFECT_CMD_GET_PARAM || pCmdData == nullptr ||
        pReplyData == nullptr || replySize == nullptr ||
        cmdSize < sizeof(effect_param_t) + sizeof(uint32_t)) {
        return ret;
    }
    const auto* cmd = static_cast<const effect_param_t*>(pCmdData);
    if (cmd->psize != sizeof(uint32_t) ||
        *reinterpret_cast<const uint32_t*>(cmd->data) != SPATIALIZER_PARAM_HEADTRACKING_SUPPORTED) {
        return ret;
    }
    auto* reply = static_cast<effect_param_t*>(pReplyData);
    if (reply->status == 0 && reply->vsize >= 1 &&
        *replySize >= sizeof(effect_param_t) + sizeof(uint32_t) + 1) {
        // value follows the 32-bit parameter (psize already padded to 4)
        uint8_t* value = reinterpret_cast<uint8_t*>(reply->data) + sizeof(uint32_t);
        memset(value, 0, reply->vsize);
    }
    return ret;
}

int32_t wGetDescriptor(effect_handle_t self, effect_descriptor_t* desc) {
    effect_handle_t r = wrapped(self)->real;
    return (*r)->get_descriptor(r, desc);
}

int32_t wProcessReverse(effect_handle_t self, audio_buffer_t* in, audio_buffer_t* out) {
    effect_handle_t r = wrapped(self)->real;
    if (!(*r)->process_reverse) return -ENOSYS;
    return (*r)->process_reverse(r, in, out);
}

const struct effect_interface_s kInterface = {
        wProcess,
        wCommand,
        wGetDescriptor,
        wProcessReverse,
};

int32_t createEffect(const effect_uuid_t* uuid, int32_t sessionId, int32_t ioId,
                     effect_handle_t* pHandle) {
    audio_effect_library_t* lib = realLib();
    if (!lib || !pHandle) return -EINVAL;
    effect_handle_t real = nullptr;
    int32_t ret = lib->create_effect(uuid, sessionId, ioId, &real);
    if (ret != 0) return ret;
    auto* w = static_cast<WrappedEffect*>(calloc(1, sizeof(WrappedEffect)));
    if (!w) {
        lib->release_effect(real);
        return -ENOMEM;
    }
    w->itfe = &kInterface;
    w->real = real;
    *pHandle = reinterpret_cast<effect_handle_t>(w);
    return 0;
}

int32_t releaseEffect(effect_handle_t handle) {
    audio_effect_library_t* lib = realLib();
    if (!lib || !handle) return -EINVAL;
    WrappedEffect* w = wrapped(handle);
    int32_t ret = lib->release_effect(w->real);
    free(w);
    return ret;
}

int32_t getDescriptor(const effect_uuid_t* uuid, effect_descriptor_t* desc) {
    audio_effect_library_t* lib = realLib();
    if (!lib) return -EINVAL;
    return lib->get_descriptor(uuid, desc);
}

}  // namespace

extern "C" __attribute__((visibility("default"))) audio_effect_library_t AUDIO_EFFECT_LIBRARY_INFO_SYM = {
        .tag = AUDIO_EFFECT_LIBRARY_TAG,
        .version = EFFECT_LIBRARY_API_VERSION,
        .name = "Spatializer without head tracking",
        .implementor = "raphael-6-12",
        .create_effect = createEffect,
        .release_effect = releaseEffect,
        .get_descriptor = getDescriptor,
};
