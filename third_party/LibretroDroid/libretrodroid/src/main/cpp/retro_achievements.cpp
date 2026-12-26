#include "retro_achievements.h"
#include "libretrodroid.h"
#include "log.h"

#include <jni.h>
#include <android/log.h>
#include <rc_client.h>
#include <rc_libretro.h>
#include <rc_consoles.h>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <mutex>
#include <string>
#include <unordered_map>
#include <vector>

namespace {
struct PendingRequest {
    rc_client_server_callback_t callback = nullptr;
    void* callbackData = nullptr;
    bool active = true;
};

JavaVM* g_vm = nullptr;
jclass g_libretroClass = nullptr;
jmethodID g_dispatchMethod = nullptr;
std::recursive_mutex g_mutex;
std::mutex g_requestMutex;
std::unordered_map<jlong, PendingRequest> g_pending;
std::atomic<jlong> g_nextRequest{1};
rc_client_t* g_client = nullptr;
std::string g_state = "Desconectado";
std::string g_user;
std::string g_token;
std::string g_game;
std::string g_lastEvent;
uint32_t g_consoleId = RC_CONSOLE_UNKNOWN;
std::chrono::steady_clock::time_point g_lastFrameTime{};
bool g_hasFrame = false;
std::string g_gamePath;
std::vector<uint8_t> g_gameData;

JNIEnv* getEnv(bool& attached) {
    attached = false;
    if (!g_vm) return nullptr;
    JNIEnv* env = nullptr;
    jint result = g_vm->GetEnv(reinterpret_cast<void**>(&env), JNI_VERSION_1_6);
    if (result == JNI_EDETACHED) {
        if (g_vm->AttachCurrentThread(&env, nullptr) != JNI_OK) return nullptr;
        attached = true;
    } else if (result != JNI_OK) return nullptr;
    return env;
}

uint32_t RC_CCONV readMemory(uint32_t address, uint8_t* buffer, uint32_t count, rc_client_t*) {
    return libretrodroid::LibretroDroid::getInstance().readAchievementMemory(address, buffer, count);
}

void RC_CCONV serverCall(const rc_api_request_t* request, rc_client_server_callback_t callback,
                         void* callbackData, rc_client_t*) {
    if (!request || !callback || !g_libretroClass || !g_dispatchMethod) return;
    const jlong handle = g_nextRequest.fetch_add(1);
    {
        std::lock_guard<std::mutex> lock(g_requestMutex);
        g_pending.emplace(handle, PendingRequest{callback, callbackData, true});
    }
    bool attached = false;
    JNIEnv* env = getEnv(attached);
    if (!env) {
        std::lock_guard<std::mutex> lock(g_requestMutex);
        g_pending.erase(handle);
        return;
    }
    jstring url = env->NewStringUTF(request->url ? request->url : "");
    jstring post = request->post_data ? env->NewStringUTF(request->post_data) : nullptr;
    env->CallStaticVoidMethod(g_libretroClass, g_dispatchMethod, url, post, handle);
    if (env->ExceptionCheck()) {
        env->ExceptionClear();
        std::lock_guard<std::mutex> lock(g_requestMutex);
        g_pending.erase(handle);
    }
    if (url) env->DeleteLocalRef(url);
    if (post) env->DeleteLocalRef(post);
    if (attached) g_vm->DetachCurrentThread();
}

void RC_CCONV gameLoadCallback(int result, const char* error, rc_client_t* client, void*);

void RC_CCONV loginCallback(int result, const char* error, rc_client_t* client, void*) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (result == RC_OK) {
        const rc_client_user_t* user = rc_client_get_user_info(client);
        if (user) {
            g_user = user->display_name ? user->display_name : (user->username ? user->username : "");
            g_token = user->token ? user->token : "";
        }
        g_state = "Conectado";
        g_lastEvent = "Login realizado com sucesso";
        if (g_consoleId != RC_CONSOLE_UNKNOWN && (!g_gamePath.empty() || !g_gameData.empty())) {
            rc_client_begin_identify_and_load_game(client, g_consoleId,
                g_gamePath.empty() ? nullptr : g_gamePath.c_str(),
                g_gameData.empty() ? nullptr : g_gameData.data(), g_gameData.size(), gameLoadCallback, nullptr);
        }
    } else {
        g_state = error ? std::string("Erro: ") + error : "Falha na autenticação";
        g_token.clear();
    }
}

void RC_CCONV eventHandler(const rc_client_event_t* event, rc_client_t*) {
    if (!event) return;
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (event->type == RC_CLIENT_EVENT_ACHIEVEMENT_TRIGGERED && event->achievement) {
        g_lastEvent = std::string("Conquista desbloqueada: ") +
            (event->achievement->title ? event->achievement->title : "Conquista");
    } else if (event->type == RC_CLIENT_EVENT_SERVER_ERROR && event->server_error) {
        g_lastEvent = event->server_error->error_message ? event->server_error->error_message : "Erro do servidor";
    } else if (event->type == RC_CLIENT_EVENT_DISCONNECTED) {
        g_lastEvent = "Conexão perdida; sincronização pendente";
    } else if (event->type == RC_CLIENT_EVENT_RECONNECTED) {
        g_lastEvent = "Conexão restabelecida";
    }
}

void ensureClient(JNIEnv* env) {
    if (!g_vm) env->GetJavaVM(&g_vm);
    if (!g_libretroClass) {
        jclass local = env->FindClass("com/swordfish/libretrodroid/RetroAchievementsHttp");
        if (local) {
            g_libretroClass = static_cast<jclass>(env->NewGlobalRef(local));
            g_dispatchMethod = env->GetStaticMethodID(local, "dispatchRequest",
                "(Ljava/lang/String;Ljava/lang/String;J)V");
            env->DeleteLocalRef(local);
        }
    }
    if (!g_client && g_dispatchMethod) {
        g_client = rc_client_create(readMemory, serverCall);
        if (g_client) {
            // Arcadia 8 currently uses savestates and automatic resume; only Casual is safe.
            rc_client_set_hardcore_enabled(g_client, 0);
            rc_client_set_event_handler(g_client, eventHandler);
            g_state = "Pronto para conectar";
        }
    }
}

void RC_CCONV gameLoadCallback(int result, const char* error, rc_client_t* client, void*) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (result == RC_OK) {
        const rc_client_game_t* game = rc_client_get_game_info(client);
        if (game && game->id != 0) {
            g_game = game->title ? game->title : "";
            g_state = "Jogo identificado";
            g_lastEvent = g_game.empty() ? "Jogo identificado" : std::string("Conjunto carregado: ") + g_game;
        } else {
            g_game.clear();
            g_state = "Jogo não reconhecido";
            g_lastEvent = g_state;
        }
    } else {
        g_game.clear();
        g_state = error ? std::string("Jogo não reconhecido: ") + error : "Jogo não reconhecido";
        g_lastEvent = g_state;
    }
}

void identifyLoadedGame() {
    if (!g_client || !rc_client_get_user_info(g_client) || g_consoleId == RC_CONSOLE_UNKNOWN) return;
    if (g_gamePath.empty() && g_gameData.empty()) return;
    rc_client_begin_identify_and_load_game(g_client, g_consoleId,
        g_gamePath.empty() ? nullptr : g_gamePath.c_str(),
        g_gameData.empty() ? nullptr : g_gameData.data(), g_gameData.size(), gameLoadCallback, nullptr);
    g_state = "Identificando jogo";
}

std::string cleanField(const char* value) {
    std::string text = value ? value : "";
    std::replace(text.begin(), text.end(), '\n', ' ');
    std::replace(text.begin(), text.end(), '\r', ' ');
    std::replace(text.begin(), text.end(), '|', '/');
    return text;
}
}

namespace libretrodroid {
void retroAchievementsGameLoaded(uint32_t consoleId, const std::string& path, const uint8_t* data, size_t size) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (g_client && rc_client_is_game_loaded(g_client)) rc_client_unload_game(g_client);
    g_consoleId = consoleId;
    g_hasFrame = false;
    g_gamePath = path;
    g_gameData.clear();
    if (data && size) g_gameData.assign(data, data + size);
    g_game.clear();
    if (g_client && rc_client_get_user_info(g_client)) identifyLoadedGame();
}

void retroAchievementsDoFrame() {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (g_client && rc_client_is_game_loaded(g_client)) rc_client_do_frame(g_client);
    g_lastFrameTime = std::chrono::steady_clock::now();
    g_hasFrame = true;
}

void retroAchievementsShutdown() {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    {
        std::lock_guard<std::mutex> requests(g_requestMutex);
        for (auto& item : g_pending) item.second.active = false;
    }
    if (g_client) {
        rc_client_destroy(g_client);
        g_client = nullptr;
    }
    g_state = "Desconectado";
    g_user.clear();
    g_token.clear();
    g_game.clear();
    g_gameData.clear();
    g_gamePath.clear();
    g_consoleId = RC_CONSOLE_UNKNOWN;
    g_hasFrame = false;
}
}

extern "C" JNIEXPORT void JNICALL
Java_com_swordfish_libretrodroid_LibretroDroid_raLogin(JNIEnv* env, jclass, jstring username, jstring credential, jboolean useToken) {
    const char* user = env->GetStringUTFChars(username, nullptr);
    const char* secret = env->GetStringUTFChars(credential, nullptr);
    {
        std::lock_guard<std::recursive_mutex> lock(g_mutex);
        ensureClient(env);
        if (g_client && user && secret) {
            g_state = "Conectando";
            if (useToken) rc_client_begin_login_with_token(g_client, user, secret, loginCallback, nullptr);
            else rc_client_begin_login_with_password(g_client, user, secret, loginCallback, nullptr);
        }
    }
    if (username && user) env->ReleaseStringUTFChars(username, user);
    if (credential && secret) env->ReleaseStringUTFChars(credential, secret);
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_swordfish_libretrodroid_LibretroDroid_raGetStatus(JNIEnv* env, jclass) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (g_client && (!g_hasFrame || std::chrono::steady_clock::now() - g_lastFrameTime > std::chrono::milliseconds(500)))
        rc_client_idle(g_client);
    std::string gameTitle;
    uint32_t unlocked = 0, total = 0;
    if (g_client) {
        const rc_client_game_t* game = rc_client_get_game_info(g_client);
        if (game) gameTitle = cleanField(game->title);
        if (rc_client_is_game_loaded(g_client)) {
            rc_client_achievement_list_t* list = rc_client_create_achievement_list(g_client, RC_CLIENT_ACHIEVEMENT_CATEGORY_CORE, RC_CLIENT_ACHIEVEMENT_LIST_GROUPING_LOCK_STATE);
            if (list) {
                for (uint32_t i = 0; i < list->num_buckets; ++i) {
                    const auto& bucket = list->buckets[i];
                    total += bucket.num_achievements;
                    if (bucket.bucket_type == RC_CLIENT_ACHIEVEMENT_BUCKET_UNLOCKED) unlocked += bucket.num_achievements;
                }
                rc_client_destroy_achievement_list(list);
            }
        }
    }
    std::string output = g_state + "\n" + g_user + "\n" + g_token + "\n" + gameTitle + "\n" +
        std::to_string(unlocked) + "\n" + std::to_string(total) + "\n" + g_lastEvent;
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_swordfish_libretrodroid_LibretroDroid_raGetAchievements(JNIEnv* env, jclass) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    std::string output;
    if (!g_client || !rc_client_is_game_loaded(g_client)) return env->NewStringUTF("");
    rc_client_achievement_list_t* list = rc_client_create_achievement_list(g_client, RC_CLIENT_ACHIEVEMENT_CATEGORY_CORE, RC_CLIENT_ACHIEVEMENT_LIST_GROUPING_LOCK_STATE);
    if (!list) return env->NewStringUTF("");
    for (uint32_t i = 0; i < list->num_buckets; ++i) {
        const auto& bucket = list->buckets[i];
        for (uint32_t j = 0; j < bucket.num_achievements; ++j) {
            const auto* achievement = bucket.achievements[j];
            if (!achievement) continue;
            if (!output.empty()) output += '\n';
            output += cleanField(achievement->title) + " | " + cleanField(achievement->description) + " | " +
                std::to_string(achievement->points) + " pts | " +
                (achievement->unlocked ? "Desbloqueada" : "Bloqueada");
        }
    }
    rc_client_destroy_achievement_list(list);
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_swordfish_libretrodroid_LibretroDroid_raLogout(JNIEnv*, jclass) {
    std::lock_guard<std::recursive_mutex> lock(g_mutex);
    if (g_client) rc_client_logout(g_client);
    g_user.clear(); g_token.clear(); g_state = "Desconectado"; g_lastEvent.clear();
}

extern "C" JNIEXPORT void JNICALL
Java_com_swordfish_libretrodroid_LibretroDroid_completeRetroAchievementsRequest(JNIEnv* env, jclass, jlong handle, jbyteArray body, jint status) {
    PendingRequest pending;
    {
        std::lock_guard<std::mutex> lock(g_requestMutex);
        auto it = g_pending.find(handle);
        if (it == g_pending.end()) return;
        pending = it->second;
        g_pending.erase(it);
    }
    if (!pending.active || !pending.callback) return;
    jsize length = body ? env->GetArrayLength(body) : 0;
    std::vector<char> response(static_cast<size_t>(length) + 1, 0);
    if (body && length) env->GetByteArrayRegion(body, 0, length, reinterpret_cast<jbyte*>(response.data()));
    rc_api_server_response_t serverResponse{};
    serverResponse.body = response.data();
    serverResponse.body_length = static_cast<size_t>(length);
    serverResponse.http_status_code = status;
    pending.callback(&serverResponse, pending.callbackData);
}
