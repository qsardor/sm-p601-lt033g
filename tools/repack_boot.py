import struct, hashlib
from pathlib import Path

orig_path = Path("/mnt/d/Projects/Android/SM-P601/backups/BOOT_aicp_2018.img")
zimg_path = Path("/root/sm_p601_work/kernel_samsung_lt033g/out/arch/arm/boot/zImage")
out_dir = Path("/mnt/d/Projects/Android/SM-P601/out")
out_dir.mkdir(parents=True, exist_ok=True)
out_path = out_dir / "BOOT_modern_20261219.img"

orig = orig_path.read_bytes()
magic, ksz, kaddr, rsz, raddr, ssz, saddr, tags, pgsz, dt_sz, unused = struct.unpack("<8s10I", orig[:48])
assert magic == b"ANDROID!", f"Bad magic: {magic}"

def align(n, p):
    return ((n + p - 1) // p) * p

# Extract exact original ramdisk
k_off = pgsz
r_off = k_off + align(ksz, pgsz)
ramdisk = orig[r_off : r_off + rsz]
print(f"Orig kernel={ksz}, ramdisk={rsz}, ramdisk_magic={ramdisk[:4].hex()}")

zimg = zimg_path.read_bytes()
new_ksz = len(zimg)

# Build fresh Android boot.img v0 header preserving exact fields
hdr = bytearray(orig[:pgsz])
struct.pack_into("<I", hdr, 8, new_ksz)

# Recalculate Android boot.img SHA1 id (bytes 576..608)
sha = hashlib.sha1()
sha.update(zimg)
sha.update(struct.pack("<I", new_ksz))
sha.update(ramdisk)
sha.update(struct.pack("<I", rsz))
sha.update(b"")
sha.update(struct.pack("<I", ssz))
digest = sha.digest()
hdr[576:576+20] = digest
hdr[576+20:576+32] = b"\x00" * 12

# Assemble page-aligned image + SEANDROIDENFORCE trailer
out = bytearray()
out += hdr
out += zimg + b"\x00" * (align(new_ksz, pgsz) - new_ksz)
out += ramdisk + b"\x00" * (align(rsz, pgsz) - rsz)
out += b"SEANDROIDENFORCE"

total = len(out)
part_size = len(orig)
print(f"New zImage={new_ksz} | Total packed={total} bytes | Partition={part_size} bytes | Headroom={part_size - total} bytes")
assert total <= part_size, f"Image too large for BOOT partition ({total} > {part_size})!"

out_path.write_bytes(out)
print("WROTE:", out_path)
