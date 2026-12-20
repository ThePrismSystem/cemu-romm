add_library(CemuAndroid SHARED
        AndroidFilesystemCallbacks.cpp
        AndroidInputHelpers.cpp
        CompressTitleCallbacks.cpp
        GameTitleLoader.cpp
        Image.cpp
        JNIUtils.cpp
        NativeAccount.cpp
        NativeActiveSettings.cpp
        NativeEmulatedUSBDevices.cpp
        NativeEmulation.cpp
        NativeGameTitles.cpp
        NativeGraphicPacks.cpp
        NativeInput.cpp
        NativeLib.cpp
        NativeLocalization.cpp
        NativeLogging.cpp
        NativeSettings.cpp
        NativeSwkbd.cpp
        romm/CemuRomM.cpp
        WuaConverter.cpp
)

cemu_use_precompiled_header(CemuAndroid)

target_link_libraries(CemuAndroid PRIVATE
        -landroid
        CemuCommon
        CemuAudio
        CemuComponents
        CemuCafe
        CemuBin
        CemuGui
        ZArchive::zarchive
        stb
)

# RomM: the kit's JNI, and libromm.so from dependencies/RomM-On-Demand/android/build-libromm.sh
include(${CMAKE_SOURCE_DIR}/dependencies/RomM-On-Demand/android/native/RomMKit.cmake)
romm_kit_add(CemuAndroid ${CMAKE_SOURCE_DIR}/src/android/romm/sdk/lib/${ANDROID_ABI}/libromm.so)
file(GLOB ROMM_KIT_SOURCES ${CMAKE_SOURCE_DIR}/dependencies/RomM-On-Demand/android/native/*.cpp)
set_source_files_properties(${ROMM_KIT_SOURCES} PROPERTIES SKIP_PRECOMPILE_HEADERS ON)
