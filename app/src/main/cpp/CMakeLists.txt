cmake_minimum_required(VERSION 3.22.1)
project("pc_emulator_native")

add_library(
    pc_emulator_native
    SHARED
    pc_emulator_jni.cpp
)

find_library(log-lib log)

target_link_libraries(
    pc_emulator_native
    ${log-lib}
)
