#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"
#include <jni.h>
#include <android/log.h>
#include <memory>
#include <mutex>
#include <string>
#include <utility>
#include <ctime>

namespace {
constexpr const char* TAG = "FolioDiscordNative";
std::shared_ptr<discordpp::Client> gClient;
std::mutex gMutex;
uint64_t gSessionStart = 0;
void logInfo(const char* message) { __android_log_print(ANDROID_LOG_INFO, TAG, "%s", message); }
std::string fromJString(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return result;
}
std::string limitText(std::string value) {
    if (value.size() > 120) value.resize(120);
    return value;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_folio_gallery_DiscordPresenceNative_initialize(JNIEnv*, jobject, jlong applicationId) {
    std::lock_guard<std::mutex> lock(gMutex);
    try {
        if (!gClient) gClient = std::make_shared<discordpp::Client>();
        gClient->SetApplicationId(static_cast<uint64_t>(applicationId));
        logInfo("Discord Social SDK client initialized for direct Rich Presence");
        return JNI_TRUE;
    } catch (...) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "SDK initialization threw an exception");
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_update(JNIEnv* env, jobject, jstring details, jstring state, jstring image) {
    std::shared_ptr<discordpp::Client> client;
    { std::lock_guard<std::mutex> lock(gMutex); client = gClient; }
    if (!client) return;
    discordpp::Activity activity{};
    if (gSessionStart == 0) {
        gSessionStart = static_cast<uint64_t>(std::time(nullptr));
    }
    discordpp::ActivityTimestamps timestamps{};
    timestamps.SetStart(gSessionStart);
    activity.SetTimestamps(timestamps);
    activity.SetName("Folio");
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetDetails(limitText(fromJString(env, details)));
    activity.SetState(limitText(fromJString(env, state)));
    // Use the exact asset key configured in the Discord Developer Portal.
    discordpp::ActivityAssets assets{};
    const std::string requestedImage = fromJString(env, image);
    assets.SetLargeImage(requestedImage.empty() ? "foliologo" : requestedImage);
    assets.SetLargeText("Folio Gallery");
    activity.SetAssets(std::move(assets));
    __android_log_print(ANDROID_LOG_INFO, TAG, "Publishing presence with large image asset key: %s",
                        requestedImage.empty() ? "foliologo" : requestedImage.c_str());
    client->UpdateRichPresence(std::move(activity), [](discordpp::ClientResult result) {
        if (result.Successful()) logInfo("Rich Presence updated successfully");
        else __android_log_print(ANDROID_LOG_WARN, TAG, "Rich Presence update failed: %s", result.Error().c_str());
    });
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_clear(JNIEnv*, jobject) {
    std::shared_ptr<discordpp::Client> client;
    { std::lock_guard<std::mutex> lock(gMutex); client = gClient; }
    if (client) client->ClearRichPresence();
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_runCallbacks(JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_shutdown(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(gMutex);
    if (gClient) {
        gClient->ClearRichPresence();
        gClient.reset();
        gSessionStart = 0;
    }
}
