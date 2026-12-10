cmake_minimum_required(VERSION 3.22.1)
project(folio_discord LANGUAGES CXX)

find_package(discord_partner_sdk REQUIRED CONFIG)

add_library(folio_discord SHARED discord_presence.cpp)
target_compile_features(folio_discord PRIVATE cxx_std_17)
target_include_directories(folio_discord PRIVATE ${CMAKE_CURRENT_SOURCE_DIR})
target_link_libraries(folio_discord PRIVATE discord_partner_sdk::discord_partner_sdk android log)
