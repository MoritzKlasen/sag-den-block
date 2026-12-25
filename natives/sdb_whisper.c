// Schlanke C-Schnittstelle zwischen der Mod (Java über JNA) und whisper.cpp.
// Nur einfache Typen (Zeiger, int, float, Text), damit sich Änderungen an den Strukturen von whisper.cpp
// nicht auf die Java-Seite auswirken. Alle Texte sind UTF-8.
#include <stdio.h>
#include <string.h>
#include <stdlib.h>

#include "whisper.h"
#include "ggml-backend.h"

#if defined(_WIN32)
#define SDB_API __declspec(dllexport)
#else
#define SDB_API __attribute__((visibility("default")))
#endif

static int g_quiet = 1;

static void sdb_log(enum ggml_log_level level, const char * text, void * user) {
    (void) user;
    if (g_quiet && level != GGML_LOG_LEVEL_ERROR) return;
    fputs(text, stderr);
}

/** Protokoll von whisper.cpp und ggml: 1 = nur Fehler, 0 = alles. */
SDB_API void sdb_set_quiet(int quiet) {
    g_quiet = quiet;
    whisper_log_set(sdb_log, NULL);
    ggml_log_set(sdb_log, NULL);
}

/** Lädt die Rechen-Backends (ggml-cpu-*, ggml-vulkan, ggml-metal …) aus dir. Gibt die Zahl der Geräte zurück. */
SDB_API int sdb_load_backends(const char * dir) {
    ggml_backend_load_all_from_path(dir);
    return (int) ggml_backend_dev_count();
}

SDB_API int sdb_device_count(void) {
    return (int) ggml_backend_dev_count();
}

/**
 * Angaben zu Gerät i als Text "typ|name|beschreibung|freier Speicher MB|Speicher MB".
 * typ: cpu, gpu, igpu, accel, andere. Rückgabe 0 bei Erfolg, -1 bei ungültigem Index.
 */
SDB_API int sdb_device_info(int i, char * out, int out_len) {
    if (i < 0 || (size_t) i >= ggml_backend_dev_count() || out_len <= 0) return -1;
    ggml_backend_dev_t dev = ggml_backend_dev_get((size_t) i);
    const char * type = "andere";
    switch (ggml_backend_dev_type(dev)) {
        case GGML_BACKEND_DEVICE_TYPE_CPU:   type = "cpu"; break;
        case GGML_BACKEND_DEVICE_TYPE_GPU:   type = "gpu"; break;
        case GGML_BACKEND_DEVICE_TYPE_IGPU:  type = "igpu"; break;
        case GGML_BACKEND_DEVICE_TYPE_ACCEL: type = "accel"; break;
        default: break;
    }
    size_t free_b = 0, total_b = 0;
    ggml_backend_dev_memory(dev, &free_b, &total_b);
    snprintf(out, (size_t) out_len, "%s|%s|%s|%zu|%zu", type, ggml_backend_dev_name(dev),
             ggml_backend_dev_description(dev), free_b / (1024 * 1024), total_b / (1024 * 1024));
    return 0;
}

SDB_API const char * sdb_system_info(void) {
    return whisper_print_system_info();
}

/**
 * Modell laden. use_gpu 0/1, gpu_device: Index unter den GPUs (eigene und eingebaute, in der Reihenfolge von
 * sdb_device_info), flash_attn 0/1. Gibt NULL zurück, wenn das Modell nicht geladen werden kann.
 */
SDB_API void * sdb_init(const char * model_path, int use_gpu, int gpu_device, int flash_attn) {
    struct whisper_context_params cp = whisper_context_default_params();
    cp.use_gpu = use_gpu != 0;
    cp.gpu_device = gpu_device;
    cp.flash_attn = flash_attn != 0;
    return whisper_init_from_file_with_params(model_path, cp);
}

SDB_API void sdb_free(void * ctx) {
    if (ctx) whisper_free((struct whisper_context *) ctx);
}

/**
 * Erkennt Sprache in pcm (16 kHz, mono, float -1..1). lang: "de", "en" oder "auto". prompt: Hinweistext oder NULL.
 * audio_ctx: Größe des Audio-Fensters für den Encoder in 20-ms-Schritten (1500 = volle 30 s, 0 = volle Größe). Kleiner
 * ist viel schneller, weil Whisper sonst immer 30 s rechnet, auch bei 1 s Sprache.
 * Schreibt den erkannten Text nach out (UTF-8, abgeschnitten auf out_len - 1 Byte) und die erkannte Sprache nach
 * lang_out (höchstens 7 Zeichen, darf NULL sein). no_speech_out (darf NULL sein): höchste Wahrscheinlichkeit für
 * „keine Sprache“ über alle Segmente. Rückgabe: Zahl der Segmente oder negativ bei Fehler.
 */
SDB_API int sdb_transcribe(void * ctx_, const float * pcm, int n_samples, const char * lang, const char * prompt,
                           int n_threads, int audio_ctx, char * out, int out_len, char * lang_out, float * no_speech_out) {
    struct whisper_context * ctx = (struct whisper_context *) ctx_;
    if (!ctx || !pcm || n_samples <= 0 || !out || out_len <= 0) return -1;
    out[0] = 0;

    struct whisper_full_params p = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    p.n_threads = n_threads > 0 ? n_threads : 4;
    p.language = (lang && lang[0]) ? lang : "auto";
    p.detect_language = 0;
    p.translate = 0;
    p.no_context = 1;          // jedes Stück für sich, sonst schleppen sich Fehler fort
    p.single_segment = 1;      // kurze Stücke, ein Segment reicht
    p.no_timestamps = 1;
    p.print_progress = 0;
    p.print_realtime = 0;
    p.print_special = 0;
    p.print_timestamps = 0;
    p.suppress_blank = 1;
    p.suppress_nst = 1;        // keine „[Musik]“-Marken
    p.temperature_inc = 0.0f;  // kein erneuter Versuch mit Zufall: schneller, für kurze Stücke gut genug
    p.initial_prompt = (prompt && prompt[0]) ? prompt : NULL;
    p.audio_ctx = audio_ctx > 0 && audio_ctx < 1500 ? audio_ctx : 0;
    // Mit kurzem Fenster neigt Whisper zu Wiederholungsschleifen: Textlänge an die Sprechdauer binden
    // (etwa 3 Wörter je Sekunde, gut 2 Token je Wort, dazu Puffer)
    if (p.audio_ctx > 0) p.max_tokens = (int) (n_samples / 16000.0f * 10.0f) + 10;

    if (whisper_full(ctx, p, pcm, n_samples) != 0) return -2;

    int n = whisper_full_n_segments(ctx);
    size_t used = 0;
    float max_ns = 0.0f;
    for (int i = 0; i < n; i++) {
        const char * t = whisper_full_get_segment_text(ctx, i);
        size_t len = strlen(t);
        if (used + len + 1 > (size_t) out_len) len = (size_t) out_len - used - 1;
        memcpy(out + used, t, len);
        used += len;
        out[used] = 0;
        float ns = whisper_full_get_segment_no_speech_prob(ctx, i);
        if (ns > max_ns) max_ns = ns;
        if (used + 1 >= (size_t) out_len) break;
    }
    if (no_speech_out) *no_speech_out = max_ns;
    if (lang_out) {
        const char * l = whisper_lang_str(whisper_full_lang_id(ctx));
        snprintf(lang_out, 8, "%s", l ? l : "");
    }
    return n;
}
