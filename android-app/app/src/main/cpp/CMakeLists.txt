cmake_minimum_required(VERSION 3.22.1)
project(moss_sentencepiece_jni LANGUAGES CXX)
include(FetchContent)
set(SPM_ENABLE_SHARED OFF CACHE BOOL "" FORCE)
set(SPM_ENABLE_TRAINING OFF CACHE BOOL "" FORCE)
set(SPM_ENABLE_TCMALLOC OFF CACHE BOOL "" FORCE)
set(SPM_BUILD_TEST OFF CACHE BOOL "" FORCE)
FetchContent_Declare(sentencepiece
    GIT_REPOSITORY https://github.com/google/sentencepiece.git
    GIT_TAG v0.2.0)
FetchContent_MakeAvailable(sentencepiece)
add_library(moss_sentencepiece SHARED sentencepiece_jni.cpp)
target_compile_features(moss_sentencepiece PRIVATE cxx_std_17)
target_link_libraries(moss_sentencepiece PRIVATE sentencepiece-static log)
