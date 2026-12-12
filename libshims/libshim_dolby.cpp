//
// SPDX-FileCopyrightText: The LineageOS Project
// SPDX-License-Identifier: Apache-2.0
//

#include <log/log.h>
#include <dlfcn.h>
#include <stdlib.h>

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
// is in the global group and libdeccfg's reference binds here. Forward to
// libdapparamstorage by handle: it is loaded as libdeccfg's dependency, which
// is not in the global group, so RTLD_DEFAULT does not find it.
extern "C" void* _ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorI15audio_devices_tPNS_13DapParamCacheEEES3_(
        void* cache, unsigned int device) {
    typedef void* (*RealFunc)(void*, unsigned int);
    static RealFunc real = []() -> RealFunc {
        void* h = dlopen("libdapparamstorage.so", RTLD_NOW | RTLD_NOLOAD);
        if (!h) h = dlopen("libdapparamstorage.so", RTLD_NOW);
        if (!h) {
            ALOGE("DolbyShim: dlopen libdapparamstorage.so: %s", dlerror());
            return nullptr;
        }
        void* f = dlsym(h,
                "_ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorIjPNS_13DapParamCacheEEEj");
        if (!f)
            f = dlsym(h,
                    "_ZN5dolby13DapParamStore19getDeviceParamCacheEPN7android11KeyedVectorI15audio_devices_tPNS_13DapParamCacheEEES3_");
        if (!f) ALOGE("DolbyShim: no DapParamStore::getDeviceParamCache in libdapparamstorage.so");
        return reinterpret_cast<RealFunc>(f);
    }();
    if (!real) abort();  // a null cache would only crash later, inside libdeccfg
    return real(cache, device);
}
