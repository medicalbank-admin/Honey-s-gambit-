cmake_minimum_required(VERSION 3.22.1)
project(honeysgambit_stockfish LANGUAGES C CXX)
include(FetchContent)
set(FETCHCONTENT_QUIET OFF)
FetchContent_Declare(
    stockfish_android
    GIT_REPOSITORY https://github.com/chesswow/stockfish.git
    GIT_TAG 028e24b5d52bf652fba036084d9a7040d4020111
    GIT_SHALLOW FALSE
)
FetchContent_GetProperties(stockfish_android)
if(NOT stockfish_android_POPULATED)
    FetchContent_Populate(stockfish_android)
endif()
set(STOCKFISH_DIR "${stockfish_android_SOURCE_DIR}/src" CACHE PATH "Stockfish source directory" FORCE)
add_subdirectory("${stockfish_android_SOURCE_DIR}/android" "${CMAKE_CURRENT_BINARY_DIR}/stockfish")
