// Folio <-> Discord Social SDK bridge.
// Every call is verified against discordpp.h shipped in app/libs/discord_partner_sdk.aar.
// Kotlin (DiscordPresence.kt) owns all policy: what to show, privacy, throttling and the session start time.
// This file only builds the Activity payload and reports the SDK's result back.
#define DISCORDPP_IMPLEMENTATION
#include "discordpp.h"
#include <jni.h>
#include <android/log.h>
#include <atomic>
#include <memory>
#include <mutex>
#include <string>
#include <utility>

namespace {
constexpr const char* TAG = "FolioDiscordNative";
constexpr const char* DEFAULT_IMAGE = "https://raw.githubusercontent.com/guyincrown/folioicon/main/IMG_20261210_191524.jpg";
constexpr const char* APP_NAME = "Folio";

std::shared_ptr<discordpp::Client> gClient;
std::mutex gMutex;

// Result of the most recent UpdateRichPresence call: 0 none/pending, 1 success, 2 failure.
std::atomic<int> gLastResult{0};
// Whether the Discord app is installed: -1 unknown, 0 no, 1 yes (from Client::IsDiscordAppInstalled).
std::atomic<int> gInstalled{-1};

std::string fromJString(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return result;
}

// Discord limits details/state to 128 characters. Cut on a UTF-8 boundary so multi-byte names never break.
std::string limitText(std::string value, size_t max) {
    if (value.size() <= max) return value;
    size_t cut = max;
    while (cut > 0 && (static_cast<unsigned char>(value[cut]) & 0xC0) == 0x80) --cut;
    value.resize(cut);
    return value;
}

std::shared_ptr<discordpp::Client> client() {
    std::lock_guard<std::mutex> lock(gMutex);
    return gClient;
}
}  // namespace

extern "C" JNIEXPORT jboolean JNICALL
Java_com_folio_gallery_DiscordPresenceNative_initialize(JNIEnv*, jobject, jlong applicationId) {
    std::lock_guard<std::mutex> lock(gMutex);
    try {
        if (!gClient) {
            gClient = std::make_shared<discordpp::Client>();
            // SDK warnings/errors go to logcat only. Folio never puts private vault data into an activity,
            // so nothing private can appear here.
            gClient->AddLogCallback(
                [](std::string message, discordpp::LoggingSeverity severity) {
                    __android_log_print(severity == discordpp::LoggingSeverity::Error ? ANDROID_LOG_ERROR : ANDROID_LOG_WARN,
                                        TAG, "SDK: %s", message.c_str());
                },
                discordpp::LoggingSeverity::Warning);
        }
        // The application ID identifies Folio to Discord; it is NOT used to resolve the large image.
        // The large image is supplied separately as an external HTTPS URL in ActivityAssets below.
        gClient->SetApplicationId(static_cast<uint64_t>(applicationId));
        gClient->IsDiscordAppInstalled([](bool installed) { gInstalled.store(installed ? 1 : 0); });
        __android_log_print(ANDROID_LOG_INFO, TAG, "Discord Social SDK client ready");
        return JNI_TRUE;
    } catch (...) {
        __android_log_print(ANDROID_LOG_ERROR, TAG, "SDK initialization failed");
        gClient.reset();
        return JNI_FALSE;
    }
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_update(JNIEnv* env, jobject, jstring details, jstring state,
                                                    jstring largeImage, jstring largeText, jlong startMillis) {
    auto c = client();
    if (!c) return;

    discordpp::Activity activity{};
    // Set the name explicitly. When Discord on Android cannot resolve the application record it falls back to
    // the generic "Game"; an explicit name makes the status read "Playing Folio".
    activity.SetName(APP_NAME);
    activity.SetType(discordpp::ActivityTypes::Playing);
    activity.SetStatusDisplayType(discordpp::StatusDisplayTypes::Name);  // "Playing Folio"
    const std::string d = limitText(fromJString(env, details), 128);
    const std::string s = limitText(fromJString(env, state), 128);
    // Discord rejects 1-character strings, so only send fields with at least 2 bytes.
    if (d.size() >= 2) activity.SetDetails(d);
    if (s.size() >= 2) activity.SetState(s);

    discordpp::ActivityTimestamps timestamps{};
    // Milliseconds since epoch, owned by Kotlin so it survives screen changes, reconnects and re-initialization.
    if (startMillis > 0) {
        timestamps.SetStart(static_cast<uint64_t>(startMillis));
        activity.SetTimestamps(timestamps);
    }

    discordpp::ActivityAssets assets{};
    std::string image = fromJString(env, largeImage);
    if (image.empty()) image = DEFAULT_IMAGE;
    // Passing a full HTTPS URL makes Discord fetch this image directly instead of looking up an
    // uploaded Developer Portal asset key for this application.
    assets.SetLargeImage(image);
    const std::string text = limitText(fromJString(env, largeText), 128);
    if (text.size() >= 2) assets.SetLargeText(text);
    activity.SetAssets(assets);

    gLastResult.store(0);
    c->UpdateRichPresence(std::move(activity), [](discordpp::ClientResult result) {
        if (result.Successful()) {
            gLastResult.store(1);
        } else {
            gLastResult.store(2);
            __android_log_print(ANDROID_LOG_WARN, TAG, "Rich Presence update failed: %s", result.Error().c_str());
        }
    });
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_clear(JNIEnv*, jobject) {
    auto c = client();
    if (c) c->ClearRichPresence();
    gLastResult.store(0);
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_runCallbacks(JNIEnv*, jobject) {
    discordpp::RunCallbacks();
}

/** Last update result (0 pending, 1 ok, 2 failed). */
extern "C" JNIEXPORT jint JNICALL
Java_com_folio_gallery_DiscordPresenceNative_lastResult(JNIEnv*, jobject) {
    return gLastResult.load();
}

/** Discord app installed: -1 unknown, 0 no, 1 yes. */
extern "C" JNIEXPORT jint JNICALL
Java_com_folio_gallery_DiscordPresenceNative_discordInstalled(JNIEnv*, jobject) {
    return gInstalled.load();
}

extern "C" JNIEXPORT void JNICALL
Java_com_folio_gallery_DiscordPresenceNative_shutdown(JNIEnv*, jobject) {
    std::lock_guard<std::mutex> lock(gMutex);
    if (gClient) {
        gClient->ClearRichPresence();
        gClient.reset();
    }
    gLastResult.store(0);
}
