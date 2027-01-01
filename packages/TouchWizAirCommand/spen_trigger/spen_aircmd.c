/*
 * spen_aircmd - Zero-CPU native S-Pen Air Command hardware trigger for SM-P601 (lt033g)
 *
 * Watches the Wacom digitizer input device ("sec_e-pen") via blocking read()
 * and launches TouchWizAirCommand when:
 *   1. The S-Pen side button (BTN_STYLUS) is pressed while hovering (not touching screen)
 *   2. The S-Pen is detached from the tablet slot (SW_PEN_INSERTED: 1 -> 0)
 */
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <signal.h>
#include <stdint.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/ioctl.h>
#include <sys/stat.h>
#include <sys/types.h>
#include <time.h>
#include <unistd.h>

#ifndef SW_PEN_INSERTED
#define SW_PEN_INSERTED 0x13
#endif

#ifndef BTN_STYLUS
#define BTN_STYLUS 0x14b
#endif

#ifndef BTN_TOUCH
#define BTN_TOUCH 0x14a
#endif

#define DEBOUNCE_MS 600
#define TARGET_DEV_NAME "sec_e-pen"
#define AIR_CMD_COMPONENT "com.qsardor.aircommand/.AirCommandActivity"

static uint64_t now_ms(void) {
    struct timespec ts;
    clock_gettime(CLOCK_MONOTONIC, &ts);
    return (uint64_t)ts.tv_sec * 1000ULL + (uint64_t)(ts.tv_nsec / 1000000ULL);
}

static int find_spen_device(void) {
    char path[64];
    char name[128];
    for (int i = 0; i < 32; i++) {
        snprintf(path, sizeof(path), "/dev/input/event%d", i);
        int fd = open(path, O_RDONLY);
        if (fd < 0) continue;
        memset(name, 0, sizeof(name));
        if (ioctl(fd, EVIOCGNAME(sizeof(name) - 1), name) >= 0) {
            if (strcmp(name, TARGET_DEV_NAME) == 0) {
                return fd;
            }
        }
        close(fd);
    }
    return -1;
}

static void launch_air_command(void) {
    pid_t pid = fork();
    if (pid == 0) {
        int devnull = open("/dev/null", O_RDWR);
        if (devnull >= 0) {
            dup2(devnull, STDIN_FILENO);
            dup2(devnull, STDOUT_FILENO);
            dup2(devnull, STDERR_FILENO);
            if (devnull > 2) close(devnull);
        }
        execl("/system/bin/am", "am", "start",
              "-a", "android.intent.action.MAIN",
              "-n", AIR_CMD_COMPONENT,
              "--activity-single-top",
              (char *)NULL);
        _exit(127);
    }
}

int main(void) {
    /* Reap child am processes automatically (no zombies) */
    signal(SIGCHLD, SIG_IGN);

    uint64_t last_trigger = 0;

    for (;;) {
        int fd = find_spen_device();
        if (fd < 0) {
            sleep(2);
            continue;
        }

        int touching = 0;
        struct input_event ev;

        for (;;) {
            ssize_t n = read(fd, &ev, sizeof(ev));
            if (n < 0) {
                if (errno == EINTR) continue;
                break;
            }
            if (n != (ssize_t)sizeof(ev)) continue;

            if (ev.type == EV_KEY) {
                if (ev.code == BTN_TOUCH) {
                    touching = (ev.value != 0);
                } else if (ev.code == BTN_STYLUS && ev.value == 1 && !touching) {
                    uint64_t t = now_ms();
                    if (t - last_trigger >= DEBOUNCE_MS) {
                        last_trigger = t;
                        launch_air_command();
                    }
                }
            } else if (ev.type == EV_SW) {
                if (ev.code == SW_PEN_INSERTED && ev.value == 0) {
                    uint64_t t = now_ms();
                    if (t - last_trigger >= DEBOUNCE_MS) {
                        last_trigger = t;
                        launch_air_command();
                    }
                }
            }
        }

        close(fd);
        sleep(1);
    }
    return 0;
}
