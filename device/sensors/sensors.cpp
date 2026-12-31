/*
 * Clean-room open-source Sensor HAL (API 1.3) for Samsung Galaxy Note 10.1 2014 (SM-P601 / lt033g)
 * SoC: Exynos 5420 (universal5420)
 * Live-verified on SM-P601 hardware (2026-12-29):
 *   - BMA255 Accelerometer: REL_X/Y/Z, identity axis, 9.80665/1024 m/s^2/LSB (raw 11,6,1055 -> 0.11,0.06,10.10)
 *   - BMG160 Gyroscope:     REL_RX/RY/RZ (REL_X/Y are kernel timestamps), 16.4 LSB/(deg/s) -> rad/s
 *   - AK8963C Magnetometer: REL_X/Y/Z, 16-bit 0.15 uT/LSB + Fuse ROM /sys/class/sensors/magnetic_sensor/asa
 *                           + open-source hard-iron min/max bias tracker (replaces proprietary libak8963c.so)
 *   - CM3323 Light Sensor:  REL_MISC (Clear/W lux channel, ON_CHANGE, ignores REL_X/Y timestamps)
 *   - SX9500 Grip Sensor:   REL_MISC, type 65560 (Samsung grip), ON_CHANGE
 *
 * License: Apache-2.0
 */

#define LOG_TAG "SensorsUniversal5420"

#include <dirent.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <math.h>
#include <poll.h>
#include <pthread.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/stat.h>
#include <time.h>
#include <unistd.h>

#include <hardware/hardware.h>
#include <hardware/sensors.h>
#include <cutils/log.h>

#ifndef GRAVITY_EARTH
#define GRAVITY_EARTH 9.80665f
#endif

#ifndef SENSOR_TYPE_SAMSUNG_GRIP
#define SENSOR_TYPE_SAMSUNG_GRIP 65560
#endif

enum {
    ID_ACCEL = 0,
    ID_GYRO  = 1,
    ID_MAG   = 2,
    ID_LIGHT = 4,
    ID_MAG_U = 5,
    ID_GRIP  = 6,
    NUM_SENSOR_SLOTS = 7
};

static constexpr int NUM_SENSORS = 6;

static constexpr float ACCEL_SCALE = GRAVITY_EARTH / 1024.0f;
static constexpr float GYRO_SCALE  = (1.0f / 16.4f) * (static_cast<float>(M_PI) / 180.0f);
static constexpr float MAG_SCALE   = 0.15f;
static constexpr float LIGHT_SCALE = 1.0f;

static const struct sensor_t kSensorList[NUM_SENSORS] = {
    {
        .name       = "BMI055 Accelerometer Sensor (OpenHAL)",
        .vendor     = "Bosch Sensortec",
        .version    = 1,
        .handle     = ID_ACCEL,
        .type       = SENSOR_TYPE_ACCELEROMETER,
        .maxRange   = 2.0f * GRAVITY_EARTH,
        .resolution = ACCEL_SCALE,
        .power      = 0.13f,
        .minDelay   = 10000,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = SENSOR_STRING_TYPE_ACCELEROMETER,
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_CONTINUOUS_MODE,
        .reserved   = {},
    },
    {
        .name       = "BMI055 Gyroscope Sensor (OpenHAL)",
        .vendor     = "Bosch Sensortec",
        .version    = 1,
        .handle     = ID_GYRO,
        .type       = SENSOR_TYPE_GYROSCOPE,
        .maxRange   = 2000.0f * (static_cast<float>(M_PI) / 180.0f),
        .resolution = GYRO_SCALE,
        .power      = 5.0f,
        .minDelay   = 5000,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = SENSOR_STRING_TYPE_GYROSCOPE,
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_CONTINUOUS_MODE,
        .reserved   = {},
    },
    {
        .name       = "AK8963C Magnetic field Sensor (OpenHAL)",
        .vendor     = "Asahi Kasei Microdevices",
        .version    = 1,
        .handle     = ID_MAG,
        .type       = SENSOR_TYPE_MAGNETIC_FIELD,
        .maxRange   = 4912.0f,
        .resolution = MAG_SCALE,
        .power      = 0.28f,
        .minDelay   = 10000,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = SENSOR_STRING_TYPE_MAGNETIC_FIELD,
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_CONTINUOUS_MODE,
        .reserved   = {},
    },
    {
        .name       = "CM3323 Light Sensor (OpenHAL)",
        .vendor     = "Capella Microsystems, Inc.",
        .version    = 1,
        .handle     = ID_LIGHT,
        .type       = SENSOR_TYPE_LIGHT,
        .maxRange   = 60000.0f,
        .resolution = 1.0f,
        .power      = 0.75f,
        .minDelay   = 10000,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = SENSOR_STRING_TYPE_LIGHT,
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_ON_CHANGE_MODE,
        .reserved   = {},
    },
    {
        .name       = "AK8963C Uncalibrated Magnetic field Sensor (OpenHAL)",
        .vendor     = "Asahi Kasei Microdevices",
        .version    = 1,
        .handle     = ID_MAG_U,
        .type       = SENSOR_TYPE_MAGNETIC_FIELD_UNCALIBRATED,
        .maxRange   = 4912.0f,
        .resolution = MAG_SCALE,
        .power      = 0.28f,
        .minDelay   = 10000,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = SENSOR_STRING_TYPE_MAGNETIC_FIELD_UNCALIBRATED,
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_CONTINUOUS_MODE,
        .reserved   = {},
    },
    {
        .name       = "SX9500 Grip Sensor (OpenHAL)",
        .vendor     = "SEMTECH",
        .version    = 1,
        .handle     = ID_GRIP,
        .type       = SENSOR_TYPE_SAMSUNG_GRIP,
        .maxRange   = 5.0f,
        .resolution = 5.0f,
        .power      = 0.20f,
        .minDelay   = 0,
        .fifoReservedEventCount = 0,
        .fifoMaxEventCount      = 0,
        .stringType = "",
        .requiredPermission = "",
        .maxDelay   = 200000,
        .flags      = SENSOR_FLAG_ON_CHANGE_MODE,
        .reserved   = {},
    },
};

static int64_t nowBoottimeNs() {
    struct timespec ts;
    clock_gettime(CLOCK_BOOTTIME, &ts);
    return static_cast<int64_t>(ts.tv_sec) * 1000000000LL + ts.tv_nsec;
}

static int writeSysfsInt64(const char* path, int64_t value) {
    if (!path || path[0] == '\0') return -ENOENT;
    int fd = open(path, O_WRONLY);
    if (fd < 0) return -errno;
    char buf[32];
    int len = snprintf(buf, sizeof(buf), "%lld\n", static_cast<long long>(value));
    ssize_t written = write(fd, buf, len);
    int err = (written < 0) ? -errno : 0;
    close(fd);
    return err;
}

static void loadAk8963Asa(float asaMul[3]) {
    asaMul[0] = asaMul[1] = asaMul[2] = 1.0f;
    int fd = open("/sys/class/sensors/magnetic_sensor/asa", O_RDONLY);
    if (fd < 0) return;
    char buf[64] = {};
    ssize_t n = read(fd, buf, sizeof(buf) - 1);
    close(fd);
    if (n <= 0) return;
    int a = 128, b = 128, c = 128;
    if (sscanf(buf, "%d,%d,%d", &a, &b, &c) == 3) {
        asaMul[0] = ((static_cast<float>(a) - 128.0f) * 0.5f) / 128.0f + 1.0f;
        asaMul[1] = ((static_cast<float>(b) - 128.0f) * 0.5f) / 128.0f + 1.0f;
        asaMul[2] = ((static_cast<float>(c) - 128.0f) * 0.5f) / 128.0f + 1.0f;
        ALOGI("AK8963C Fuse ROM ASA=%d,%d,%d -> mul=%.4f,%.4f,%.4f",
              a, b, c, asaMul[0], asaMul[1], asaMul[2]);
    }
}

struct HardIronCal {
    bool initialized = false;
    float minV[3] = {0.0f, 0.0f, 0.0f};
    float maxV[3] = {0.0f, 0.0f, 0.0f};
    float bias[3] = {0.0f, 0.0f, 0.0f};
    int8_t status = SENSOR_STATUS_UNRELIABLE;

    void update(const float raw[3]) {
        if (!initialized) {
            for (int i = 0; i < 3; ++i) {
                minV[i] = maxV[i] = raw[i];
                bias[i] = 0.0f;
            }
            initialized = true;
            return;
        }
        bool spanOk = true;
        for (int i = 0; i < 3; ++i) {
            if (raw[i] < minV[i]) minV[i] = raw[i];
            if (raw[i] > maxV[i]) maxV[i] = raw[i];
            float span = maxV[i] - minV[i];
            if (span >= 20.0f) {
                bias[i] = 0.5f * (minV[i] + maxV[i]);
            } else {
                spanOk = false;
            }
        }
        status = spanOk ? SENSOR_STATUS_ACCURACY_MEDIUM : SENSOR_STATUS_ACCURACY_LOW;
    }
};

enum {
    CH_ACCEL = 0,
    CH_GYRO  = 1,
    CH_MAG   = 2,
    CH_LIGHT = 3,
    CH_GRIP  = 4,
    NUM_CHANNELS
};

static const char* kChannelNames[NUM_CHANNELS] = {
    "accelerometer_sensor",
    "gyro_sensor",
    "magnetic_sensor",
    "light_sensor",
    "grip_sensor",
};

struct ChannelState {
    int fd = -1;
    char enablePath[256] = {};
    char delayPath[256]  = {};
    int32_t raw[3] = {0, 0, 0};
    int32_t rawScalar = 0;
    bool dirty = false;
};

static constexpr int FLUSH_QUEUE_CAP = 32;

struct SensorsContext {
    struct sensors_poll_device_1 device;
    pthread_mutex_t lock;
    ChannelState ch[NUM_CHANNELS];
    bool enabled[NUM_SENSOR_SLOTS];
    int64_t delayNs[NUM_SENSOR_SLOTS];
    float magAsaMul[3];
    HardIronCal magCal;

    int wakePipe[2];
    int flushQueue[FLUSH_QUEUE_CAP];
    int flushHead;
    int flushTail;
};

static const struct sensor_t* findSensorMeta(int handle) {
    for (int i = 0; i < NUM_SENSORS; ++i) {
        if (kSensorList[i].handle == handle) return &kSensorList[i];
    }
    return nullptr;
}

static int handleToChannel(int handle) {
    switch (handle) {
        case ID_ACCEL: return CH_ACCEL;
        case ID_GYRO:  return CH_GYRO;
        case ID_MAG:
        case ID_MAG_U: return CH_MAG;
        case ID_LIGHT: return CH_LIGHT;
        case ID_GRIP:  return CH_GRIP;
        default:       return -1;
    }
}

static void discoverChannels(SensorsContext* ctx) {
    DIR* dir = opendir("/dev/input");
    if (!dir) return;

    struct dirent* ent;
    while ((ent = readdir(dir)) != nullptr) {
        if (strncmp(ent->d_name, "event", 5) != 0) continue;
        char devPath[300];
        snprintf(devPath, sizeof(devPath), "/dev/input/%s", ent->d_name);

        int fd = open(devPath, O_RDONLY | O_NONBLOCK);
        if (fd < 0) continue;

        char name[128] = {};
        if (ioctl(fd, EVIOCGNAME(sizeof(name) - 1), name) < 0) {
            close(fd);
            continue;
        }

        int matched = -1;
        for (int c = 0; c < NUM_CHANNELS; ++c) {
            if (strcmp(name, kChannelNames[c]) == 0) {
                matched = c;
                break;
            }
        }

        if (matched >= 0 && ctx->ch[matched].fd < 0) {
            ctx->ch[matched].fd = fd;
            snprintf(ctx->ch[matched].enablePath, sizeof(ctx->ch[matched].enablePath),
                     "/sys/class/sensor_event/symlink/%s/enable", kChannelNames[matched]);
            snprintf(ctx->ch[matched].delayPath, sizeof(ctx->ch[matched].delayPath),
                     "/sys/class/sensor_event/symlink/%s/poll_delay", kChannelNames[matched]);
            ALOGI("Bound %s -> %s", kChannelNames[matched], devPath);
        } else {
            close(fd);
        }
    }
    closedir(dir);
}

static int halActivate(struct sensors_poll_device_t* dev, int handle, int en) {
    if (!findSensorMeta(handle)) return -EINVAL;
    auto* ctx = reinterpret_cast<SensorsContext*>(dev);
    int c = handleToChannel(handle);

    pthread_mutex_lock(&ctx->lock);
    ctx->enabled[handle] = (en != 0);

    bool channelActive = ctx->enabled[handle];
    if (c == CH_MAG) {
        channelActive = ctx->enabled[ID_MAG] || ctx->enabled[ID_MAG_U];
    }

    int err = 0;
    if (ctx->ch[c].enablePath[0] != '\0') {
        err = writeSysfsInt64(ctx->ch[c].enablePath, channelActive ? 1 : 0);
        if (err == -ENOENT) err = 0;
    }
    pthread_mutex_unlock(&ctx->lock);
    return err;
}

static int halSetDelay(struct sensors_poll_device_t* dev, int handle, int64_t ns) {
    const struct sensor_t* meta = findSensorMeta(handle);
    if (!meta) return -EINVAL;
    auto* ctx = reinterpret_cast<SensorsContext*>(dev);
    int c = handleToChannel(handle);

    int64_t minNs = static_cast<int64_t>(meta->minDelay) * 1000LL;
    int64_t maxNs = static_cast<int64_t>(meta->maxDelay) * 1000LL;
    if (minNs > 0 && ns < minNs) ns = minNs;
    if (maxNs > 0 && ns > maxNs) ns = maxNs;

    pthread_mutex_lock(&ctx->lock);
    ctx->delayNs[handle] = ns;
    int64_t targetNs = ns;
    if (c == CH_MAG && ctx->enabled[ID_MAG] && ctx->enabled[ID_MAG_U]) {
        targetNs = (ctx->delayNs[ID_MAG] < ctx->delayNs[ID_MAG_U])
                       ? ctx->delayNs[ID_MAG]
                       : ctx->delayNs[ID_MAG_U];
    }

    int err = 0;
    if (ctx->ch[c].delayPath[0] != '\0' && targetNs > 0) {
        err = writeSysfsInt64(ctx->ch[c].delayPath, targetNs);
        if (err == -ENOENT) err = 0;
    }
    pthread_mutex_unlock(&ctx->lock);
    return err;
}

static int halBatch(struct sensors_poll_device_1* dev, int handle, int /*flags*/,
                    int64_t sampling_period_ns, int64_t /*max_report_latency_ns*/) {
    return halSetDelay(reinterpret_cast<struct sensors_poll_device_t*>(dev),
                       handle, sampling_period_ns);
}

static int halFlush(struct sensors_poll_device_1* dev, int handle) {
    if (!findSensorMeta(handle)) return -EINVAL;
    auto* ctx = reinterpret_cast<SensorsContext*>(dev);

    pthread_mutex_lock(&ctx->lock);
    if (!ctx->enabled[handle]) {
        pthread_mutex_unlock(&ctx->lock);
        return -EINVAL;
    }
    int nextTail = (ctx->flushTail + 1) % FLUSH_QUEUE_CAP;
    if (nextTail != ctx->flushHead) {
        ctx->flushQueue[ctx->flushTail] = handle;
        ctx->flushTail = nextTail;
        uint8_t byte = 1;
        if (ctx->wakePipe[1] >= 0) {
            ssize_t ignored = write(ctx->wakePipe[1], &byte, 1);
            (void)ignored;
        }
    }
    pthread_mutex_unlock(&ctx->lock);
    return 0;
}

static int drainFlushQueue(SensorsContext* ctx, sensors_event_t* data, int count) {
    int emitted = 0;
    pthread_mutex_lock(&ctx->lock);
    while (emitted < count && ctx->flushHead != ctx->flushTail) {
        int handle = ctx->flushQueue[ctx->flushHead];
        ctx->flushHead = (ctx->flushHead + 1) % FLUSH_QUEUE_CAP;

        sensors_event_t& ev = data[emitted++];
        memset(&ev, 0, sizeof(ev));
        ev.version = META_DATA_VERSION;
        ev.type = SENSOR_TYPE_META_DATA;
        ev.sensor = 0;
        ev.timestamp = nowBoottimeNs();
        ev.meta_data.what = META_DATA_FLUSH_COMPLETE;
        ev.meta_data.sensor = handle;
    }
    pthread_mutex_unlock(&ctx->lock);
    return emitted;
}

static int emitChannelReport(SensorsContext* ctx, int c, sensors_event_t* data, int maxCount) {
    if (maxCount <= 0) return 0;
    int emitted = 0;
    int64_t ts = nowBoottimeNs();

    if (c == CH_ACCEL && ctx->enabled[ID_ACCEL]) {
        sensors_event_t& ev = data[emitted++];
        memset(&ev, 0, sizeof(ev));
        ev.version = sizeof(sensors_event_t);
        ev.sensor = ID_ACCEL;
        ev.type = SENSOR_TYPE_ACCELEROMETER;
        ev.timestamp = ts;
        ev.acceleration.status = SENSOR_STATUS_ACCURACY_HIGH;
        for (int i = 0; i < 3; ++i) {
            ev.acceleration.v[i] = static_cast<float>(ctx->ch[c].raw[i]) * ACCEL_SCALE;
        }
    } else if (c == CH_GYRO && ctx->enabled[ID_GYRO]) {
        sensors_event_t& ev = data[emitted++];
        memset(&ev, 0, sizeof(ev));
        ev.version = sizeof(sensors_event_t);
        ev.sensor = ID_GYRO;
        ev.type = SENSOR_TYPE_GYROSCOPE;
        ev.timestamp = ts;
        ev.gyro.status = SENSOR_STATUS_ACCURACY_HIGH;
        for (int i = 0; i < 3; ++i) {
            ev.gyro.v[i] = static_cast<float>(ctx->ch[c].raw[i]) * GYRO_SCALE;
        }
    } else if (c == CH_MAG) {
        float uT[3];
        for (int i = 0; i < 3; ++i) {
            uT[i] = static_cast<float>(ctx->ch[c].raw[i]) * MAG_SCALE * ctx->magAsaMul[i];
        }
        ctx->magCal.update(uT);

        if (ctx->enabled[ID_MAG] && emitted < maxCount) {
            sensors_event_t& ev = data[emitted++];
            memset(&ev, 0, sizeof(ev));
            ev.version = sizeof(sensors_event_t);
            ev.sensor = ID_MAG;
            ev.type = SENSOR_TYPE_MAGNETIC_FIELD;
            ev.timestamp = ts;
            ev.magnetic.status = ctx->magCal.status;
            for (int i = 0; i < 3; ++i) {
                ev.magnetic.v[i] = uT[i] - ctx->magCal.bias[i];
            }
        }
        if (ctx->enabled[ID_MAG_U] && emitted < maxCount) {
            sensors_event_t& ev = data[emitted++];
            memset(&ev, 0, sizeof(ev));
            ev.version = sizeof(sensors_event_t);
            ev.sensor = ID_MAG_U;
            ev.type = SENSOR_TYPE_MAGNETIC_FIELD_UNCALIBRATED;
            ev.timestamp = ts;
            for (int i = 0; i < 3; ++i) {
                ev.uncalibrated_magnetic.uncalib[i] = uT[i];
                ev.uncalibrated_magnetic.bias[i] = ctx->magCal.bias[i];
            }
        }
    } else if (c == CH_LIGHT && ctx->enabled[ID_LIGHT]) {
        sensors_event_t& ev = data[emitted++];
        memset(&ev, 0, sizeof(ev));
        ev.version = sizeof(sensors_event_t);
        ev.sensor = ID_LIGHT;
        ev.type = SENSOR_TYPE_LIGHT;
        ev.timestamp = ts;
        ev.light = static_cast<float>(ctx->ch[c].rawScalar) * LIGHT_SCALE;
    } else if (c == CH_GRIP && ctx->enabled[ID_GRIP]) {
        sensors_event_t& ev = data[emitted++];
        memset(&ev, 0, sizeof(ev));
        ev.version = sizeof(sensors_event_t);
        ev.sensor = ID_GRIP;
        ev.type = SENSOR_TYPE_SAMSUNG_GRIP;
        ev.timestamp = ts;
        ev.distance = (ctx->ch[c].rawScalar != 0) ? 0.0f : 5.0f;
    }
    return emitted;
}

static void handleInputEvent(ChannelState& ch, int c, const struct input_event& ie) {
    if (ie.type != EV_REL) return;
    if (c == CH_ACCEL || c == CH_MAG) {
        if (ie.code == REL_X)      { ch.raw[0] = ie.value; ch.dirty = true; }
        else if (ie.code == REL_Y) { ch.raw[1] = ie.value; ch.dirty = true; }
        else if (ie.code == REL_Z) { ch.raw[2] = ie.value; ch.dirty = true; }
    } else if (c == CH_GYRO) {
        if (ie.code == REL_RX)      { ch.raw[0] = ie.value; ch.dirty = true; }
        else if (ie.code == REL_RY) { ch.raw[1] = ie.value; ch.dirty = true; }
        else if (ie.code == REL_RZ) { ch.raw[2] = ie.value; ch.dirty = true; }
    } else if (c == CH_LIGHT || c == CH_GRIP) {
        if (ie.code == REL_MISC) { ch.rawScalar = ie.value; ch.dirty = true; }
    }
}

static int halPoll(struct sensors_poll_device_t* dev, sensors_event_t* data, int count) {
    if (count <= 0) return -EINVAL;
    auto* ctx = reinterpret_cast<SensorsContext*>(dev);

    int emitted = drainFlushQueue(ctx, data, count);
    if (emitted > 0) return emitted;

    struct pollfd pfds[NUM_CHANNELS + 1];
    int pfdToChan[NUM_CHANNELS + 1];
    int nfds = 0;

    if (ctx->wakePipe[0] >= 0) {
        pfds[nfds].fd = ctx->wakePipe[0];
        pfds[nfds].events = POLLIN;
        pfds[nfds].revents = 0;
        pfdToChan[nfds] = -1;
        nfds++;
    }
    for (int c = 0; c < NUM_CHANNELS; ++c) {
        if (ctx->ch[c].fd >= 0) {
            pfds[nfds].fd = ctx->ch[c].fd;
            pfds[nfds].events = POLLIN;
            pfds[nfds].revents = 0;
            pfdToChan[nfds] = c;
            nfds++;
        }
    }

    while (emitted == 0) {
        int ret = poll(pfds, nfds, -1);
        if (ret < 0) {
            if (errno == EINTR) continue;
            return -errno;
        }

        for (int i = 0; i < nfds && emitted < count; ++i) {
            if (!(pfds[i].revents & POLLIN)) continue;
            int c = pfdToChan[i];
            if (c == -1) {
                uint8_t drain[16];
                ssize_t ignored = read(ctx->wakePipe[0], drain, sizeof(drain));
                (void)ignored;
                emitted += drainFlushQueue(ctx, data + emitted, count - emitted);
                continue;
            }

            struct input_event ie;
            while (emitted < count && read(ctx->ch[c].fd, &ie, sizeof(ie)) == sizeof(ie)) {
                if (ie.type == EV_REL) {
                    handleInputEvent(ctx->ch[c], c, ie);
                } else if (ie.type == EV_SYN && ie.code == SYN_REPORT && ctx->ch[c].dirty) {
                    ctx->ch[c].dirty = false;
                    emitted += emitChannelReport(ctx, c, data + emitted, count - emitted);
                }
            }
        }
    }
    return emitted;
}

static int halClose(struct hw_device_t* dev) {
    auto* ctx = reinterpret_cast<SensorsContext*>(dev);
    if (!ctx) return 0;
    for (int c = 0; c < NUM_CHANNELS; ++c) {
        if (ctx->ch[c].fd >= 0) close(ctx->ch[c].fd);
    }
    if (ctx->wakePipe[0] >= 0) close(ctx->wakePipe[0]);
    if (ctx->wakePipe[1] >= 0) close(ctx->wakePipe[1]);
    pthread_mutex_destroy(&ctx->lock);
    delete ctx;
    return 0;
}

static int getSensorsList(struct sensors_module_t* /*module*/,
                          struct sensor_t const** list) {
    *list = kSensorList;
    return NUM_SENSORS;
}

static int openSensors(const struct hw_module_t* module, const char* /*id*/,
                       struct hw_device_t** device) {
    auto* ctx = new SensorsContext();
    memset(&ctx->device, 0, sizeof(ctx->device));
    pthread_mutex_init(&ctx->lock, nullptr);
    for (int i = 0; i < NUM_SENSOR_SLOTS; ++i) {
        ctx->enabled[i] = false;
        ctx->delayNs[i] = 200000000LL;
    }
    loadAk8963Asa(ctx->magAsaMul);
    ctx->flushHead = ctx->flushTail = 0;
    ctx->wakePipe[0] = ctx->wakePipe[1] = -1;
    if (pipe(ctx->wakePipe) == 0) {
        fcntl(ctx->wakePipe[0], F_SETFL, O_NONBLOCK);
        fcntl(ctx->wakePipe[1], F_SETFL, O_NONBLOCK);
    }

    discoverChannels(ctx);

    ctx->device.common.tag     = HARDWARE_DEVICE_TAG;
    ctx->device.common.version = SENSORS_DEVICE_API_VERSION_1_3;
    ctx->device.common.module  = const_cast<hw_module_t*>(module);
    ctx->device.common.close   = halClose;
    ctx->device.activate       = halActivate;
    ctx->device.setDelay       = halSetDelay;
    ctx->device.poll           = halPoll;
    ctx->device.batch          = halBatch;
    ctx->device.flush          = halFlush;

    *device = &ctx->device.common;
    return 0;
}

static struct hw_module_methods_t kSensorsModuleMethods = {
    .open = openSensors,
};

struct sensors_module_t HAL_MODULE_INFO_SYM = {
    .common = {
        .tag                = HARDWARE_MODULE_TAG,
        .module_api_version = SENSORS_MODULE_API_VERSION_0_1,
        .hal_api_version    = HARDWARE_HAL_API_VERSION,
        .id                 = SENSORS_HARDWARE_MODULE_ID,
        .name               = "Exynos 5420 Open-Source Sensor HAL (SM-P601)",
        .author             = "ShEV / OpenHAL Project",
        .methods            = &kSensorsModuleMethods,
        .dso                = nullptr,
        .reserved           = {},
    },
    .get_sensors_list = getSensorsList,
    .set_operation_mode = nullptr,
};
