cmake_minimum_required(VERSION 3.22.1)
project(moss_sentencepiece_jni LANGUAGES CXX)

include(FetchContent)
set(SPM_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(SPM_BUILD_TRAINER OFF CACHE BOOL "" FORCE)
set(SPM_BUILD_SHARED OFF CACHE BOOL "" FORCE)
set(SPM_BUILD_STATIC ON CACHE BOOL "" FORCE)
set(SPM_ENABLE_TCMALLOC OFF CACHE BOOL "" FORCE)
FetchContent_Declare(sentencepiece
    GIT_REPOSITORY https://github.com/google/sentencepiece.git
    GIT_TAG v0.2.0
    GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(sentencepiece)

add_library(moss_sentencepiece_jni SHARED moss_sentencepiece_jni.cpp)
target_compile_features(moss_sentencepiece_jni PRIVATE cxx_std_17)
target_include_directories(moss_sentencepiece_jni PRIVATE ${sentencepiece_SOURCE_DIR}/src)
find_library(android-log-lib log REQUIRED)
target_link_libraries(moss_sentencepiece_jni PRIVATE sentencepiece-static ${android-log-lib})
