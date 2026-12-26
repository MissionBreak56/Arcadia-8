#ifndef ARCADIA_RETRO_ACHIEVEMENTS_H
#define ARCADIA_RETRO_ACHIEVEMENTS_H
#include <cstddef>
#include <cstdint>
#include <string>
namespace libretrodroid {
void retroAchievementsGameLoaded(uint32_t consoleId, const std::string& path, const uint8_t* data, size_t size);
void retroAchievementsDoFrame();
void retroAchievementsShutdown();
}
#endif
