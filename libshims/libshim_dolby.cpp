//
// SPDX-FileCopyrightText: The LineageOS Project
// SPDX-License-Identifier: Apache-2.0
//

#include <log/log.h>
#include <dlfcn.h>

extern "C" void _ZNK7android7RefBase9incStrongEPKv(void* thisptr, const void* id) {
    if (!thisptr) {
        ALOGE("DolbyShim: incStrong called on nullptr!");
        return;
    }
    typedef void (*RealFunc)(void*, const void*);
    static RealFunc real = (RealFunc)dlsym(RTLD_NEXT, "_ZNK7android7RefBase9incStrongEPKv");
    if (real) real(thisptr, id);
}

extern "C" void _ZNK7android7RefBase9decStrongEPKv(void* thisptr, const void* id) {
    if (!thisptr) {
        ALOGE("DolbyShim: decStrong called on nullptr!");
        return;
    }
    typedef void (*RealFunc)(void*, const void*);
    static RealFunc real = (RealFunc)dlsym(RTLD_NEXT, "_ZNK7android7RefBase9decStrongEPKv");
    if (real) real(thisptr, id);
}

// libdeccfg imports dolby::DapParamStore::getDeviceParamCache with its
// audio_devices_t signature. Other builds of libdapparamstorage (e.g. the one
// next to a hardware DAP's DMS) export the same function with unsigned int,
// which mangles differently; the code and the cache layout are the same.
// The Codec2 service links this shim and it is built with -z global, so it
// is in the global group and libdeccfg's reference binds here: use the audio_devices_t symbol if a
// library after us has it, else the unsigned int one.
extern "C" void* _ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorI15audio_devices_tPNS_13DapParamCacheEEES3_(
        void* cache, unsigned int device) {
    typedef void* (*RealFunc)(void*, unsigned int);
    static RealFunc real = []() {
        void* f = dlsym(RTLD_NEXT,
                "_ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorI15audio_devices_tPNS_13DapParamCacheEEES3_");
        if (!f)
            f = dlsym(RTLD_DEFAULT,
                    "_ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorIjPNS_13DapParamCacheEEEj");
        if (!f) ALOGE("DolbyShim: no DapParamStore::getDeviceParamCache");
        return reinterpret_cast<RealFunc>(f);
    }();
    return real ? real(cache, device) : nullptr;
}
