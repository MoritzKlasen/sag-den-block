# Baut whisper.cpp als geteilte Bibliotheken mit dynamisch geladenen Backends (ggml-cpu-* für alle CPU-Stufen,
# ggml-vulkan für AMD, Intel, Nvidia und eingebaute Grafik, ggml-metal am Mac) und dazu sdbwhisper, die schlanke
# C-Schnittstelle für die Mod. Fehlt am Zielrechner Vulkan, wird ggml-vulkan einfach nicht geladen: Es bleibt die CPU.
cmake_minimum_required(VERSION 3.20)
project(sdbwhisper C CXX)

# Windows: MSVC-Laufzeit fest einbinden, damit auf dem Zielrechner kein Visual-C++-Paket nötig ist
set(CMAKE_MSVC_RUNTIME_LIBRARY "MultiThreaded$<$<CONFIG:Debug>:Debug>")

set(BUILD_SHARED_LIBS ON CACHE BOOL "" FORCE)
set(GGML_BACKEND_DL ON CACHE BOOL "" FORCE)
set(GGML_NATIVE OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_TESTS OFF CACHE BOOL "" FORCE)
set(WHISPER_BUILD_SERVER OFF CACHE BOOL "" FORCE)
set(GGML_OPENMP OFF CACHE BOOL "" FORCE)   # kein libgomp mitliefern müssen
if(APPLE)
  set(GGML_METAL ON CACHE BOOL "" FORCE)
  set(GGML_METAL_EMBED_LIBRARY ON CACHE BOOL "" FORCE)
else()
  set(GGML_CPU_ALL_VARIANTS ON CACHE BOOL "" FORCE)
  set(GGML_VULKAN ON CACHE BOOL "" FORCE)
endif()

add_subdirectory(whisper.cpp)

add_library(sdbwhisper SHARED sdb_whisper.c)
target_link_libraries(sdbwhisper PRIVATE whisper ggml ggml-base)
if(NOT WIN32)
  set_target_properties(sdbwhisper PROPERTIES C_VISIBILITY_PRESET hidden)
  # Abhängigkeiten im selben Ordner suchen
  set(CMAKE_BUILD_RPATH_USE_ORIGIN ON)
endif()
if(APPLE)
  set_target_properties(sdbwhisper whisper PROPERTIES BUILD_RPATH "@loader_path" INSTALL_RPATH "@loader_path")
elseif(UNIX)
  set_target_properties(sdbwhisper whisper PROPERTIES BUILD_RPATH "$ORIGIN" INSTALL_RPATH "$ORIGIN")
endif()
