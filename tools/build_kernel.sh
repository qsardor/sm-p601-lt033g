#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
TC="${CROSS_COMPILE:-/root/sm_p601_work/arm-eabi-4.9/bin/arm-linux-androidkernel-}"
JOBS="${JOBS:-$(nproc)}"

cd "$ROOT/kernel"
export ARCH=arm SUBARCH=arm CROSS_COMPILE="$TC"
mkdir -p out
make O=out lineageos_lt033g_defconfig
make O=out -j"$JOBS" zImage
stat -c "[+] Built zImage: %s bytes (%n)" out/arch/arm/boot/zImage
