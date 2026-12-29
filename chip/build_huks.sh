#!/bin/sh
# Runs inside the container (chip/build.sh): the key engine (HUKS) as software, in place of the vendor library that calls the secure world.
# Sources: OpenHarmony security_huks in build/chip/src (chip/fetch.sh). The root key and the attestation chain are Onemony's own (root_key.c).
cd /src; H=build/chip/src/security_huks; F=$H/frameworks/huks_standard/main; E=$H/services/huks_standard/huks_engine/main; O=/tmp/huks; mkdir -p $O; rm -f $O/*.o $O/*.err
CF="--target=aarch64-linux-ohos -march=armv8-a -mno-outline-atomics -O2 -fPIC -fno-stack-protector -fno-emulated-tls -ffunction-sections -fdata-sections -w -isystem /usr/include -DOPENSSL_SUPPRESS_DEPRECATED -DHKS_KEY_VERSION=3 -DL2_STANDARD -D_HARDWARE_ROOT_KEY_ -D_HUKS_LOG_ENABLE_ -DHKS_ENABLE_UPGRADE_KEY -DHKS_CHANGE_DERIVE_KEY_ALG_TO_HKDF -DHKS_SUPPORT_USER_AUTH_ACCESS_CONTROL -DHKS_CORE_ENABLE_HDI_DRIVER -DHKS_CONFIG_KEY_STORE_PATH=\"/data/service/el1/public/huks_service\""
INC="-Ichip/inc -Ibuild/chip/src/third_party_bounds_checking_function/include -Ibuild/chip/src/hiviewdfx_hilog/interfaces/native/innerkits/include"
for d in $(find $H/interfaces/inner_api $F $E $H/utils $H/services/huks_standard/huks_service/main/core $H/services/huks_standard/huks_service/main/hks_storage -name '*.h' -not -path '*mbedtls*' -not -path '*test*' -not -path '*lite*' | xargs -n1 dirname | sort -u); do INC="$INC -I$d"; done
S="$(ls $E/core/src/*.c | grep -v lite) $(ls $E/device_cert_manager/src/*.c) $(ls $F/crypto_engine/openssl/src/*.c) $F/crypto_engine/crypto_common/src/hks_core_ability.c chip/root_key.c chip/useriam_types.c"
for f in ability base_check check_paramset common_check crypto_adapter error_msg param tags_type_manager errcode_adapter; do S="$S $F/common/src/hks_$f.c"; done
S="$S $(find $F/os_dependency/posix $F/os_dependency/sysinfo $H/utils/list $H/utils/mutex $H/utils/crypto_adapter -name '*.c' | grep -v 'test\|_lite')"
export CF INC O; echo $S | tr ' ' '\n' | xargs -P 12 -I{} sh -c 'b=$(basename {} .c); clang $CF $INC -c {} -o $O/$b.o 2>$O/$b.err || { echo "FAIL {}"; grep -m3 error $O/$b.err; }'
L=/firmware; D=build/chip; mkdir -p $D
printf 'libhuks_ca_hdi.z.so{};1.0 { global: HuksHdi*; DistributeKeyHdi*; local: *; };\n' | sed 's/^libhuks_ca_hdi.z.so{};//' > $O/ver
ld.lld -shared -soname libhuks_ca_hdi.z.so --version-script $O/ver --gc-sections --eh-frame-hdr --no-undefined --allow-shlib-undefined -z max-page-size=4096 $O/*.o $L/libcrypto_openssl.z.so $L/libsec_shared.z.so $L/libhilog.so $L/ld-musl-aarch64.so.1 -o $D/libhuks_ca_hdi.z.so 2>&1 | grep -E 'error|undefined' | sort | uniq -c | sort -rn | head -40; ls -la $D/libhuks_ca_hdi.z.so
