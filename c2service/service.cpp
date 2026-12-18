//
// SPDX-License-Identifier: Apache-2.0
//
// Codec2 HAL service for the Dolby decoders (libcodec2_store_dolby), built
// from source in place of the prebuilt: same instance and setup. The prebuilt
// allocated utils::ComponentStore at the size it was built with, so it
// overran the heap on later Android versions.

#define LOG_TAG "vendor.dolby.media.c2@1.0-service"

#include <binder/ProcessState.h>
#include <codec2/hidl/1.0/ComponentStore.h>
#include <hidl/HidlTransportSupport.h>
#include <log/log.h>
#include <signal.h>

namespace android {
std::shared_ptr<C2ComponentStore> GetCodec2DolbyComponentStore();  // libcodec2_store_dolby
}

int main() {
    using namespace android;
    using hardware::media::c2::V1_0::IComponentStore;
    using hardware::media::c2::V1_0::utils::ComponentStore;

    ALOGD("vendor.dolby.media.c2@1.0-service starting...");
    signal(SIGPIPE, SIG_IGN);

    // The decoders' DMS client talked to the DMS over vndbinder.
    ProcessState::initWithDriver("/dev/vndbinder");
    ProcessState::self()->startThreadPool();
    hardware::configureRpcThreadpool(8, true /* callerWillJoin */);

    sp<IComponentStore> store = new ComponentStore(GetCodec2DolbyComponentStore());
    if (store->registerAsService("default1") != OK) {
        ALOGE("Cannot register Codec2's IComponentStore service.");
    } else {
        ALOGI("Codec2's IComponentStore service created.");
    }
    hardware::joinRpcThreadpool();
    return 1;  // joinRpcThreadpool() does not return
}
